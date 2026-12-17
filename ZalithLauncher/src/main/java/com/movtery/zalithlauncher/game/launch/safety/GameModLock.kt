/* XOYO Launcher, GPL-3.0-or-later; see NOTICE.md. */
package com.movtery.zalithlauncher.game.launch.safety

import java.io.Closeable
import java.io.File
import java.io.RandomAccessFile
import java.nio.channels.FileLock
import java.nio.channels.OverlappingFileLockException
import kotlinx.coroutines.ensureActive

/**
 * One app-private lock for all game directories, including shared/custom directories.
 * Every writer and the game process must participate; the lock cannot constrain other apps.
 * Never delete or replace the lock file while the app is running.
 */
internal object GameModLock {
    private const val FILE_NAME = "xoyo-game-mod.lock"
    // Do not open/close another descriptor to a held fcntl lock in the same process:
    // on Linux that can release the kernel lock even while FileLock still appears valid.
    private val heldPaths = mutableSetOf<String>()

    class Lease internal constructor(private val file: RandomAccessFile, private val lock: FileLock, private val key: String) : Closeable {
        private var closed = false
        @Synchronized override fun close() {
            if (closed) return
            closed = true
            synchronized(GameModLock) {
                try { lock.release() } finally {
                    try { file.close() } finally { heldPaths.remove(key) }
                }
            }
        }
    }

    /** Null means busy; IO errors propagate and must fail closed. */
    @Synchronized
    fun tryAcquire(privateFilesDir: File): Lease? {
        require(privateFilesDir.isDirectory) { "Lock directory unavailable" }
        val path = File(privateFilesDir, FILE_NAME).canonicalFile
        val key = path.path
        if (key in heldPaths) return null
        val file = RandomAccessFile(path, "rw")
        try {
            val lock = try { file.channel.tryLock() } catch (_: OverlappingFileLockException) { null }
            if (lock == null) { file.close(); return null }
            heldPaths.add(key)
            return Lease(file, lock, key)
        } catch (t: Throwable) {
            file.close()
            throw t
        }
    }
}

/** Retains the lease for the lifetime of the :game process, including activity recreation. */
internal object GameProcessGuard {
    private var lease: GameModLock.Lease? = null

    /** Call off the main thread, before preparing a game/JVM session. */
    suspend fun awaitLease(privateFilesDir: File) {
        while (true) {
            kotlinx.coroutines.currentCoroutineContext().ensureActive()
            val acquired = synchronized(this) {
                if (lease != null) true else {
                    lease = GameModLock.tryAcquire(privateFilesDir)
                    lease != null
                }
            }
            if (acquired) return
            kotlinx.coroutines.delay(100)
        }
    }
}
