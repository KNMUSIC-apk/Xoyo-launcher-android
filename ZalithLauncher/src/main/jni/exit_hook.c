//
// Created by maks on 15.01.2025.
//

#include <jni.h>
#include <unistd.h>
#include <stdbool.h>
#include <bytehook.h>
#include <dlfcn.h>
#include <android/log.h>
#include <stdlib.h>
#include <string.h>
#include <signal.h>
#include <fcntl.h>
#include <time.h>
#include <sys/syscall.h>
#include <ucontext.h>
#include "stdio_is.h"

static _Atomic bool exit_tripped = false;

// SDL3 launcher integration（native_hooks/sdl_hook.c）
typedef bytehook_stub_t (*bytehook_hook_all_fn)(const char *callee_path_name, const char *sym_name, void *new_func,
                                                bytehook_hooked_t hooked, void *hooked_arg);
void create_sdl_hooks(bytehook_hook_all_fn bytehook_hook_all_p);
void create_sdl_dlopen_hooks(bytehook_hook_all_fn bytehook_hook_all_p);

typedef void (*exit_func)(int);

static void custom_exit(int code) {
    // If the exit was already done (meaning it is recursive or from a different thread), pass the call through
    if(exit_tripped) {
        BYTEHOOK_CALL_PREV(custom_exit, exit_func, code);
        BYTEHOOK_POP_STACK();
        return;
    }
    exit_tripped = true;
    // Perform a nominal exit, as we expect.
    nominal_exit(code, false);
    BYTEHOOK_POP_STACK();
}

static void custom_atexit() {
    // Same as custom_exit, but without the code or the exit passthrough.
    if(exit_tripped) {
        return;
    }
    exit_tripped = true;
    nominal_exit(0, false);
}

static bool init_exit_hook() {
    void* bytehook_handle = dlopen("libbytehook.so", RTLD_NOW);
    if(bytehook_handle == NULL) {
        goto dlerror;
    }

    bytehook_stub_t (*bytehook_hook_all_p)(const char *callee_path_name, const char *sym_name, void *new_func,
                                           bytehook_hooked_t hooked, void *hooked_arg);
    int (*bytehook_init_p)(int mode, bool debug);

    bytehook_hook_all_p = dlsym(bytehook_handle, "bytehook_hook_all");
    bytehook_init_p = dlsym(bytehook_handle, "bytehook_init");

    if(bytehook_hook_all_p == NULL || bytehook_init_p == NULL) {
        goto dlerror;
    }
    int bhook_status = bytehook_init_p(BYTEHOOK_MODE_AUTOMATIC, false);
    if(bhook_status == BYTEHOOK_STATUS_CODE_OK) {
        bytehook_stub_t stub = bytehook_hook_all_p(NULL, "exit", &custom_exit, NULL, NULL);
        __android_log_print(ANDROID_LOG_INFO, "exit_hook", "Successfully initialized exit hook, stub=%p", stub);
        // SDL hook 与 exit hook 在同一进程内安装；游戏 JVM 内嵌于本进程，
        // 因此游戏调用 SDL_InitSubSystem 时同样会被拦截
        create_sdl_hooks(bytehook_hook_all_p);
        create_sdl_dlopen_hooks(bytehook_hook_all_p);
        return true;
    } else {
        __android_log_print(ANDROID_LOG_INFO, "exit_hook", "bytehook_init failed (%i)", bhook_status);
        dlclose(bytehook_handle);
        return false;
    }

    dlerror:
    if(bytehook_handle != NULL) dlclose(bytehook_handle);
    __android_log_print(ANDROID_LOG_ERROR, "exit_hook", "Failed to load hook library: %s", dlerror());
    return false;
}

JNIEXPORT void JNICALL
Java_com_movtery_zalithlauncher_bridge_ZLBridge_initializeGameExitHook(JNIEnv *env, jclass clazz) {
    bool hookReady = init_exit_hook();
    if(!hookReady){
        // If we can't hook, register atexit(). This won't report a proper error code,
        // but it will prevent a SIGSEGV or a SIGABRT from the depths of Dalvik that happens
        // on exit().
        atexit(custom_atexit);
    }
}

// ===== Native crash watcher =====
// The game JVM runs in-process, so a native fault (SIGSEGV in a renderer /
// LWJGL native, SIGABRT...) kills the whole app process outright: no Java
// uncaught-exception handler runs, no launcher_crash.log, no game log tail —
// the app just vanishes. This watcher installs a last-resort signal handler
// that records the signal, fault address, PC/LR (resolved with dladdr) and a
// frame-pointer backtrace into a plain log file before re-raising the signal
// with the default disposition, so the crash stays diagnosable afterwards.
//
// Installed right before VMLauncher.launchJVM (after the JVM installs its own
// handlers, which chain to any previous handler for faults it cannot handle),
// so regular Java null-check traps handled by HotSpot are unaffected.

static char g_native_crash_path[512] = {0};
static volatile sig_atomic_t g_crash_handling = 0;
static _Atomic bool g_crash_watcher_installed = false;

static void nc_write_all(int fd, const char* buf, size_t len) {
    while (len > 0) {
        ssize_t n = write(fd, buf, len);
        if (n <= 0) break;
        buf += n;
        len -= (size_t) n;
    }
}

static void nc_write_str(int fd, const char* s) {
    if (s != NULL) nc_write_all(fd, s, strlen(s));
}

static void nc_write_hex(int fd, unsigned long v) {
    char rev[16];
    char out[19];
    int r = 0;
    int oi = 0;
    if (v == 0) {
        nc_write_str(fd, "0x0");
        return;
    }
    while (v != 0 && r < 16) {
        rev[r++] = "0123456789abcdef"[v & 0xfu];
        v >>= 4;
    }
    out[oi++] = '0';
    out[oi++] = 'x';
    while (r > 0) out[oi++] = rev[--r];
    out[oi] = '\0';
    nc_write_str(fd, out);
}

static void nc_write_dec(int fd, long v) {
    char rev[20];
    char out[22];
    int r = 0;
    int oi = 0;
    if (v == 0) {
        nc_write_str(fd, "0");
        return;
    }
    if (v < 0) {
        out[oi++] = '-';
        v = -v;
    }
    while (v != 0 && r < 20) {
        rev[r++] = (char) ('0' + (v % 10));
        v /= 10;
    }
    while (r > 0) out[oi++] = rev[--r];
    out[oi] = '\0';
    nc_write_str(fd, out);
}

static void nc_write_addr_info(int fd, const void* addr) {
    Dl_info info;
    memset(&info, 0, sizeof(info));
    if (addr == NULL) return;
    if (dladdr(addr, &info) != 0) {
        nc_write_str(fd, " ");
        nc_write_str(fd, info.dli_fname != NULL ? info.dli_fname : "?");
        nc_write_str(fd, "(");
        nc_write_str(fd, info.dli_sname != NULL ? info.dli_sname : "?");
        nc_write_str(fd, "+");
        nc_write_hex(fd, (unsigned long) ((const char*) addr - (const char*) info.dli_saddr));
        nc_write_str(fd, ")");
    }
}

static void native_crash_handler(int sig, siginfo_t* si, void* uc) {
    if (g_crash_handling) {
        _exit(128 + sig);
    }
    g_crash_handling = 1;
    // Restore the default disposition first: if anything below faults again
    // the process still dies with the original signal instead of looping.
    signal(sig, SIG_DFL);

    int fd = open(g_native_crash_path, O_WRONLY | O_CREAT | O_TRUNC | O_CLOEXEC, 0644);
    if (fd >= 0) {
        void* pc = NULL;
        void* lr = NULL;
        void* fp = NULL;
#if defined(__aarch64__)
        if (uc != NULL) {
            ucontext_t* u = (ucontext_t*) uc;
            pc = (void*) (uintptr_t) u->uc_mcontext.pc;
            lr = (void*) (uintptr_t) u->uc_mcontext.regs[30];
            fp = (void*) (uintptr_t) u->uc_mcontext.regs[29];
        }
#elif defined(__x86_64__)
        if (uc != NULL) {
            ucontext_t* u = (ucontext_t*) uc;
            pc = (void*) (uintptr_t) u->uc_mcontext.gregs[REG_RIP];
            fp = (void*) (uintptr_t) u->uc_mcontext.gregs[REG_RBP];
        }
#endif

        nc_write_str(fd, "===== XOYO Native Crash =====\n");
        time_t t = time(NULL);
        struct tm tmv;
        char tbuf[64];
        if (localtime_r(&t, &tmv) != NULL &&
            strftime(tbuf, sizeof(tbuf), "%Y-%m-%d %H:%M:%S", &tmv) > 0) {
            nc_write_str(fd, "Time: ");
            nc_write_str(fd, tbuf);
            nc_write_str(fd, "\n");
        }
        nc_write_str(fd, "Signal: ");
        nc_write_dec(fd, sig);
        const char* signame = strsignal(sig);
        if (signame != NULL) {
            nc_write_str(fd, " (");
            nc_write_str(fd, signame);
            nc_write_str(fd, ")");
        }
        nc_write_str(fd, "\nFault address: ");
        nc_write_hex(fd, (unsigned long) (uintptr_t) (si != NULL ? si->si_addr : NULL));
        nc_write_str(fd, "\nPID: ");
        nc_write_dec(fd, (long) getpid());
        nc_write_str(fd, " TID: ");
        nc_write_dec(fd, (long) syscall(SYS_gettid));
        nc_write_str(fd, "\nPC: ");
        nc_write_hex(fd, (unsigned long) (uintptr_t) pc);
        nc_write_addr_info(fd, pc);
        nc_write_str(fd, "\nLR: ");
        nc_write_hex(fd, (unsigned long) (uintptr_t) lr);
        nc_write_addr_info(fd, lr);
        nc_write_str(fd, "\nBacktrace (frame-pointer walk):\n");

        void* frame = fp;
        int depth = 0;
        while (frame != NULL && depth < 24) {
            uintptr_t f = (uintptr_t) frame;
            if ((f & 0x7u) != 0) break;
            void** pair = (void**) frame;
            void* next_fp = pair[0];
            void* ret = pair[1];
            if (ret != NULL) {
                nc_write_str(fd, "  #");
                nc_write_dec(fd, depth);
                nc_write_str(fd, " ");
                nc_write_hex(fd, (unsigned long) (uintptr_t) ret);
                nc_write_addr_info(fd, ret);
                nc_write_str(fd, "\n");
            }
            if (next_fp == NULL) break;
            uintptr_t nf = (uintptr_t) next_fp;
            if (nf <= f || nf - f > 65536) break;
            frame = next_fp;
            depth++;
        }
        nc_write_str(fd, "===== End =====\n");
        close(fd);
    }

    // Re-raise with the default disposition so Android's own crash handling
    // (tombstone, exit code) sees the same death as without the watcher.
    raise(sig);
    _exit(128 + sig);
}

JNIEXPORT void JNICALL
Java_com_movtery_zalithlauncher_bridge_ZLBridge_installNativeCrashWatcher(JNIEnv *env, jclass clazz, jstring jpath) {
    if (g_crash_watcher_installed) return;
    if (jpath == NULL) return;
    const char* path = (*env)->GetStringUTFChars(env, jpath, NULL);
    if (path == NULL) return;
    strncpy(g_native_crash_path, path, sizeof(g_native_crash_path) - 1);
    g_native_crash_path[sizeof(g_native_crash_path) - 1] = '\0';
    (*env)->ReleaseStringUTFChars(env, jpath, path);
    if (g_native_crash_path[0] == '\0') return;

    struct sigaction sa;
    memset(&sa, 0, sizeof(sa));
    sa.sa_sigaction = native_crash_handler;
    sigemptyset(&sa.sa_mask);
    sa.sa_flags = SA_SIGINFO;
    const int signals[] = {SIGSEGV, SIGABRT, SIGBUS, SIGFPE, SIGILL};
    for (size_t i = 0; i < sizeof(signals) / sizeof(signals[0]); i++) {
        sigaction(signals[i], &sa, NULL);
    }
    g_crash_watcher_installed = true;
    __android_log_print(ANDROID_LOG_INFO, "crash_watcher",
                        "native crash watcher installed -> %s", g_native_crash_path);
}