package pl.nightbosman.klisza.core.transfer

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.ProviderException
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*

class PairingStore(context: Context) {
    private val file = AtomicFile(File(context.noBackupFilesDir, "ciemnia-pairing"))
    private val lock = Mutex()
    private val revision = MutableStateFlow(0L)
    private var loaded = false
    private var cached: PairedDevice? = null
    val pairingChanges = revision.asStateFlow()

    suspend fun read(): PairedDevice? = access { cachedDevice() }

    suspend fun save(device: PairedDevice) = access {
        write(encode(device))
        cached = device
        loaded = true
        revision.update { it + 1 }
    }

    suspend fun forget(expected: UUID?) = access {
        if (expected == null || cachedDevice()?.deviceId == expected) {
            write(byteArrayOf())
            cached = null
            loaded = true
            revision.update { it + 1 }
        }
    }

    suspend fun rememberAddress(deviceId: UUID, address: CiemniaAddress): PairedDevice? =
        changeAddresses(deviceId) { it.copy(lastSuccessful = address) }

    suspend fun setManualAddress(deviceId: UUID, address: CiemniaAddress?): PairedDevice? =
        changeAddresses(deviceId) { it.copy(manual = address) }

    private suspend fun changeAddresses(deviceId: UUID, change: (CiemniaAddresses) -> CiemniaAddresses): PairedDevice? = access {
        val device = cachedDevice()?.takeIf { it.deviceId == deviceId } ?: return@access null
        val addresses = change(device.addresses)
        if (addresses == device.addresses) return@access device
        device.withAddresses(addresses).also {
            write(encode(it))
            cached = it
            loaded = true
        }
    }

    private fun cachedDevice(): PairedDevice? {
        if (loaded) return cached
        return readDevice().also {
            cached = it
            loaded = true
        }
    }

    private suspend fun <T> access(operation: () -> T): T = withContext(Dispatchers.IO) {
        lock.withLock {
            try {
                operation()
            } catch (failure: GeneralSecurityException) {
                throw IOException("Pairing protection failed", failure)
            } catch (failure: ProviderException) {
                throw IOException("Pairing protection failed", failure)
            } catch (_: IllegalArgumentException) {
                throw IOException("Invalid pairing record")
            }
        }
    }

    private fun readDevice(): PairedDevice? {
        val bytes = try {
            file.readFully()
        } catch (failure: FileNotFoundException) {
            if (file.baseFile.exists()) throw failure
            return null
        }
        if (bytes.isEmpty()) return null
        require(bytes.size > IV_BYTES + 1 && bytes[0] == FORMAT)
        val cipher = Cipher.getInstance(CIPHER)
        val key = keyStore().getKey(KEY_ALIAS, null) as? SecretKey ?: throw IOException("Missing pairing key")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, bytes, 1, IV_BYTES))
        return decode(cipher.doFinal(bytes, 1 + IV_BYTES, bytes.size - 1 - IV_BYTES))
    }

    private fun write(plaintext: ByteArray) {
        val bytes = if (plaintext.isEmpty()) plaintext else {
            val key = keyStore().getKey(KEY_ALIAS, null) as? SecretKey ?: createKey()
            val cipher = Cipher.getInstance(CIPHER)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            check(cipher.iv.size == IV_BYTES)
            byteArrayOf(FORMAT) + cipher.iv + cipher.doFinal(plaintext)
        }
        val stream = file.startWrite()
        try {
            stream.write(bytes)
            stream.fd.sync()
            file.finishWrite(stream)
        } catch (failure: IOException) {
            file.failWrite(stream)
            throw failure
        }
        if (!file.readFully().contentEquals(bytes)) throw IOException("Pairing record was not replaced")
    }

    private fun keyStore(): KeyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    private fun createKey(): SecretKey = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        .apply {
            init(KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build())
        }.generateKey()

    private fun encode(device: PairedDevice): ByteArray = buildJsonObject {
        put("deviceId", device.deviceId.toString())
        put("deviceToken", device.credentials.deviceToken)
        put("fingerprint", device.fingerprint.hex)
        put("name", device.name)
        put("appVersion", device.appVersion)
        putJsonArray("fromPairing") {
            for (address in device.addresses.fromPairing) add(address.encode())
        }
        device.addresses.lastSuccessful?.let { put("lastSuccessful", it.encode()) }
        device.addresses.manual?.let { put("manual", it.encode()) }
    }.toString().encodeToByteArray()

    private fun decode(bytes: ByteArray): PairedDevice {
        val json = Json.parseToJsonElement(bytes.decodeToString()).jsonObject
        fun text(name: String): String? = json[name]?.jsonPrimitive?.contentOrNull
        val pin = requireNotNull(text("fingerprint")?.let(CertificateFingerprint::fromHex))
        val credentials = DeviceCredentials(UUID.fromString(requireNotNull(text("deviceId"))),
            requireNotNull(text("deviceToken")))
        val addresses = CiemniaAddresses(
            lastSuccessful = text("lastSuccessful")?.let(::decodeAddress),
            fromPairing = json.getValue("fromPairing").jsonArray.map { decodeAddress(it.jsonPrimitive.content) },
            manual = text("manual")?.let(::decodeAddress),
        )
        return PairedDevice(pin, requireNotNull(text("name")), requireNotNull(text("appVersion")), addresses, credentials)
    }

    private fun CiemniaAddress.encode(): String = "${ipv4.hostAddress}:$port"

    private fun decodeAddress(value: String): CiemniaAddress = requireNotNull(CiemniaAddress.parse(value))

    private companion object {
        const val KEY_ALIAS = "ciemnia-pairing-v1"
        const val CIPHER = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val FORMAT: Byte = 1
    }
}
