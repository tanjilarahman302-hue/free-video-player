package com.example.security

import android.content.Context
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.KeyStore
import java.security.MessageDigest
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts and decrypts private vault media and metadata using an Android Keystore AES-256-GCM key.
 * Uses chunked AES-256-GCM (FVENC2) so multi-gigabyte videos stream in ~512KB RAM without OOM,
 * while remaining backwards-compatible with legacy single-stream (v1) vault files.
 */
class VaultCryptoManager(
    private val context: Context?,
    private val keyOverride: SecretKey? = null
) {
    constructor(context: Context) : this(context, null)

    companion object {
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val KEY_ALIAS = "free_video_vault_aes_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
        private const val LEGACY_BUFFER_SIZE = 64 * 1024
        private const val CHUNK_SIZE = 512 * 1024
        private val MAGIC_V2 = byteArrayOf('F'.code.toByte(), 'V'.code.toByte(), 'E'.code.toByte(), 'N'.code.toByte(), 'C'.code.toByte(), '2'.code.toByte())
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
        get() = File(requireNotNull(context).filesDir, "vault").apply {
            if (!exists()) mkdirs()
            val noMedia = File(this, ".nomedia")
            if (!noMedia.exists()) runCatching { noMedia.createNewFile() }
        }

    private val tempPlayDir: File
        get() = File(requireNotNull(context).cacheDir, "vault_play").apply {
            if (!exists()) mkdirs()
            val noMedia = File(this, ".nomedia")
            if (!noMedia.exists()) runCatching { noMedia.createNewFile() }
        }

    private fun getOrCreateKey(allowResetIfEmpty: Boolean = false): SecretKey {
        keyOverride?.let { return it }
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = runCatching { keyStore.getKey(KEY_ALIAS, null) as? SecretKey }.getOrNull()
        if (existing != null) {
            if (!allowResetIfEmpty) return existing
            val usable = runCatching {
                Cipher.getInstance(TRANSFORMATION).init(Cipher.ENCRYPT_MODE, existing)
                true
            }.getOrDefault(false)
            if (usable) return existing
            val hasVaultFiles = vaultDir.listFiles()?.any { it.name != ".nomedia" } == true
            if (hasVaultFiles) return existing
            runCatching { keyStore.deleteEntry(KEY_ALIAS) }
        }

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
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey(allowResetIfEmpty = true))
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
            val outFile = File(vaultDir, "${UUID.randomUUID()}.fvenc")
            try {
                requireNotNull(context).contentResolver.openInputStream(sourceUri)?.use { input ->
                    FileOutputStream(outFile).use { fos ->
                        encryptStreamV2(input, fos)
                    }
                } ?: error("Unable to open selected video stream")
                require(outFile.exists() && outFile.length() > MAGIC_V2.size + 1) {
                    "Encrypted file verification failed"
                }
                outFile
            } catch (t: Throwable) {
                runCatching { outFile.delete() }
                throw t
            }
        }
    }

    internal fun encryptStreamV2(input: InputStream, out: OutputStream) {
        val secretKey = getOrCreateKey(allowResetIfEmpty = true)
        val buffer = ByteArray(CHUNK_SIZE)
        val dos = DataOutputStream(out)
        dos.write(MAGIC_V2)

        var chunkIndex = 0L
        while (true) {
            val read = readFullyUpTo(input, buffer)
            if (read <= 0) break

            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey)
            val iv = cipher.iv
            require(iv.size in 1..64) { "Invalid cipher IV size" }
            cipher.updateAAD(chunkAad(chunkIndex))
            val encrypted = cipher.doFinal(buffer, 0, read)

            dos.writeByte(iv.size)
            dos.write(iv)
            dos.writeInt(encrypted.size)
            dos.write(encrypted)
            chunkIndex++
        }
        // End-of-stream sentinel (ivLen = 0) so truncation is detected
        dos.writeByte(0)
        dos.flush()
    }

    internal fun decryptStream(inputFactory: () -> InputStream, out: OutputStream) {
        inputFactory().use { peekStream ->
            val magic = ByteArray(MAGIC_V2.size)
            val magicRead = readFullyUpTo(peekStream, magic)
            if (magicRead == MAGIC_V2.size && magic.contentEquals(MAGIC_V2)) {
                decryptV2AfterMagic(peekStream, out)
                return
            }
        }
        // Legacy v1 single-stream fallback
        inputFactory().use { legacyStream ->
            val ivLen = legacyStream.read()
            require(ivLen in 1..64) { "Invalid vault header" }
            val iv = ByteArray(ivLen)
            val readIv = readFullyUpTo(legacyStream, iv)
            require(readIv == ivLen) { "Corrupted vault IV" }

            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            CipherInputStream(legacyStream, cipher).use { cis ->
                val buffer = ByteArray(LEGACY_BUFFER_SIZE)
                var read: Int
                while (cis.read(buffer).also { read = it } != -1) {
                    out.write(buffer, 0, read)
                }
                out.flush()
            }
        }
    }

    private fun decryptV2AfterMagic(input: InputStream, out: OutputStream) {
        val secretKey = getOrCreateKey()
        val dis = DataInputStream(input)
        var chunkIndex = 0L
        while (true) {
            val ivLen = dis.readUnsignedByte()
            if (ivLen == 0) break
            require(ivLen in 1..64) { "Invalid vault IV length" }
            val iv = ByteArray(ivLen)
            dis.readFully(iv)

            val cipherLen = dis.readInt()
            require(cipherLen in 1..(CHUNK_SIZE + 1024)) { "Corrupted vault chunk length: $cipherLen" }
            val cipherBytes = ByteArray(cipherLen)
            dis.readFully(cipherBytes)

            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.updateAAD(chunkAad(chunkIndex))
            val plain = cipher.doFinal(cipherBytes)
            out.write(plain)
            chunkIndex++
        }
        out.flush()
    }

    suspend fun decryptVaultFileToStream(vaultFileName: String, out: OutputStream): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val encFile = resolveSafeVaultFile(vaultFileName)
                require(encFile.exists()) { "Encrypted vault file not found" }
                decryptStream({ FileInputStream(encFile) }, out)
            }
        }

    suspend fun decryptVaultFileForPlayback(vaultFileName: String, extension: String = "mp4"): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val safeExt = extension.filter { it.isLetterOrDigit() }.ifBlank { "mp4" }.take(6)
                val tempFile = File(tempPlayDir, "play_${System.currentTimeMillis()}.$safeExt")
                try {
                    FileOutputStream(tempFile).use { fos ->
                        decryptVaultFileToStream(vaultFileName, fos).getOrThrow()
                    }
                    tempFile
                } catch (t: Throwable) {
                    runCatching { tempFile.delete() }
                    throw t
                }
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

    private fun chunkAad(chunkIndex: Long): ByteArray {
        val out = ByteArrayOutputStream(8)
        DataOutputStream(out).writeLong(chunkIndex)
        return out.toByteArray()
    }

    private fun readFullyUpTo(input: InputStream, buffer: ByteArray): Int {
        var total = 0
        while (total < buffer.size) {
            val n = input.read(buffer, total, buffer.size - total)
            if (n == -1) break
            total += n
        }
        return if (total == 0) -1 else total
    }
}
