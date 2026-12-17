package com.jarves.mh.vault

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultStoreTest {
    private fun newStore(): VaultStore {
        val dir = Files.createTempDirectory("vault-test").toFile()
        return VaultStore(File(dir, "vault.json"))
    }

    private fun entry(title: String = "GitHub token") = VaultEntry(
        id = "entry-1",
        title = title,
        kind = "api_key",
        secret = "ghp_example_secret",
        note = "work account",
        createdAt = 100L,
        updatedAt = 200L,
    )

    @Test
    fun `create and unlock round-trips entries`() {
        val store = newStore()
        val session = store.create("correct horse")
        session.upsert(entry())

        val unlocked = store.unlock("correct horse")
        assertEquals(1, unlocked.entries.size)
        assertEquals(entry(), unlocked.entries.single())
    }

    @Test
    fun `wrong password cannot unlock`() {
        val store = newStore()
        store.create("correct horse").upsert(entry())
        assertThrows(Exception::class.java) { store.unlock("wrong battery") }
    }

    @Test
    fun `change password re-wraps the data key`() {
        val store = newStore()
        val session = store.create("correct horse")
        session.upsert(entry())
        session.changePassword("new battery staple")

        assertThrows(Exception::class.java) { store.unlock("correct horse") }
        val unlocked = store.unlock("new battery staple")
        assertEquals(entry(), unlocked.entries.single())
        assertTrue(store.exists)
    }
}
