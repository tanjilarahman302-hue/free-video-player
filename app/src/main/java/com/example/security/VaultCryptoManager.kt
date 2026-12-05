package com.example.security

import android.content.Context
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.OutputStream
import java.security.KeyStore
import java.security.MessageDigest
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts and decrypts private vault media and metadata using an Android Keystore AES-256-GCM key.
 * Streams media in 64KB chunks and marks vault directories with .nomedia to keep them hidden from MediaStore.
 */
class VaultCryptoManager(private val context: Context) {

    companion object {
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val KEY_ALIAS = "free_video_vault_aes_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
        private const val BUFFER_SIZE = 64 * 1024
    }

    data class VaultMetadataPayload(
        val title: String,
        val displayName: String,
        val folderName: String,
        val mimeType: String,
        val durationMs: Long,
        val mediaType: String
    )

    private val vaultDir: File
        get() = File(context.filesDir, "vault").apply {
            if (!exists()) mkdirs()
            val noMedia = File(this, ".nomedia")
            if (!noMedia.exists()) runCatching { noMedia.createNewFile() }
        }

    private val tempPlayDir: File
        get() = File(context.cacheDir, "vault_play").apply {
            if (!exists()) mkdirs()
            val noMedia = File(this, ".nomedia")
            if (!noMedia.exists()) runCatching { noMedia.createNewFile() }
        }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    private fun resolveSafeVaultFile(vaultFileName: String): File {
        require(vaultFileName.isNotBlank() && !vaultFileName.contains('/') && !vaultFileName.contains('\\')) {
            "Invalid vault filename"
        }
        val baseCanonical = vaultDir.canonicalPath
        val target = File(vaultDir, vaultFileName)
        require(target.canonicalPath.startsWith(baseCanonical + File.separator)) {
            "Invalid vault path"
        }
        return target
    }

    fun digestSourceUri(uri: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(uri.toByteArray(Charsets.UTF_8))
        return "sha256:" + digest.joinToString("") { "%02x".format(it) }
    }

    fun encryptMetadata(payload: VaultMetadataPayload): String {
        val json = JSONObject().apply {
            put("title", payload.title)
            put("displayName", payload.displayName)
            put("folderName", payload.folderName)
            put("mimeType", payload.mimeType)
            put("durationMs", payload.durationMs)
            put("mediaType", payload.mediaType)
        }.toString()

        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val encrypted = cipher.doFinal(json.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(1 + iv.size + encrypted.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(encrypted, 0, combined, 1 + iv.size, encrypted.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    fun decryptMetadata(encoded: String?): VaultMetadataPayload? {
        if (encoded.isNullOrBlank()) return null
        return runCatching {
            val combined = Base64.decode(encoded, Base64.NO_WRAP)
            require(combined.size > 14) { "Invalid metadata blob" }
            val ivLen = combined[0].toInt() and 0xFF
            require(ivLen in 1..64 && combined.size > 1 + ivLen) { "Invalid metadata IV" }
            val iv = combined.copyOfRange(1, 1 + ivLen)
            val cipherBytes = combined.copyOfRange(1 + ivLen, combined.size)

            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            val plainJson = String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
            val obj = JSONObject(plainJson)
            VaultMetadataPayload(
                title = obj.optString("title", "Locked Video"),
                displayName = obj.optString("displayName", "video.mp4"),
                folderName = obj.optString("folderName", "Movies"),
                mimeType = obj.optString("mimeType", "video/mp4"),
                durationMs = obj.optLong("durationMs", 0L),
                mediaType = obj.optString("mediaType", "VIDEO")
            )
        }.getOrNull()
    }

    suspend fun encryptUriToVault(sourceUri: Uri): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            val iv = cipher.iv
            val outFile = File(vaultDir, "${UUID.randomUUID()}.fvenc")

            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(outFile).use { fos ->
                    fos.write(iv.size)
                    fos.write(iv)
                    CipherOutputStream(fos, cipher).use { cos ->
                        val buffer = ByteArray(BUFFER_SIZE)
                        var read: Int
                        while (input.read(buffer).also { read = it } != -1) {
                            cos.write(buffer, 0, read)
                        }
                        cos.flush()
                    }
                }
            } ?: error("Unable to open selected media stream")

            require(outFile.exists() && outFile.length() > 16L) { "Encrypted file verification failed" }
            outFile
        }
    }

    suspend fun decryptVaultFileToStream(vaultFileName: String, out: OutputStream): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val encFile = resolveSafeVaultFile(vaultFileName)
                require(encFile.exists()) { "Encrypted vault file not found" }

                FileInputStream(encFile).use { fis ->
                    val ivLen = fis.read()
                    require(ivLen in 1..64) { "Invalid vault header" }
                    val iv = ByteArray(ivLen)
                    val readIv = fis.read(iv)
                    require(readIv == ivLen) { "Corrupted vault IV" }

                    val cipher = Cipher.getInstance(TRANSFORMATION)
                    cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))

                    CipherInputStream(fis, cipher).use { cis ->
                        val buffer = ByteArray(BUFFER_SIZE)
                        var read: Int
                        while (cis.read(buffer).also { read = it } != -1) {
                            out.write(buffer, 0, read)
                        }
                        out.flush()
                    }
                }
            }
        }

    suspend fun decryptVaultFileForPlayback(vaultFileName: String, extension: String = "mp4"): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val safeExt = extension.filter { it.isLetterOrDigit() }.ifBlank { "mp4" }.take(6)
                val tempFile = File(tempPlayDir, "play_${System.currentTimeMillis()}.$safeExt")
                FileOutputStream(tempFile).use { fos ->
                    decryptVaultFileToStream(vaultFileName, fos).getOrThrow()
                }
                tempFile
            }
        }

    fun deleteVaultFile(vaultFileName: String) {
        runCatching { resolveSafeVaultFile(vaultFileName).delete() }
    }

    fun getVaultSizeBytes(): Long {
        return vaultDir.listFiles()?.filter { it.name != ".nomedia" }?.sumOf { it.length() } ?: 0L
    }

    fun wipeTempPlaybackFiles() {
        tempPlayDir.listFiles()?.filter { it.name != ".nomedia" }?.forEach { it.delete() }
    }
}
