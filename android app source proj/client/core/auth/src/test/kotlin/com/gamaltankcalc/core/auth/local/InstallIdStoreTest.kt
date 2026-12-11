package com.gamaltankcalc.core.auth.local

import androidx.test.core.app.ApplicationProvider
import android.content.Context
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class InstallIdStoreTest {

    private fun tempDir(): File {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        return File(ctx.cacheDir, "inst_${UUID.randomUUID()}").apply { mkdirs() }
    }

    @Test
    fun `first call generates a valid identifier`() {
        val id = InstallIdStore(tempDir()).getOrCreate()
        assertTrue(id.startsWith("DEV-"))
        assertEquals(36, id.removePrefix("DEV-").length)
    }

    @Test
    fun `identifier is stable across calls and instances`() {
        val dir = tempDir()
        val first = InstallIdStore(dir).getOrCreate()
        val second = InstallIdStore(dir).getOrCreate()
        assertEquals(first, second)
    }

    @Test
    fun `concurrent first calls yield exactly one identifier`() = runBlocking {
        val dir = tempDir()
        val results = (1..12).map {
            async { InstallIdStore(dir).getOrCreate() }
        }.awaitAll()
        assertEquals("all racers must agree", 1, results.toSet().size)
    }

    @Test
    fun `corrupt identifier is regenerated deterministically`() {
        val dir = tempDir()
        File(dir, "install_id.dat").writeText("THIS-IS-NOT-VALID")
        val regenerated = InstallIdStore(dir).getOrCreate()
        assertTrue(regenerated.startsWith("DEV-"))
        // And it is now stable.
        assertEquals(regenerated, InstallIdStore(dir).getOrCreate())
    }

    @Test
    fun `identifier with bad uuid body is regenerated`() {
        val dir = tempDir()
        File(dir, "install_id.dat").writeText("DEV-not-a-uuid")
        val id = InstallIdStore(dir).getOrCreate()
        assertTrue(id.startsWith("DEV-"))
        assertTrue(!id.contains("not-a-uuid"))
    }

    @Test
    fun `peek returns null when absent and never generates`() {
        val dir = tempDir()
        assertNull(InstallIdStore(dir).peek())
        // Nothing should have been written by peek.
        assertTrue(dir.listFiles().orEmpty().isEmpty())
    }

    @Test
    fun `clear removes the identifier`() {
        val dir = tempDir()
        InstallIdStore(dir).getOrCreate()
        InstallIdStore(dir).clear()
        assertNull(InstallIdStore(dir).peek())
    }

    @Test
    fun `logout semantics never clear the identifier`() {
        val dir = tempDir()
        val store = InstallIdStore(dir)
        val before = store.getOrCreate()
        // Simulate repeated session-level operations.
        repeat(5) { store.getOrCreate() }
        assertEquals(before, store.peek())
    }

    @Test
    fun `empty file is treated as corrupt and regenerated`() {
        val dir = tempDir()
        File(dir, "install_id.dat").writeText("")
        val id = InstallIdStore(dir).getOrCreate()
        assertNotNull(id)
        assertTrue(id.startsWith("DEV-"))
    }

    // ─── Backend wire contract ────────────────────────────────────────────────
    // The Apps Script backend validates with:
    //   /^DEV-[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/
    // Uppercase hex is REJECTED with UNAUTHORIZED before the password is checked.
    // A generated id that fails this pattern makes login impossible on every device,
    // which is exactly what shipped once. Pin the contract here.
    private val backendDeviceIdPattern =
        Regex("^DEV-[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$")

    @Test
    fun `generated id satisfies the backend device_id pattern`() {
        val store = InstallIdStore(tempDir())
        val id = store.getOrCreate()
        assertTrue(
            "backend rejects '$id' — it must be lowercase hex",
            backendDeviceIdPattern.matches(id)
        )
    }

    @Test
    fun `an uppercase id persisted by an older build is repaired, not replaced`() {
        // Capture ONE directory: tempDir() mints a fresh random dir per call, so two
        // calls would put the fixture and the store in different places.
        val dir = tempDir()
        val store = InstallIdStore(dir)
        // What the broken build wrote.
        val upper = "DEV-" + java.util.UUID.randomUUID().toString().uppercase()
        File(dir, "install_id.dat").writeText(upper)

        val id = store.getOrCreate()

        val expected = "DEV-" + upper.removePrefix("DEV-").lowercase()
        assertEquals(
            "must be the same install with a lowercase UUID — minting a new id would burn a device seat",
            expected,
            id
        )
        assertTrue(backendDeviceIdPattern.matches(id))
        // And it was persisted, so the next launch does not re-normalise.
        assertEquals(expected, File(dir, "install_id.dat").readText().trim())
    }
}
