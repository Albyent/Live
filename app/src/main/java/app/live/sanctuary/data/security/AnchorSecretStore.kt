package app.live.sanctuary.data.security

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import app.live.sanctuary.domain.AnchorKind
import java.security.MessageDigest
import java.security.SecureRandom

data class SaltedTokenHash(
    val saltHex: String,
    val hashHex: String
)

/**
 * Pure JVM-testable cryptographic generator and constant-time verifier for
 * physical Room Anchor and Bible Bookmark QR tokens.
 */
object AnchorTokenVerifier {

    const val ROOM_PREFIX: String = "live://anchor/room/"
    const val BIBLE_PREFIX: String = "live://anchor/bible/"

    private const val TOKEN_RANDOM_BYTES: Int = 16 // 32 hex chars
    private const val SALT_RANDOM_BYTES: Int = 16
    private val HEX_32_REGEX: Regex = Regex("^[0-9a-fA-F]{32}$")

    private val secureRandom = SecureRandom()

    fun prefixFor(kind: AnchorKind): String = when (kind) {
        AnchorKind.ROOM -> ROOM_PREFIX
        AnchorKind.BIBLE_BOOKMARK -> BIBLE_PREFIX
    }

    fun generateToken(kind: AnchorKind, random: SecureRandom = secureRandom): String {
        val bytes = ByteArray(TOKEN_RANDOM_BYTES)
        random.nextBytes(bytes)
        return prefixFor(kind) + bytesToHex(bytes)
    }

    fun parseKind(rawToken: String): AnchorKind? {
        val trimmed = rawToken.trim().lowercase()
        return when {
            trimmed.startsWith(ROOM_PREFIX) -> {
                val secretPart = trimmed.removePrefix(ROOM_PREFIX)
                if (HEX_32_REGEX.matches(secretPart)) AnchorKind.ROOM else null
            }
            trimmed.startsWith(BIBLE_PREFIX) -> {
                val secretPart = trimmed.removePrefix(BIBLE_PREFIX)
                if (HEX_32_REGEX.matches(secretPart)) AnchorKind.BIBLE_BOOKMARK else null
            }
            else -> null
        }
    }

    fun isValidTokenFormat(rawToken: String, expectedKind: AnchorKind? = null): Boolean {
        val parsed = parseKind(rawToken) ?: return false
        return expectedKind == null || parsed == expectedKind
    }

    fun createSaltedHash(
        rawToken: String,
        random: SecureRandom = secureRandom
    ): SaltedTokenHash {
        val salt = ByteArray(SALT_RANDOM_BYTES)
        random.nextBytes(salt)
        val normalizedToken = normalizeToken(rawToken)
        val digest = sha256(salt, normalizedToken)
        return SaltedTokenHash(
            saltHex = bytesToHex(salt),
            hashHex = bytesToHex(digest)
        )
    }

    fun verifyToken(rawToken: String, stored: SaltedTokenHash): Boolean {
        val saltBytes = hexToBytesOrNull(stored.saltHex) ?: return false
        val expectedHashBytes = hexToBytesOrNull(stored.hashHex) ?: return false
        if (saltBytes.isEmpty() || expectedHashBytes.isEmpty()) return false

        val normalizedToken = normalizeToken(rawToken)
        val actualHashBytes = sha256(saltBytes, normalizedToken)
        return MessageDigest.isEqual(expectedHashBytes, actualHashBytes)
    }

    private fun normalizeToken(rawToken: String): String = rawToken.trim().lowercase()

    private fun sha256(salt: ByteArray, normalizedToken: String): ByteArray {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(salt)
        digest.update(normalizedToken.toByteArray(Charsets.UTF_8))
        return digest.digest()
    }

    internal fun bytesToHex(bytes: ByteArray): String {
        val chars = CharArray(bytes.size * 2)
        val hexDigits = "0123456789abcdef"
        for (i in bytes.indices) {
            val v = bytes[i].toInt() and 0xFF
            chars[i * 2] = hexDigits[v ushr 4]
            chars[i * 2 + 1] = hexDigits[v and 0x0F]
        }
        return String(chars)
    }

    internal fun hexToBytesOrNull(hex: String): ByteArray? {
        if (hex.length % 2 != 0) return null
        val out = ByteArray(hex.length / 2)
        for (i in out.indices) {
            val hi = Character.digit(hex[i * 2], 16)
            val lo = Character.digit(hex[i * 2 + 1], 16)
            if (hi == -1 || lo == -1) return null
            out[i] = ((hi shl 4) or lo).toByte()
        }
        return out
    }
}

/**
 * Injectable key-value storage abstraction so JVM tests can swap in an in-memory store
 * without depending on Android Keystore.
 */
interface AnchorKeyValueStorage {
    fun getString(key: String): String?
    fun putString(key: String, value: String)
    fun remove(key: String)
}

class InMemoryAnchorKeyValueStorage : AnchorKeyValueStorage {
    private val map = LinkedHashMap<String, String>()

    @Synchronized
    override fun getString(key: String): String? = map[key]

    @Synchronized
    override fun putString(key: String, value: String) {
        map[key] = value
    }

    @Synchronized
    override fun remove(key: String) {
        map.remove(key)
    }
}

private class SharedPrefsAnchorStorage(
    private val prefs: SharedPreferences
) : AnchorKeyValueStorage {
    override fun getString(key: String): String? = prefs.getString(key, null)

    override fun putString(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
    }

    override fun remove(key: String) {
        prefs.edit().remove(key).apply()
    }
}

/**
 * Android Keystore-backed encrypted store for salted SHA-256 hashes of
 * Room Anchor and Bible Bookmark QR tokens. Plaintext tokens are never persisted.
 */
class AnchorSecretStore(
    private val storage: AnchorKeyValueStorage
) {
    constructor(context: Context) : this(createEncryptedStorageOrFallback(context))

    /**
     * Generates a fresh QR token for [kind], persists only its salted SHA-256 hash,
     * and returns the raw URI once for QR rendering / printing.
     */
    fun provisionAnchor(kind: AnchorKind): String {
        val rawToken = AnchorTokenVerifier.generateToken(kind)
        val saltedHash = AnchorTokenVerifier.createSaltedHash(rawToken)
        saveHash(kind, saltedHash)
        return rawToken
    }

    /**
     * Validates and stores the salted SHA-256 hash of an existing scanned/imported QR token.
     */
    fun registerExistingToken(kind: AnchorKind, rawToken: String): Boolean {
        if (!AnchorTokenVerifier.isValidTokenFormat(rawToken, expectedKind = kind)) {
            return false
        }
        val saltedHash = AnchorTokenVerifier.createSaltedHash(rawToken)
        saveHash(kind, saltedHash)
        return true
    }

    /**
     * Verifies a scanned QR payload against the stored salted hash for [expectedKind].
     */
    fun verifyScannedToken(expectedKind: AnchorKind, scannedPayload: String): Boolean {
        if (!AnchorTokenVerifier.isValidTokenFormat(scannedPayload, expectedKind = expectedKind)) {
            return false
        }
        val stored = loadHash(expectedKind) ?: return false
        return AnchorTokenVerifier.verifyToken(scannedPayload, stored)
    }

    /**
     * Parses the [AnchorKind] from [scannedPayload] and verifies it against the stored hash.
     */
    fun verifyAnyAnchor(scannedPayload: String): AnchorKind? {
        val kind = AnchorTokenVerifier.parseKind(scannedPayload) ?: return null
        return if (verifyScannedToken(kind, scannedPayload)) kind else null
    }

    fun hasAnchorConfigured(kind: AnchorKind): Boolean = loadHash(kind) != null

    fun clearAnchor(kind: AnchorKind) {
        storage.remove(saltKey(kind))
        storage.remove(hashKey(kind))
    }

    private fun saveHash(kind: AnchorKind, hash: SaltedTokenHash) {
        storage.putString(saltKey(kind), hash.saltHex)
        storage.putString(hashKey(kind), hash.hashHex)
    }

    private fun loadHash(kind: AnchorKind): SaltedTokenHash? {
        val salt = storage.getString(saltKey(kind)) ?: return null
        val hash = storage.getString(hashKey(kind)) ?: return null
        return SaltedTokenHash(saltHex = salt, hashHex = hash)
    }

    private fun saltKey(kind: AnchorKind): String = "anchor_${kind.name.lowercase()}_salt"
    private fun hashKey(kind: AnchorKind): String = "anchor_${kind.name.lowercase()}_hash"

    companion object {
        private const val ENCRYPTED_PREFS_NAME = "live_sanctuary_anchor_secrets"
        private const val FALLBACK_PREFS_NAME = "live_sanctuary_anchor_hashes_fallback"

        private fun createEncryptedStorageOrFallback(context: Context): AnchorKeyValueStorage {
            val appContext = context.applicationContext
            val prefs = runCatching {
                val masterKey = MasterKey.Builder(appContext)
                    .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                    .build()
                EncryptedSharedPreferences.create(
                    appContext,
                    ENCRYPTED_PREFS_NAME,
                    masterKey,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
                )
            }.getOrElse {
                // Safe fallback for Robolectric or OEMs with broken Keystore implementations;
                // only salted SHA-256 hashes are ever written.
                appContext.getSharedPreferences(FALLBACK_PREFS_NAME, Context.MODE_PRIVATE)
            }
            return SharedPrefsAnchorStorage(prefs)
        }
    }
}
