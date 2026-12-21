package com.duospace

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class VaultStore(context: Context) {
    private val directory = File(context.filesDir, "vault").apply { mkdirs() }
    private val alias = "duospace.vault.aes"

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

    fun add(name: String, bytes: ByteArray): String {
        require(bytes.isNotEmpty()) { "File is empty" }
        val safeName = name.substringAfterLast('/').substringAfterLast('\\')
            .replace(Regex("[^A-Za-z0-9._ -]"), "_").take(80).ifBlank { "private-file" }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val encrypted = cipher.iv + cipher.doFinal(bytes)
        val id = "${System.currentTimeMillis()}_${safeName}.vault"
        File(directory, id).writeBytes(encrypted)
        return id
    }

    fun list(): List<VaultEntry> = directory.listFiles()
        ?.filter { it.isFile && it.name.endsWith(".vault") }
        ?.sortedByDescending { it.lastModified() }
        ?.map { VaultEntry(it.name, it.name.substringAfter('_').removeSuffix(".vault"), it.length()) }
        ?: emptyList()

    fun read(id: String): ByteArray {
        require(id.endsWith(".vault") && !id.contains('/') && !id.contains('\\')) { "Invalid item" }
        val data = File(directory, id).readBytes()
        require(data.size > 12) { "Invalid encrypted file" }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, data.copyOfRange(0, 12)))
        return cipher.doFinal(data.copyOfRange(12, data.size))
    }

    fun delete(id: String) {
        require(id.endsWith(".vault") && !id.contains('/') && !id.contains('\\')) { "Invalid item" }
        File(directory, id).delete()
    }
}

data class VaultEntry(val id: String, val name: String, val bytes: Long) {
    val readableSize: String
        get() = if (bytes < 1024) "$bytes B" else if (bytes < 1024 * 1024)
            "${bytes / 1024} KB" else "${bytes / (1024 * 1024)} MB"
}
