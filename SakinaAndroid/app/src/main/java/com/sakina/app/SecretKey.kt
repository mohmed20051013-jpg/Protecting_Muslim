package com.sakina.app

import android.content.Context
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * The exit key is stored as a salted PBKDF2 hash, never as plain text.
 * A plain "exit_pin" left by an older version is migrated the first time it is used.
 */
object SecretKey {
    private const val PREFS = "sakina"
    private const val KEY_HASH = "exit_key_hash"
    private const val KEY_SALT = "exit_key_salt"
    private const val LEGACY_PIN = "exit_pin"
    private const val KEY_ALGO = "exit_key_algo"
    private const val SHA256 = "PBKDF2WithHmacSHA256"
    private const val SHA1 = "PBKDF2WithHmacSHA1"
    const val INITIAL_KEY = "2580"
    private const val ITERATIONS = 120_000
    private const val LENGTH_BITS = 256

    /** False while the device still uses the documented first-run key. */
    fun isCustomised(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.contains(KEY_HASH)) return true
        return prefs.getString(LEGACY_PIN, INITIAL_KEY) != INITIAL_KEY
    }

    fun save(context: Context, key: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_SALT, salt.toHex())
            .putString(KEY_ALGO, pickAlgo())
            .putString(KEY_HASH, derive(key, salt, pickAlgo()).toHex())
            .remove(LEGACY_PIN)
            .apply()
    }

    fun matches(context: Context, key: String): Boolean {
        if (key.isBlank()) return false
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val hash = prefs.getString(KEY_HASH, null)
        val salt = prefs.getString(KEY_SALT, null)
        if (hash == null || salt == null) {
            val legacy = prefs.getString(LEGACY_PIN, INITIAL_KEY) ?: INITIAL_KEY
            if (key != legacy) return false
            save(context, key)
            return true
        }
        val expected = hash.toByteArray(Charsets.UTF_8)
        val algo = prefs.getString(KEY_ALGO, SHA256) ?: SHA256
        val actual = derive(key, salt.fromHex(), algo).toHex().toByteArray(Charsets.UTF_8)
        return MessageDigest.isEqual(expected, actual)
    }

    /** Android 5 and 6 have no PBKDF2WithHmacSHA256, so they use the SHA-1 variant. */
    private fun pickAlgo(): String = try {
        SecretKeyFactory.getInstance(SHA256)
        SHA256
    } catch (_: Exception) {
        SHA1
    }

    private fun derive(key: String, salt: ByteArray, algo: String): ByteArray {
        val spec = PBEKeySpec(key.toCharArray(), salt, ITERATIONS, LENGTH_BITS)
        return SecretKeyFactory.getInstance(algo).generateSecret(spec).encoded
    }

    private fun ByteArray.toHex(): String = buildString(size * 2) {
        for (b in this@toHex) {
            val v = b.toInt() and 0xFF
            append(HEX[v ushr 4]); append(HEX[v and 0x0F])
        }
    }

    private fun String.fromHex(): ByteArray = ByteArray(length / 2) { i ->
        val high = HEX.indexOf(this[2 * i])
        val low = HEX.indexOf(this[2 * i + 1])
        (((high shl 4) or low).toByte())
    }

    private const val HEX = "0123456789abcdef"
}
