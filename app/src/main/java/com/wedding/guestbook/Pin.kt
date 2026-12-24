package com.wedding.guestbook

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** PIN lokal, disimpan sebagai "salt:hash" PBKDF2. Null = masih PIN awal. */
object Pin {
    const val DEFAULT = "1234"

    fun isValidFormat(pin: String) = pin.length in 4..8 && pin.all { it in '0'..'9' }

    fun hash(pin: String, salt: ByteArray = ByteArray(16).also { SecureRandom().nextBytes(it) }): String {
        val spec = PBEKeySpec(pin.toCharArray(), salt, 120_000, 256)
        val key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return "${salt.hex()}:${key.hex()}"
    }

    fun matches(pin: String, stored: String?): Boolean {
        if (stored == null) return pin == DEFAULT
        val salt = stored.substringBefore(':').chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        return MessageDigest.isEqual(hash(pin, salt).toByteArray(), stored.toByteArray())
    }

    private fun ByteArray.hex() = joinToString("") { "%02x".format(it) }
}
