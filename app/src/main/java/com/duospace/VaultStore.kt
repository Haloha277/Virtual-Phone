package com.duospace

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * App-private encrypted storage. Names and MIME metadata are encrypted separately
 * from content. Content is streamed so large files do not need to fit in RAM.
 */
class VaultStore(context: Context) {
    private val directory = File(context.filesDir, "vault").apply { mkdirs() }
    private val alias = "duospace.vault.aes.v2"
    private val magic = byteArrayOf(0x44, 0x53, 0x56, 0x32) // DSV2
    private val bufferSize = 64 * 1024

    init {
        val files = directory.listFiles().orEmpty()
        files.filter { it.name.endsWith(".tmp") }.forEach { it.delete() }
        val metadataIds = files.filter { it.name.endsWith(".meta") }
            .map { it.name.removeSuffix(".meta") }.toSet()
        files.filter { it.name.endsWith(".dsv") }
            .filter { it.name.removeSuffix(".dsv") !in metadataIds }
            .forEach { it.delete() }
    }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                alias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    @Synchronized
    fun add(name: String, bytes: ByteArray): String =
        add(name, ByteArrayInputStream(bytes), "application/octet-stream")

    @Synchronized
    fun add(name: String, input: InputStream, mimeType: String = "application/octet-stream"): String {
        val displayName = safeDisplayName(name)
        val id = UUID.randomUUID().toString()
        val contentFile = File(directory, "$id.dsv")
        val contentTemp = File(directory, "$id.dsv.tmp")
        val metaFile = File(directory, "$id.meta")
        val metaTemp = File(directory, "$id.meta.tmp")
        var total = 0L
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key())
            cipher.updateAAD(id.toByteArray(Charsets.UTF_8))
            FileOutputStream(contentTemp).use { raw ->
                raw.write(magic)
                raw.write(cipher.iv)
                CipherOutputStream(raw, cipher).use { encrypted ->
                    val plain = DataOutputStream(encrypted)
                    plain.writeUTF(displayName)
                    val buffer = ByteArray(bufferSize)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        if (read == 0) continue
                        plain.write(buffer, 0, read)
                        total += read
                    }
                    plain.flush()
                }
            }
            require(total > 0) { "File is empty" }
            writeMetadata(metaTemp, id, displayName, mimeType, total)
            check(contentTemp.renameTo(contentFile)) { "Could not finalize encrypted file" }
            check(metaTemp.renameTo(metaFile)) { "Could not finalize encrypted metadata" }
            return id
        } catch (error: Exception) {
            contentTemp.delete()
            metaTemp.delete()
            contentFile.delete()
            metaFile.delete()
            throw error
        } finally {
            runCatching { input.close() }
        }
    }

    fun list(): List<VaultEntry> {
        val modern = directory.listFiles()?.filter { it.isFile && it.name.endsWith(".dsv") }
            ?.mapNotNull { file ->
                val id = file.name.removeSuffix(".dsv")
                runCatching {
                    val metadata = readMetadata(id)
                    VaultEntry(id, metadata.name, metadata.size, metadata.mimeType)
                }.getOrNull()
            }.orEmpty()

        // Read-only compatibility for files created by the early 0.1.0 format.
        val legacy = directory.listFiles()?.filter { it.isFile && it.name.endsWith(".vault") }
            ?.map { file ->
                VaultEntry(file.name, file.name.substringAfter('_').removeSuffix(".vault"), file.length(),
                    "application/octet-stream")
            }.orEmpty()

        return (modern + legacy).sortedByDescending { entry ->
            File(directory, if (entry.id.endsWith(".vault")) entry.id else "${entry.id}.dsv").lastModified()
        }
    }

    fun openInputStream(id: String): InputStream {
        if (id.endsWith(".vault")) return ByteArrayInputStream(readLegacy(id))
        require(isValidId(id)) { "Invalid item" }
        val file = File(directory, "$id.dsv")
        require(file.isFile) { "File not found" }
        val raw = DataInputStream(FileInputStream(file))
        val header = ByteArray(magic.size)
        raw.readFully(header)
        require(header.contentEquals(magic)) { raw.close(); "Invalid encrypted file" }
        val iv = ByteArray(12)
        raw.readFully(iv)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
        cipher.updateAAD(id.toByteArray(Charsets.UTF_8))
        return CipherInputStream(raw, cipher)
    }

    fun openContentInputStream(id: String): InputStream {
        if (id.endsWith(".vault")) return ByteArrayInputStream(readLegacy(id))
        val plain = DataInputStream(openInputStream(id))
        val storedName = plain.readUTF()
        require(storedName.isNotBlank()) { "Invalid vault metadata" }
        return plain
    }

    fun read(id: String): ByteArray =
        openContentInputStream(id).use { it.readBytes() }

    @Synchronized
    fun delete(id: String) {
        if (id.endsWith(".vault")) {
            require(id.matches(Regex("[0-9]+_[A-Za-z0-9._ -]+\\.vault"))) { "Invalid item" }
            File(directory, id).delete()
            return
        }
        require(isValidId(id)) { "Invalid item" }
        File(directory, "$id.dsv").delete()
        File(directory, "$id.meta").delete()
    }

    private fun writeMetadata(file: File, id: String, name: String, mime: String, size: Long) {
        val output = ByteArrayOutputStream()
        DataOutputStream(output).use {
            it.writeUTF(name)
            it.writeUTF(mime.take(160))
            it.writeLong(size)
        }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        cipher.updateAAD("$id:meta".toByteArray(Charsets.UTF_8))
        val encrypted = cipher.iv + cipher.doFinal(output.toByteArray())
        file.writeBytes(encrypted)
    }

    private fun readMetadata(id: String): VaultMetadata {
        val bytes = File(directory, "$id.meta").readBytes()
        require(bytes.size > 28) { "Invalid metadata" }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes.copyOfRange(0, 12)))
        cipher.updateAAD("$id:meta".toByteArray(Charsets.UTF_8))
        val plain = DataInputStream(ByteArrayInputStream(cipher.doFinal(bytes.copyOfRange(12, bytes.size))))
        return VaultMetadata(plain.readUTF(), plain.readUTF(), plain.readLong())
    }

    private fun readLegacy(id: String): ByteArray {
        require(id.endsWith(".vault") && !id.contains('/') && !id.contains('\\')) { "Invalid item" }
        val data = File(directory, id).readBytes()
        require(data.size > 12) { "Invalid encrypted file" }
        val oldKey = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            .getKey("duospace.vault.aes", null) as? SecretKey
            ?: error("Legacy vault key is unavailable")
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, oldKey, GCMParameterSpec(128, data.copyOfRange(0, 12)))
        return cipher.doFinal(data.copyOfRange(12, data.size))
    }

    private fun isValidId(id: String): Boolean =
        runCatching { UUID.fromString(id).toString() == id }.getOrDefault(false)

    private fun safeDisplayName(value: String): String =
        value.substringAfterLast('/').substringAfterLast('\\')
            .filterNot { it.isISOControl() }.take(180).ifBlank { "private-file" }

    private data class VaultMetadata(val name: String, val mimeType: String, val size: Long)
}

data class VaultEntry(
    val id: String,
    val name: String,
    val bytes: Long,
    val mimeType: String = "application/octet-stream"
) {
    val readableSize: String
        get() = if (bytes < 1024) "$bytes B" else if (bytes < 1024 * 1024)
            "${bytes / 1024} KB" else "${bytes / (1024 * 1024)} MB"
}
