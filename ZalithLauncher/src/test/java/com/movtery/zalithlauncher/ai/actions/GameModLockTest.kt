package com.movtery.zalithlauncher.ai.actions

import com.movtery.zalithlauncher.game.launch.safety.GameModLock
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class GameModLockTest {
    @get:Rule val folder = TemporaryFolder()
    @Test fun exclusiveAndReleasedAfterClose() {
        val dir = folder.newFolder()
        val lease = GameModLock.tryAcquire(dir)!!
        assertNull(GameModLock.tryAcquire(dir))
        lease.close()
        lease.close()
        val next = GameModLock.tryAcquire(dir)
        assertNotNull(next)
        next!!.close()
    }
    @Test fun kernelLockRemainsHeldAfterSecondAttemptInSameProcess() {
        val dir = folder.newFolder()
        val lease = GameModLock.tryAcquire(dir)!!
        try {
            assertNull(GameModLock.tryAcquire(dir))
            val script = "import fcntl,sys; f=open(sys.argv[1], 'r+');\ntry: fcntl.lockf(f, fcntl.LOCK_EX|fcntl.LOCK_NB); sys.exit(1)\nexcept BlockingIOError: sys.exit(0)"
            val process = ProcessBuilder("python3", "-c", script, java.io.File(dir, "xoyo-game-mod.lock").absolutePath).start()
            assertEquals("other process must not acquire the held lock", 0, process.waitFor())
        } finally { lease.close() }
    }
    @Test fun lockIsReleasedWhenOtherProcessDies() {
        val dir = folder.newFolder()
        val path = java.io.File(dir, "xoyo-game-mod.lock")
        path.createNewFile()
        val script = "import fcntl,sys,time; f=open(sys.argv[1], 'r+'); fcntl.lockf(f, fcntl.LOCK_EX); print('locked', flush=True); time.sleep(60)"
        val process = ProcessBuilder("python3", "-c", script, path.absolutePath).start()
        try {
            assertEquals("locked", process.inputStream.bufferedReader().readLine())
            assertNull(GameModLock.tryAcquire(dir))
        } finally {
            process.destroyForcibly()
            process.waitFor()
        }
        val lease = GameModLock.tryAcquire(dir)
        assertNotNull(lease)
        lease!!.close()
    }
    @Test fun invalidPrivateDirectoryFailsClosed() {
        try { GameModLock.tryAcquire(folder.newFile()); fail() } catch (_: IllegalArgumentException) { }
    }
}
