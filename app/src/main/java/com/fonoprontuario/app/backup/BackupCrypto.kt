package com.fonoprontuario.app.backup

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

class WrongPasswordException : IOException("Wrong password or corrupted backup")

/**
 * Password-based authenticated encryption for backup files.
 *
 * Layout: magic, PBKDF2 iterations, salt, then chunks of (last-chunk flag, length, ciphertext).
 * Data is split into chunks because Android buffers a whole AES-GCM message in memory before
 * releasing it, which would exhaust the heap on backups with audio. Each nonce holds the chunk
 * index and the last-chunk flag, so reordered, removed or truncated chunks fail authentication.
 * Nonces can start at zero because the random salt gives every file its own key.
 */
object BackupCrypto {
    val MAGIC: ByteArray = "FONOENC1".toByteArray(Charsets.US_ASCII)

    private const val ITERATIONS = 310_000
    private const val MAX_ITERATIONS = 5_000_000
    private const val SALT_BYTES = 16
    private const val KEY_BITS = 256
    private const val TAG_BITS = 128
    private const val NONCE_BYTES = 12
    private const val CHUNK_BYTES = 256 * 1024

    fun encrypt(target: OutputStream, password: CharArray): OutputStream {
        val salt = ByteArray(SALT_BYTES).also(SecureRandom()::nextBytes)
        val output = DataOutputStream(target)
        output.write(MAGIC)
        output.writeInt(ITERATIONS)
        output.write(salt)
        return EncryptingStream(output, deriveKey(password, salt, ITERATIONS))
    }

    /** Expects [source] to be positioned at the start of the file, on [MAGIC]. */
    fun decrypt(source: InputStream, password: CharArray): InputStream {
        val input = DataInputStream(source)
        val magic = ByteArray(MAGIC.size).also(input::readFully)
        if (!magic.contentEquals(MAGIC)) throw IOException("Not an encrypted backup")
        val iterations = input.readInt()
        if (iterations !in 1..MAX_ITERATIONS) throw IOException("Invalid backup header")
        val salt = ByteArray(SALT_BYTES).also(input::readFully)
        return DecryptingStream(input, deriveKey(password, salt, iterations))
    }

    private fun deriveKey(password: CharArray, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(password, salt, iterations, KEY_BITS)
        try {
            val key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec)
            return SecretKeySpec(key.encoded, "AES")
        } finally {
            spec.clearPassword()
        }
    }

    private fun cipher(mode: Int, key: SecretKeySpec, chunkIndex: Long, last: Boolean): Cipher {
        val nonce = ByteBuffer.allocate(NONCE_BYTES).putLong(chunkIndex).putInt(if (last) 1 else 0).array()
        return Cipher.getInstance("AES/GCM/NoPadding").apply { init(mode, key, GCMParameterSpec(TAG_BITS, nonce)) }
    }

    private class EncryptingStream(
        private val output: DataOutputStream,
        private val key: SecretKeySpec,
    ) : OutputStream() {
        private val buffer = ByteArray(CHUNK_BYTES)
        private var size = 0
        private var chunkIndex = 0L
        private var closed = false

        override fun write(value: Int) = write(byteArrayOf(value.toByte()), 0, 1)

        override fun write(source: ByteArray, offset: Int, length: Int) {
            var position = offset
            val end = offset + length
            while (position < end) {
                if (size == buffer.size) writeChunk(last = false)
                val count = minOf(buffer.size - size, end - position)
                source.copyInto(buffer, size, position, position + count)
                size += count
                position += count
            }
        }

        override fun flush() = output.flush()

        override fun close() {
            if (closed) return
            closed = true
            output.use { writeChunk(last = true) }
        }

        private fun writeChunk(last: Boolean) {
            val encrypted = cipher(Cipher.ENCRYPT_MODE, key, chunkIndex++, last).doFinal(buffer, 0, size)
            output.writeBoolean(last)
            output.writeInt(encrypted.size)
            output.write(encrypted)
            size = 0
        }
    }

    private class DecryptingStream(
        private val input: DataInputStream,
        private val key: SecretKeySpec,
    ) : InputStream() {
        private var chunk = ByteArray(0)
        private var position = 0
        private var chunkIndex = 0L
        private var finished = false

        override fun read(): Int {
            val single = ByteArray(1)
            return if (read(single, 0, 1) == -1) -1 else single[0].toInt() and 0xFF
        }

        override fun read(target: ByteArray, offset: Int, length: Int): Int {
            if (length == 0) return 0
            while (position == chunk.size) {
                if (finished) return -1
                readChunk()
            }
            val count = minOf(length, chunk.size - position)
            chunk.copyInto(target, offset, position, position + count)
            position += count
            return count
        }

        override fun close() = input.close()

        private fun readChunk() {
            try {
                val last = input.readBoolean()
                val length = input.readInt()
                if (length !in TAG_BITS / 8..CHUNK_BYTES + TAG_BITS / 8) throw WrongPasswordException()
                val encrypted = ByteArray(length).also(input::readFully)
                chunk = cipher(Cipher.DECRYPT_MODE, key, chunkIndex++, last).doFinal(encrypted)
                position = 0
                finished = last
            } catch (_: GeneralSecurityException) {
                throw WrongPasswordException()
            } catch (_: EOFException) {
                throw IOException("Truncated backup")
            }
        }
    }
}
