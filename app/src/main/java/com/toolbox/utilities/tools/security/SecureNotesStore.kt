package com.toolbox.utilities.tools.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Notes are stored as one AES-256-GCM encrypted file; the key lives in the Android Keystore and never leaves it.
 * (Replaces EncryptedSharedPreferences, which is deprecated. Notes from older versions are migrated on first open.)
 * Backups are disabled app-wide, so a restored device never ends up with a file whose key is missing.
 */
class SecureNotesStore(private val context: Context) {

    @Serializable
    data class Note(val id: Long, val title: String, val body: String, val updated: Long)

    private companion object {
        const val ALIAS = "toolbox_secure_notes_v2"
        const val IV_BYTES = 12
        const val TAG_BITS = 128
    }

    private val json = Json { ignoreUnknownKeys = true }
    private val file: File get() = File(context.filesDir, "store/secure_notes.enc")

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }

    private fun encrypt(plain: ByteArray): ByteArray {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, key())
        return c.iv + c.doFinal(plain)
    }

    private fun decrypt(data: ByteArray): ByteArray {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, data.copyOfRange(0, IV_BYTES)))
        return c.doFinal(data, IV_BYTES, data.size - IV_BYTES)
    }

    /** Crash-safe write: AtomicFile keeps the previous version until the new one is fully on disk. */
    private fun write(list: List<Note>) {
        val f = file
        f.parentFile?.mkdirs()
        val atomic = android.util.AtomicFile(f)
        val out = atomic.startWrite()
        try {
            out.write(encrypt(json.encodeToString(list).toByteArray(Charsets.UTF_8)))
            atomic.finishWrite(out)
        } catch (e: Exception) {
            atomic.failWrite(out)
            throw e
        }
    }

    private fun decode(f: File): List<Note> =
        json.decodeFromString(String(decrypt(android.util.AtomicFile(f).readFully()), Charsets.UTF_8))

    private val corruptFile: File get() = File(file.parentFile, "secure_notes.enc.corrupt")

    /** True when the last [all] call found a notes file it could not decrypt (the old file was kept as a backup, not deleted). */
    @Volatile var lastLoadFailed: Boolean = false
        private set

    /**
     * Never returns "empty" for an unreadable file without keeping the data: a file that fails to decrypt is renamed to
     * `.corrupt` (so a later save can't overwrite it), and on the next open we try that backup again in case the failure was temporary.
     */
    fun all(): List<Note> {
        val f = file
        val hasMain = f.exists() || File(f.path + ".bak").exists()
        if (hasMain) {
            return try {
                decode(f).also { lastLoadFailed = false }
            } catch (e: Exception) {
                quarantine(f)
                lastLoadFailed = true
                emptyList()
            }
        }
        // No main file: maybe an earlier failure was only temporary — try the quarantined copy again.
        val bad = corruptFile
        if (bad.exists()) {
            runCatching { decode(bad) }.getOrNull()?.let { restored ->
                if (bad.renameTo(f)) { lastLoadFailed = false; return restored }
            }
            lastLoadFailed = true
            return emptyList()
        }
        lastLoadFailed = false
        return migrateLegacy()
    }

    private fun quarantine(f: File) {
        val target = if (corruptFile.exists()) File(f.parentFile, "secure_notes.enc.corrupt.${System.currentTimeMillis()}") else corruptFile
        if (!f.renameTo(target)) runCatching { f.copyTo(target, overwrite = true); f.delete() }
        File(f.path + ".bak").delete()
    }

    fun save(note: Note) {
        val current = all().toMutableList()
        val index = current.indexOfFirst { it.id == note.id }
        if (index >= 0) current[index] = note else current.add(0, note)
        write(current)
    }

    fun delete(id: Long) = write(all().filterNot { it.id == id })

    /** One-time import from the pre-1.3 EncryptedSharedPreferences file. */
    private fun migrateLegacy(): List<Note> {
        val legacy = runCatching {
            val masterKey = MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
            val prefs = EncryptedSharedPreferences.create(
                context, "secure_notes_prefs", masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
            )
            prefs.getString("notes", null)?.let { json.decodeFromString<List<Note>>(it) }
        }.getOrNull() ?: return emptyList()
        if (legacy.isNotEmpty()) {
            val saved = runCatching { write(legacy) }.isSuccess
            if (saved) context.deleteSharedPreferences("secure_notes_prefs")
        }
        return legacy
    }
}
