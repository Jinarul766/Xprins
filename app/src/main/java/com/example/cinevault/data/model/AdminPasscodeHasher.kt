package com.example.cinevault.data.model

import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

data class AdminPasscodeHash(
    val saltHex: String,
    val hashHex: String,
    val iterations: Int
)

/**
 * Portable RFC 2898 PBKDF2-HMAC-SHA256 passcode hasher compatible with Android minSdk 24+
 * and local JVM unit tests without hardcoding any credentials.
 */
object AdminPasscodeHasher {
    const val DEFAULT_ITERATIONS = 120_000
    const val MIN_PASSCODE_LENGTH = 6
    const val MAX_PASSCODE_LENGTH = 64
    private const val SALT_BYTES = 16
    private const val KEY_BYTES = 32
    private val HEX_CHARS = "0123456789abcdef".toCharArray()
    private val HEX_REGEX = Regex("^[0-9a-f]+$")

    fun isValidPasscodeFormat(passcode: String): Boolean =
        passcode.isNotBlank() && passcode.length in MIN_PASSCODE_LENGTH..MAX_PASSCODE_LENGTH

    fun isValidStoredSaltHex(saltHex: String): Boolean =
        saltHex.length == SALT_BYTES * 2 && HEX_REGEX.matches(saltHex)

    fun isValidStoredHashHex(hashHex: String): Boolean =
        hashHex.length == KEY_BYTES * 2 && HEX_REGEX.matches(hashHex)

    fun createHash(
        passcode: String,
        iterations: Int = DEFAULT_ITERATIONS,
        random: SecureRandom = SecureRandom()
    ): AdminPasscodeHash {
        require(isValidPasscodeFormat(passcode)) {
            "Passcode must be $MIN_PASSCODE_LENGTH–$MAX_PASSCODE_LENGTH characters."
        }
        val safeIterations = iterations.coerceIn(100_000, 500_000)
        val salt = ByteArray(SALT_BYTES)
        random.nextBytes(salt)
        val derived = pbkdf2HmacSha256(
            password = passcode.toByteArray(StandardCharsets.UTF_8),
            salt = salt,
            iterations = safeIterations
        )
        return AdminPasscodeHash(
            saltHex = bytesToHex(salt),
            hashHex = bytesToHex(derived),
            iterations = safeIterations
        )
    }

    fun verify(passcode: String, stored: AdminPasscodeHash): Boolean {
        if (!isValidPasscodeFormat(passcode)) return false
        if (!isValidStoredSaltHex(stored.saltHex) || !isValidStoredHashHex(stored.hashHex)) return false
        if (stored.iterations !in 100_000..500_000) return false

        val salt = hexToBytes(stored.saltHex)
        val expected = hexToBytes(stored.hashHex)
        val actual = pbkdf2HmacSha256(
            password = passcode.toByteArray(StandardCharsets.UTF_8),
            salt = salt,
            iterations = stored.iterations
        )
        return MessageDigest.isEqual(actual, expected)
    }

    private fun pbkdf2HmacSha256(password: ByteArray, salt: ByteArray, iterations: Int): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(password, "HmacSHA256"))

        val saltPlusBlock = ByteArray(salt.size + 4)
        System.arraycopy(salt, 0, saltPlusBlock, 0, salt.size)
        saltPlusBlock[salt.size] = 0
        saltPlusBlock[salt.size + 1] = 0
        saltPlusBlock[salt.size + 2] = 0
        saltPlusBlock[salt.size + 3] = 1

        var u = mac.doFinal(saltPlusBlock)
        val result = u.copyOf()
        for (i in 2..iterations) {
            u = mac.doFinal(u)
            for (j in result.indices) {
                result[j] = (result[j].toInt() xor u[j].toInt()).toByte()
            }
        }
        return result
    }

    private fun bytesToHex(bytes: ByteArray): String {
        val out = CharArray(bytes.size * 2)
        for (i in bytes.indices) {
            val v = bytes[i].toInt() and 0xFF
            out[i * 2] = HEX_CHARS[v ushr 4]
            out[i * 2 + 1] = HEX_CHARS[v and 0x0F]
        }
        return String(out)
    }

    private fun hexToBytes(hex: String): ByteArray {
        val out = ByteArray(hex.length / 2)
        for (i in out.indices) {
            val hi = Character.digit(hex[i * 2], 16)
            val lo = Character.digit(hex[i * 2 + 1], 16)
            out[i] = ((hi shl 4) or lo).toByte()
        }
        return out
    }
}
