package com.nazzemli.app.sync
// منسوخ من نسخة الحاسوب (sync-spec/kotlin). أي تغيير بالبروتوكول لازم يصير بالطرفين.


import java.io.DataInputStream
import java.io.DataOutputStream
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** AES-256-GCM with a key derived from the secret in the QR code. Plain JVM, so the phone can use the same file. */
class Crypto(secret: ByteArray, label: String = "nazzemli-sync-v1") {
    private val key = SecretKeySpec(hkdf(secret, label.toByteArray(), 32), "AES")
    private val rnd = SecureRandom()

    fun seal(plain: ByteArray, aad: ByteArray? = null): ByteArray {
        val nonce = ByteArray(12).also(rnd::nextBytes)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, nonce))
        aad?.let(c::updateAAD)
        return nonce + c.doFinal(plain)
    }

    fun open(sealed: ByteArray, aad: ByteArray? = null): ByteArray {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, sealed, 0, 12))
        aad?.let(c::updateAAD)
        return c.doFinal(sealed, 12, sealed.size - 12)
    }

    /** Length-prefixed encrypted frames on a socket stream. */
    fun write(out: DataOutputStream, plain: ByteArray) {
        val s = seal(plain)
        out.writeInt(s.size); out.write(s); out.flush()
    }

    fun read(ins: DataInputStream, maxBytes: Int = 64 * 1024 * 1024): ByteArray {
        val n = ins.readInt()
        require(n in 29..maxBytes) { "bad frame size $n" }
        val buf = ByteArray(n); ins.readFully(buf)
        return open(buf)
    }

    companion object {
        fun randomSecret(bytes: Int = 32) = ByteArray(bytes).also { SecureRandom().nextBytes(it) }
        fun b64(b: ByteArray): String = Base64.getUrlEncoder().withoutPadding().encodeToString(b)
        fun unb64(s: String): ByteArray = Base64.getUrlDecoder().decode(s)

        private fun hmac(key: ByteArray, data: ByteArray): ByteArray =
            Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(key, "HmacSHA256")) }.doFinal(data)

        fun hkdf(ikm: ByteArray, info: ByteArray, len: Int): ByteArray {
            val prk = hmac(ByteArray(32), ikm)
            var t = ByteArray(0); val out = java.io.ByteArrayOutputStream(); var i = 1
            while (out.size() < len) { t = hmac(prk, t + info + byteArrayOf(i.toByte())); out.write(t); i++ }
            return out.toByteArray().copyOf(len)
        }
    }
}
