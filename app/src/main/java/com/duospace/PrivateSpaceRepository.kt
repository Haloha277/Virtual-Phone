package com.duospace

import android.content.Context
import java.io.InputStream

/**
 * Domain-facing storage contract. UI and platform bridges depend on this
 * abstraction rather than directly managing encrypted files.
 */
interface PrivateSpaceRepository {
    fun items(): List<VaultEntry>
    fun importFile(name: String, input: InputStream, mimeType: String): String
    fun openFile(id: String): InputStream
    fun readFile(id: String): ByteArray
    fun deleteFile(id: String)
}

/** Android implementation backed by app-private storage and Android Keystore. */
class EncryptedPrivateSpaceRepository(context: Context) : PrivateSpaceRepository {
    private val vault = VaultStore(context.applicationContext)

    override fun items(): List<VaultEntry> = vault.list()

    override fun importFile(name: String, input: InputStream, mimeType: String): String =
        vault.add(name, input, mimeType)

    override fun openFile(id: String): InputStream = vault.openContentInputStream(id)

    override fun readFile(id: String): ByteArray = vault.read(id)

    override fun deleteFile(id: String) = vault.delete(id)
}
