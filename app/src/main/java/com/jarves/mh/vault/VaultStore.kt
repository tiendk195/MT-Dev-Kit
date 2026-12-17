package com.jarves.mh.vault

import android.content.Context
import java.io.File
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import org.json.JSONArray
import org.json.JSONObject

private fun ByteArray.b64encode(): String = Base64.getEncoder().encodeToString(this)

private fun JSONObject.b64decode(name: String): ByteArray = Base64.getDecoder().decode(getString(name))

/** One secret kept in the Private Space vault. */
data class VaultEntry(
    val id: String,
    val title: String,
    val kind: String,
    val secret: String,
    val note: String,
    val createdAt: Long,
    val updatedAt: Long,
)

/**
 * Encrypted vault living in app-private storage (`filesDir/vault`), outside every
 * workspace the guest runtime can see, so AI agents can never read it. A random
 * data key is wrapped by a PBKDF2 key derived from the master password; the
 * entries JSON is AES-GCM encrypted under the data key. The vault file is not
 * part of the backup export (see BackupManager.DATA_DIRS).
 */
class VaultStore(private val file: File) {
    constructor(context: Context) : this(File(context.filesDir, "vault/vault.json"))

    val exists: Boolean get() = file.isFile

    fun create(password: String): VaultSession {
        val dek = randomBytes(32)
        val session = VaultSession(file, dek, mutableListOf())
        session.saveWithPassword(password)
        return session
    }

    fun unlock(password: String): VaultSession {
        val root = JSONObject(file.readText())
        val salt = root.b64decode("salt")
        val kek = deriveKek(password, salt)
        val dek = decrypt(kek, root.b64decode("wrapIv"), root.b64decode("wrappedKey"))
        val plain = decrypt(dek, root.b64decode("dataIv"), root.b64decode("data"))
        return VaultSession(file, dek, parseEntries(String(plain, Charsets.UTF_8)), kek, salt)
    }

    companion object {
        private const val PBKDF2_ITERATIONS = 120_000

        internal fun randomBytes(count: Int): ByteArray = ByteArray(count).also { SecureRandom().nextBytes(it) }

        internal fun deriveKek(password: String, salt: ByteArray): ByteArray {
            val spec = PBEKeySpec(password.toCharArray(), salt, PBKDF2_ITERATIONS, 256)
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        }

        internal fun encrypt(keyBytes: ByteArray, iv: ByteArray, plain: ByteArray): ByteArray {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(128, iv))
            return cipher.doFinal(plain)
        }

        internal fun decrypt(keyBytes: ByteArray, iv: ByteArray, cipherText: ByteArray): ByteArray {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(128, iv))
            return cipher.doFinal(cipherText)
        }

        internal fun parseEntries(json: String): MutableList<VaultEntry> {
            val array = JSONObject(json).optJSONArray("entries") ?: JSONArray()
            return MutableList(array.length()) { i ->
                val item = array.getJSONObject(i)
                VaultEntry(
                    id = item.optString("id"),
                    title = item.optString("title"),
                    kind = item.optString("kind", "password"),
                    secret = item.optString("secret"),
                    note = item.optString("note"),
                    createdAt = item.optLong("createdAt"),
                    updatedAt = item.optLong("updatedAt"),
                )
            }
        }
    }
}

/** An unlocked vault. Holds key material in memory only; call [lock] to wipe it. */
class VaultSession(
    private val file: File,
    private var dek: ByteArray?,
    entries: MutableList<VaultEntry>,
    private var kek: ByteArray? = null,
    private var salt: ByteArray? = null,
) {
    var entries: List<VaultEntry> = entries.toList()
        private set

    private val entryList: MutableList<VaultEntry> = entries

    fun upsert(entry: VaultEntry) {
        val existing = entryList.indexOfFirst { it.id == entry.id }
        if (existing >= 0) entryList[existing] = entry else entryList.add(0, entry)
        entries = entryList.toList()
        save()
    }

    fun delete(id: String) {
        entryList.removeAll { it.id == id }
        entries = entryList.toList()
        save()
    }

    fun changePassword(newPassword: String) {
        saveWithPassword(newPassword)
    }

    fun saveWithPassword(password: String) {
        val key = dek ?: error("Vault is locked")
        val newSalt = VaultStore.randomBytes(16)
        val newKek = VaultStore.deriveKek(password, newSalt)
        kek = newKek
        salt = newSalt
        writeFile(key, newKek, newSalt)
    }

    fun save() {
        val key = dek ?: error("Vault is locked")
        val k = kek ?: error("Vault is locked")
        val s = salt ?: error("Vault is locked")
        writeFile(key, k, s)
    }

    private fun writeFile(key: ByteArray, kekKey: ByteArray, saltBytes: ByteArray) {
        val wrapIv = VaultStore.randomBytes(12)
        val dataIv = VaultStore.randomBytes(12)
        val wrapped = VaultStore.encrypt(kekKey, wrapIv, key)
        val data = VaultStore.encrypt(SecretKeySpec(key, "AES").encoded, dataIv, entriesJson().toByteArray(Charsets.UTF_8))
        file.parentFile?.mkdirs()
        val root = JSONObject()
            .put("v", 1)
            .put("salt", saltBytes.b64encode())
            .put("wrapIv", wrapIv.b64encode())
            .put("wrappedKey", wrapped.b64encode())
            .put("dataIv", dataIv.b64encode())
            .put("data", data.b64encode())
        file.writeText(root.toString())
    }

    private fun entriesJson(): String {
        val array = JSONArray()
        entryList.forEach { entry ->
            array.put(
                JSONObject()
                    .put("id", entry.id)
                    .put("title", entry.title)
                    .put("kind", entry.kind)
                    .put("secret", entry.secret)
                    .put("note", entry.note)
                    .put("createdAt", entry.createdAt)
                    .put("updatedAt", entry.updatedAt),
            )
        }
        return JSONObject().put("entries", array).toString()
    }

    fun lock() {
        dek?.fill(0)
        kek?.fill(0)
        dek = null
        kek = null
        salt = null
    }

}
