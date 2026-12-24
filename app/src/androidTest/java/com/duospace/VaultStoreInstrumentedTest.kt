package com.duospace

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.ByteArrayInputStream
import java.io.File
import java.util.UUID
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class VaultStoreInstrumentedTest {
    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun encryptedFileRoundTripsAndDeletes() {
        val store = VaultStore(context)
        val original = "DuoSpace encrypted vault test".toByteArray()
        val id = store.add("test-${UUID.randomUUID()}.txt", original)
        try {
            assertArrayEquals(original, store.read(id))
            assertTrue(store.list().any { it.id == id })
        } finally {
            store.delete(id)
        }
        assertFalse(File(context.filesDir, "vault/$id.dsv").exists())
    }

    @Test
    fun streamingImportPreservesContentAndEncryptedMetadata() {
        val store = VaultStore(context)
        val original = ByteArray(2 * 1024 * 1024) { (it % 251).toByte() }
        val id = store.add("private-photo.bin", ByteArrayInputStream(original), "application/octet-stream")
        try {
            val entry = store.list().first { it.id == id }
            assertEquals("private-photo.bin", entry.name)
            assertEquals(original.size.toLong(), entry.bytes)
            val rawContent = File(context.filesDir, "vault/$id.dsv").readBytes()
            val rawMetadata = File(context.filesDir, "vault/$id.meta").readBytes()
            assertFalse(String(rawContent, Charsets.ISO_8859_1).contains("private-photo.bin"))
            assertFalse(String(rawMetadata, Charsets.ISO_8859_1).contains("private-photo.bin"))
            assertArrayEquals(original, store.openContentInputStream(id).use { it.readBytes() })
        } finally {
            store.delete(id)
        }
    }

    @Test
    fun emptyFilesAreRejected() {
        val store = VaultStore(context)
        assertThrows(IllegalArgumentException::class.java) {
            store.add("empty.txt", byteArrayOf())
        }
    }

    @Test
    fun modifiedCiphertextFailsAuthentication() {
        val store = VaultStore(context)
        val id = store.add("tamper-test.txt", "authenticated".toByteArray())
        val file = File(context.filesDir, "vault/$id.dsv")
        try {
            val encrypted = file.readBytes()
            encrypted[encrypted.lastIndex] = (encrypted.last().toInt() xor 1).toByte()
            file.writeBytes(encrypted)
            assertThrows(Exception::class.java) { store.read(id) }
        } finally {
            store.delete(id)
        }
    }

    @Test
    fun metadataIsAuthenticated() {
        val store = VaultStore(context)
        val id = store.add("private.txt", "secret".toByteArray())
        val metadata = File(context.filesDir, "vault/$id.meta")
        try {
            val bytes = metadata.readBytes()
            bytes[bytes.lastIndex] = (bytes.last().toInt() xor 1).toByte()
            metadata.writeBytes(bytes)
            assertFalse(store.list().any { it.id == id })
        } finally {
            store.delete(id)
        }
    }
    @Test
    fun encryptedBackupRestoresAcrossVaultInstances() {
        val store = VaultStore(context)
        val original = "portable backup payload".toByteArray()
        val id = store.add("backup-source.txt", original)
        val backup = java.io.ByteArrayOutputStream()
        try {
            store.exportEncryptedBackup(backup, "correct horse battery".toCharArray())
            val restored = store.restoreEncryptedBackup(ByteArrayInputStream(backup.toByteArray()), "correct horse battery".toCharArray())
            assertTrue(restored >= 1)
            val restoredEntry = store.list().first { it.id != id && it.name == "backup-source.txt" }
            assertArrayEquals(original, store.read(restoredEntry.id))
            store.delete(restoredEntry.id)
        } finally { store.delete(id) }
    }

    @Test
    fun wrongPassphraseDoesNotChangeVaultAndIsClearedFromMemory() {
        val store = VaultStore(context)
        val id = store.add("backup-protected.txt", "secret backup".toByteArray())
        val backup = java.io.ByteArrayOutputStream()
        try {
            store.exportEncryptedBackup(backup, "correct horse battery".toCharArray())
            val existingIds = store.list().map { it.id }.toSet()
            val wrongPassphrase = "incorrect passphrase".toCharArray()
            try {
                assertThrows(IllegalArgumentException::class.java) {
                    store.restoreEncryptedBackup(ByteArrayInputStream(backup.toByteArray()), wrongPassphrase)
                }
            } finally {
                assertArrayEquals(CharArray(wrongPassphrase.size) { '\\u0000' }, wrongPassphrase)
                (store.list().map { it.id }.toSet() - existingIds).forEach { store.delete(it) }
            }
            assertEquals(existingIds, store.list().map { it.id }.toSet())
        } finally { store.delete(id) }
    }


    @Test
    fun damagedAndTruncatedBackupsRollbackAllRestoredEntries() {
        val store = VaultStore(context)
        val sourceId = store.add("rollback-source.txt", "rollback payload".toByteArray())
        try {
            val backup = java.io.ByteArrayOutputStream()
            store.exportEncryptedBackup(backup, "rollback backup passphrase".toCharArray())
            val validArchive = backup.toByteArray()
            val existingIds = store.list().map { it.id }.toSet()

            val damagedArchive = validArchive.copyOf().also { bytes ->
                bytes[bytes.lastIndex] = (bytes.last().toInt() xor 0x01).toByte()
            }
            assertThrows(Exception::class.java) {
                store.restoreEncryptedBackup(
                    ByteArrayInputStream(damagedArchive),
                    "rollback backup passphrase".toCharArray()
                )
            }
            assertEquals(existingIds, store.list().map { it.id }.toSet())

            val truncatedArchive = validArchive.copyOf(validArchive.size - 5)
            assertThrows(Exception::class.java) {
                store.restoreEncryptedBackup(
                    ByteArrayInputStream(truncatedArchive),
                    "rollback backup passphrase".toCharArray()
                )
            }
            assertEquals(existingIds, store.list().map { it.id }.toSet())
        } finally {
            store.delete(sourceId)
        }
    }

    @Test
    fun legacyVaultEntriesUsePlaintextSizeInPortableBackup() {
        val store = VaultStore(context)
        val legacyKeyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val alias = "duospace.vault.aes"
        val legacyKey = (legacyKeyStore.getKey(alias, null) as? SecretKey) ?: run {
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
            generator.generateKey()
        }
        val legacyName = "731_legacy-backup.txt.vault"
        val legacyFile = File(context.filesDir, "vault/$legacyName")
        val original = ByteArray(4096) { (it % 239).toByte() }
        val encryptor = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.ENCRYPT_MODE, legacyKey)
        }
        legacyFile.writeBytes(encryptor.iv + encryptor.doFinal(original))
        var restoredId: String? = null
        try {
            val entry = store.list().first { it.id == legacyName }
            assertEquals(original.size.toLong(), entry.bytes)

            val backup = java.io.ByteArrayOutputStream()
            store.exportEncryptedBackup(backup, "legacy portable backup passphrase".toCharArray())
            store.restoreEncryptedBackup(
                ByteArrayInputStream(backup.toByteArray()),
                "legacy portable backup passphrase".toCharArray()
            )
            val restored = store.list().first { it.id != legacyName && it.name == "legacy-backup.txt" }
            restoredId = restored.id
            assertEquals(original.size.toLong(), restored.bytes)
            assertArrayEquals(original, store.read(restored.id))
        } finally {
            restoredId?.let { store.delete(it) }
            legacyFile.delete()
        }
    }

}
