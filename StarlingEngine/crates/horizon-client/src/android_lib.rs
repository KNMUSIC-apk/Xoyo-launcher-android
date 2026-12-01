//! Horizon on Android (Starling): the cdylib's entry points.
//!
//! The crate root of horizon-android (crates/horizon-android/Cargo.toml). Android and the JVM look
//! these up by name in the library, so they live here, in the library that is linked last; each
//! one calls `horizon_client::android`, where the game's Android hooks and its start-up are.
#![cfg(target_os = "android")]

use winit::platform::android::activity::AndroidApp;

/// NativeActivity's entry point (the manifest's `android.app.func_name`): the game of this
/// library, or of the build with native mods StarlingActivity loaded in its place.
///
/// # Safety
///
/// NativeActivity's call: an `ANativeActivity` and its saved state.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn starling_on_create(
    activity: *mut std::ffi::c_void,
    saved: *mut std::ffi::c_void,
    saved_size: usize,
) {
    // SAFETY: NativeActivity's own arguments, passed on.
    unsafe { horizon_client::android::on_create(activity, saved, saved_size) }
}

/// android-activity's entry point calls it on the game's thread.
#[unsafe(no_mangle)]
fn android_main(app: AndroidApp) {
    horizon_client::android::main(app, install_platform, start);
}

/// What the desktop's mod host installs before the engine starts (horizon-mod-host's `main_with`,
/// crates/horizon-mod-host/src/loading.rs), in its order: the engine's seal, the mods'
/// instrumentation, the engine platform socket (packages, registration data, parts, profiler) and
/// the render points. The phone starts the engine from here instead of through `main_with`, which
/// loads native libraries next to an executable the phone does not have; without these the game
/// stops at its first mod guard ("engine platform socket is not installed").
fn install_platform() -> Result<(), String> {
    horizon_engine_slots::install_seal(mod_points::__private::seal)
        .map_err(|error| format!("engine seal: {error}"))?;
    mod_platform::__private::initialize()
        .map_err(|error| format!("mod instrumentation is unavailable: {error}"))?;
    horizon_engine_slots::install_platform(horizon_engine_slots::Platform {
        install_packages: mod_platform::__private::install_packages,
        install_registration_data: mod_platform::__private::install_registration_data,
        install_parts: mod_platform::__private::install_parts,
        profiler_is_enabled: mod_platform::__private::profiler::is_enabled,
        profiler_start: mod_platform::__private::profiler::start,
        profiler_stop: mod_platform::__private::profiler::stop,
        profiler_summary: mod_platform::__private::profiler::summary,
        profiler_firefox_profile: mod_platform::__private::profiler::firefox_profile,
    })
    .map_err(|error| error.to_string())?;
    mod_render::render::install();
    Ok(())
}

/// Where the native mod libraries for this game build are, in the app's own storage
/// (`HORIZON_PRIVATE`): `native-mods.json`, each mod's library, and each mod's package in
/// `horizon-native-mods/<id>/`, as the desktop keeps them beside its fixed executable.
const NATIVE_LIBRARIES: &str = "native-libs";

/// The engine's start with the native mod libraries of [`NATIVE_LIBRARIES`], loaded as the
/// desktop's fixed executable loads the ones beside it (horizon-mod-host's `open`, then
/// `load_code`). A build of this library with native mods compiled in
/// (packaging/android/native_build.sh) has none in that folder.
fn start(startup: horizon_client::entry::Startup) {
    // XOYO: this process runs the game, not Starling's launcher page (that one ends the process
    // without reaching here), so the launcher's control layout goes up now and only now:
    // StarlingActivity.xoyoGameStarted.
    xoyo_game_started();
    let (entries, slots, native) = native_libraries();
    horizon_client::entry::start(
        native,
        move |native, launch| horizon_mod_host::load_code(entries, &slots, native, launch),
        horizon_mod_host::code_runtime(),
        startup,
    );
}

/// `StarlingActivity.xoyoGameStarted`: the engine's start is the game's, so XOYO's control layout
/// belongs over this window. Called on the game's thread; the activity posts the layout itself.
fn xoyo_game_started() {
    let app = horizon_client::android::android_app();
    // SAFETY: the VM and the activity are NativeActivity's and live as long as the process, as
    // android::with_activity does it inside horizon-client (which this crate cannot reach).
    let Ok(vm) = (unsafe { jni::JavaVM::from_raw(app.vm_as_ptr().cast()) }) else {
        return;
    };
    let Ok(mut env) = vm.attach_current_thread() else {
        return;
    };
    let activity = unsafe { jni::objects::JObject::from_raw(app.activity_as_ptr().cast()) };
    let _ = env.call_method(&activity, "xoyoGameStarted", "()V", &[]);
    if env.exception_check().unwrap_or(false) {
        let _ = env.exception_describe();
        let _ = env.exception_clear();
    }
}

/// The native mod libraries of [`NATIVE_LIBRARIES`], checked and opened, with their packages. Each
/// was built for this exact game build (its `horizon_native_build`). A folder that does not check
/// out is left out with a line in logcat, and the game starts without those mods.
fn native_libraries() -> (
    Vec<mod_platform::ModEntry>,
    Vec<horizon_mod_host::SlotListener>,
    horizon_mod_package::runtime::Runtime,
) {
    let Some(private) = std::env::var_os("HORIZON_PRIVATE") else {
        return Default::default();
    };
    let folder = std::path::PathBuf::from(private).join(NATIVE_LIBRARIES);
    if !folder.join("native-mods.json").is_file() {
        return Default::default();
    }
    let opened = match horizon_mod_host::open(&folder) {
        Ok(opened) => opened,
        Err(error) => {
            horizon_client::android::warn(&format!("native mods left out: {error}"));
            return Default::default();
        }
    };
    match horizon_mod_host::packages_beside(&folder, opened.built) {
        Ok(native) => {
            horizon_client::android::set_native_libs_opened(
                opened.built.iter().map(|built| built.id).collect(),
            );
            (opened.entries, opened.slots, native)
        }
        Err(error) => {
            // Their patch copies are installed already; none of their hooks will be called.
            horizon_client::android::warn(&format!("native mods left out: {error}"));
            Default::default()
        }
    }
}

/// `StarlingActivity.onStorage`, called on the UI thread before the game's thread starts.
#[unsafe(no_mangle)]
extern "system" fn Java_io_github_juanluci_starling_StarlingActivity_onStorage(
    mut env: jni::JNIEnv,
    _class: jni::objects::JClass,
    folder: jni::objects::JString,
) {
    if folder.is_null() {
        return;
    }
    if let Ok(folder) = env.get_string(&folder) {
        horizon_client::android::set_shared_folder(String::from(folder).into());
    }
}

/// `StarlingActivity.nativeDocumentResult`: the launcher's file picker answered (request 4101).
#[unsafe(no_mangle)]
extern "system" fn Java_io_github_juanluci_starling_StarlingActivity_nativeDocumentResult(
    env: jni::JNIEnv,
    activity: jni::objects::JObject,
    request: i32,
    result: i32,
    uri: jni::objects::JString,
) {
    horizon_client::ha_launcher::document_result(env, activity, request, result, uri);
}

/// `StarlingActivity.onImeHeight` (packaging/android/java), called on the UI thread.
#[unsafe(no_mangle)]
extern "system" fn Java_io_github_juanluci_starling_StarlingActivity_onImeHeight(
    _env: *mut std::ffi::c_void,
    _class: *mut std::ffi::c_void,
    pixels: i32,
) {
    horizon_client::android::set_ime_height(pixels);
}

/// `StarlingActivity.onSafeInsets` (packaging/android/java), called on the UI thread.
#[unsafe(no_mangle)]
extern "system" fn Java_io_github_juanluci_starling_StarlingActivity_onSafeInsets(
    _env: *mut std::ffi::c_void,
    _class: *mut std::ffi::c_void,
    left: i32,
    top: i32,
    right: i32,
    bottom: i32,
) {
    horizon_client::android::set_safe_insets([left, top, right, bottom]);
}

/// `TextMirror.onMirrorEdit`, called on the UI thread.
#[unsafe(no_mangle)]
extern "system" fn Java_io_github_juanluci_starling_TextMirror_onMirrorEdit(
    mut env: jni::JNIEnv,
    _class: jni::objects::JClass,
    text: jni::objects::JString,
    cursor: i32,
    anchor: i32,
    generation: i32,
) {
    let Ok(text) = env.get_string(&text) else {
        return;
    };
    horizon_client::android::mirror_edit(String::from(text), cursor, anchor, generation);
}

/// `TextMirror.onMirrorAction`, called on the UI thread.
#[unsafe(no_mangle)]
extern "system" fn Java_io_github_juanluci_starling_TextMirror_onMirrorAction(
    _env: *mut std::ffi::c_void,
    _class: *mut std::ffi::c_void,
) {
    horizon_client::android::mirror_action();
}

/// `TextMirror.onMirrorKey`, called on the UI thread.
#[unsafe(no_mangle)]
extern "system" fn Java_io_github_juanluci_starling_TextMirror_onMirrorKey(
    _env: *mut std::ffi::c_void,
    _class: *mut std::ffi::c_void,
    code: i32,
) {
    horizon_client::android::mirror_key(code);
}

/// `StarlingActivity.onPointerCaptureLost`, called on the UI thread.
#[unsafe(no_mangle)]
extern "system" fn Java_io_github_juanluci_starling_StarlingActivity_onPointerCaptureLost(
    _env: *mut std::ffi::c_void,
    _class: *mut std::ffi::c_void,
) {
    horizon_client::android::note_pointer_capture_lost();
}

/// The system diagnostics window calls this on its worker, without starting the game.
#[unsafe(no_mangle)]
extern "system" fn Java_io_github_juanluci_starling_DiagnosticsActivity_makeReport(
    mut env: jni::JNIEnv,
    activity: jni::objects::JObject,
    private: jni::objects::JString,
    game: jni::objects::JString,
    export: jni::sys::jboolean,
) -> jni::sys::jstring {
    let result = std::panic::catch_unwind(std::panic::AssertUnwindSafe(
        || -> Result<String, String> {
            let private = std::path::PathBuf::from(String::from(
                env.get_string(&private).map_err(|e| e.to_string())?,
            ));
            let game = std::path::PathBuf::from(String::from(
                env.get_string(&game).map_err(|e| e.to_string())?,
            ));
            horizon_client::android::recovery_report(
                &mut env,
                &activity,
                &private,
                &game,
                export != 0,
            )
        },
    ))
    .unwrap_or_else(|_| Err("Diagnostic worker failed".into()));
    match result {
        Ok(text) => env
            .new_string(text)
            .map_or(std::ptr::null_mut(), |text| text.into_raw()),
        Err(error) => {
            let _ = env.throw_new("java/io/IOException", error);
            std::ptr::null_mut()
        }
    }
}

/// Starling's install started by XOYO (com.movtery.zalithlauncher.rust.RustInstaller), with no
/// NativeActivity: no platform hooks are registered in this process, so the downloads and the
/// preparing run without them (keep_working does nothing). The same steps as Starling's own setup:
/// the official files, then the game's resources in the folder the game reads.
mod xoyo_install {
    use std::path::{Path, PathBuf};
    use std::sync::{Mutex, MutexGuard, PoisonError};
    use std::time::Duration;

    use horizon_client::accounts::{self, Files};
    use horizon_client::preparer::{self, Carried, Stage};

    /// Where the install is: "" (not started), "files|done|all", "java|done|all", "unpack",
    /// "prepare|line", "done" or "error|reason".
    fn status() -> MutexGuard<'static, String> {
        static STATUS: Mutex<String> = Mutex::new(String::new());
        STATUS.lock().unwrap_or_else(PoisonError::into_inner)
    }

    fn set(text: String) {
        *status() = text;
    }

    pub fn current() -> String {
        status().clone()
    }

    /// Starts the install on a thread of its own. False when one is under way. `game` is the game
    /// folder Starling reads its resources from (XOYO picks it as android::main does).
    pub fn start(private: PathBuf, game: PathBuf, kit: PathBuf, library: PathBuf) -> bool {
        {
            let mut now = status();
            if matches!(now.split('|').next(), Some("files" | "java" | "unpack" | "prepare")) {
                return false;
            }
            *now = "files|0|0".into();
        }
        // SAFETY: before the install's thread starts; the same folders android::main gives the game.
        unsafe {
            std::env::set_var("HORIZON_PRIVATE", &private);
            std::env::set_var("HORIZON_HOME", &game);
        }
        let spawned = std::thread::Builder::new()
            .name("xoyo-install".into())
            .spawn(move || {
                set(match run(&game, &kit, library) {
                    Ok(()) => "done".into(),
                    Err(reason) => format!("error|{reason}"),
                });
            });
        if let Err(e) = spawned {
            set(format!("error|{e}"));
        }
        true
    }

    fn run(game: &Path, kit: &Path, library: PathBuf) -> Result<(), String> {
        let kit_bytes = std::fs::read(kit).map_err(|e| format!("{}: {e}", kit.display()))?;
        accounts::download_files();
        loop {
            match accounts::files() {
                Files::Ready => break,
                Files::Failed(reason) => return Err(reason),
                Files::Missing => return Err("the game files did not start downloading".into()),
                Files::Checking => set("files|0|0".into()),
                Files::Downloading(p) => set(format!("files|{}|{}", p.files, p.files_total)),
            }
            std::thread::sleep(Duration::from_millis(250));
        }
        preparer::start_with(
            preparer::resources_in(game),
            Some(Carried {
                kit: kit_bytes,
                library,
            }),
        );
        loop {
            match preparer::stage() {
                Stage::Done => {
                    preparer::clear();
                    return Ok(());
                }
                Stage::Failed(reason) => return Err(reason),
                Stage::Idle => return Err("the preparing did not start".into()),
                Stage::Java(done, total, _) => set(format!("java|{done}|{total}")),
                Stage::Unpacking => set("unpack".into()),
                Stage::Preparing(line) => set(format!("prepare|{line}")),
            }
            std::thread::sleep(Duration::from_millis(250));
        }
    }
}

/// `RustInstaller.nativeStart(private, game, kit, library)`: starts Starling's install from XOYO.
/// False when one is under way, or the paths do not read.
#[unsafe(no_mangle)]
extern "system" fn Java_com_movtery_zalithlauncher_rust_RustInstaller_nativeStart(
    mut env: jni::JNIEnv,
    _class: jni::objects::JClass,
    private: jni::objects::JString,
    game: jni::objects::JString,
    kit: jni::objects::JString,
    library: jni::objects::JString,
) -> jni::sys::jboolean {
    let private = env.get_string(&private).map(String::from);
    let game = env.get_string(&game).map(String::from);
    let kit = env.get_string(&kit).map(String::from);
    let library = env.get_string(&library).map(String::from);
    let (Ok(private), Ok(game), Ok(kit), Ok(library)) = (private, game, kit, library) else {
        return jni::sys::JNI_FALSE;
    };
    let started = xoyo_install::start(private.into(), game.into(), kit.into(), library.into());
    if started {
        jni::sys::JNI_TRUE
    } else {
        jni::sys::JNI_FALSE
    }
}

/// `RustInput.token(token, down)`: a binding of XOYO's control layout held or released
/// (com.movtery.zalithlauncher.rust.RustInput).
#[unsafe(no_mangle)]
extern "system" fn Java_com_movtery_zalithlauncher_rust_RustInput_token(
    mut env: jni::JNIEnv,
    _class: jni::objects::JClass,
    token: jni::objects::JString,
    down: jni::sys::jboolean,
) {
    if let Ok(token) = env.get_string(&token) {
        horizon_client::xoyo_input::push(horizon_client::xoyo_input::Event::Token(
            String::from(token),
            down != 0,
        ));
    }
}

/// `RustInput.look(dx, dy)`: a camera drag on XOYO's control layout, in screen pixels.
#[unsafe(no_mangle)]
extern "system" fn Java_com_movtery_zalithlauncher_rust_RustInput_look(
    _env: *mut std::ffi::c_void,
    _class: *mut std::ffi::c_void,
    dx: f32,
    dy: f32,
) {
    horizon_client::xoyo_input::push(horizon_client::xoyo_input::Event::Look(dx, dy));
}

/// `RustInput.fps(on)`: the launcher's in-game switch for the FPS overlay.
#[unsafe(no_mangle)]
extern "system" fn Java_com_movtery_zalithlauncher_rust_RustInput_fps(
    _env: *mut std::ffi::c_void,
    _class: *mut std::ffi::c_void,
    on: jni::sys::jboolean,
) {
    horizon_client::xoyo_input::push(horizon_client::xoyo_input::Event::Fps(on != 0));
}

/// `RustInput.overlay(on)`: XOYO's control window is up, or the player took it away.
#[unsafe(no_mangle)]
extern "system" fn Java_com_movtery_zalithlauncher_rust_RustInput_overlay(
    _env: *mut std::ffi::c_void,
    _class: *mut std::ffi::c_void,
    on: jni::sys::jboolean,
) {
    horizon_client::xoyo_input::set_overlay(on != 0);
}

/// `RustInstaller.nativeStatus()`: where the install is (see `xoyo_install`).
#[unsafe(no_mangle)]
extern "system" fn Java_com_movtery_zalithlauncher_rust_RustInstaller_nativeStatus(
    mut env: jni::JNIEnv,
    _class: jni::objects::JClass,
) -> jni::sys::jstring {
    match env.new_string(xoyo_install::current()) {
        Ok(text) => text.into_raw(),
        Err(_) => std::ptr::null_mut(),
    }
}
