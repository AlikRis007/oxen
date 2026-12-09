package com.nexo.app

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec

/** Шифрование паролей: AES-256-GCM, ключ хранится в Android Keystore и не покидает его. */
object Crypto {
    private const val ALIAS = "nexo_vault_key"

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(
                ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }

    fun encrypt(plain: String): String {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, key())
        val ct = c.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(c.iv + ct, Base64.NO_WRAP)
    }

    fun decrypt(data: String): String {
        val all = Base64.decode(data, Base64.NO_WRAP)
        val iv = all.copyOfRange(0, 12)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
        return String(c.doFinal(all, 12, all.size - 12), Charsets.UTF_8)
    }
}

/** Мастер-пароль: хранится только соль и PBKDF2-хэш (не сам пароль), и не в базе данных. */
class VaultAuth(ctx: Context) {
    private val sp = ctx.getSharedPreferences("vault", Context.MODE_PRIVATE)

    fun isSet(): Boolean = sp.contains("hash")

    private fun hash(pw: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pw, salt, 120_000, 256)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    }

    fun set(pw: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val h = hash(pw.toCharArray(), salt)
        sp.edit()
            .putString("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString("hash", Base64.encodeToString(h, Base64.NO_WRAP))
            .commit()
    }

    fun verify(pw: String): Boolean {
        val salt = sp.getString("salt", null) ?: return false
        val expected = sp.getString("hash", null) ?: return false
        val actual = Base64.encodeToString(
            hash(pw.toCharArray(), Base64.decode(salt, Base64.NO_WRAP)), Base64.NO_WRAP
        )
        return MessageDigest.isEqual(actual.toByteArray(), expected.toByteArray())
    }
}

fun biometricAvailable(ctx: Context): Boolean =
    BiometricManager.from(ctx).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) ==
        BiometricManager.BIOMETRIC_SUCCESS

fun showBiometric(act: FragmentActivity, onOk: () -> Unit) {
    val prompt = BiometricPrompt(
        act, ContextCompat.getMainExecutor(act),
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                onOk()
            }
        }
    )
    val info = BiometricPrompt.PromptInfo.Builder()
        .setTitle("Разблокировка NEXO")
        .setNegativeButtonText("Отмена")
        .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
        .build()
    prompt.authenticate(info)
}

fun generatePassword(len: Int, symbols: Boolean): String {
    val lower = "abcdefghijkmnopqrstuvwxyz"
    val upper = "ABCDEFGHJKLMNPQRSTUVWXYZ"
    val digits = "23456789"
    val sym = "!@#$%^&*-_=+?"
    val pools = mutableListOf(lower, upper, digits)
    if (symbols) pools.add(sym)
    val r = SecureRandom()
    val chars = mutableListOf<Char>()
    pools.forEach { chars.add(it[r.nextInt(it.length)]) }
    val all = pools.joinToString("")
    while (chars.size < len) chars.add(all[r.nextInt(all.length)])
    chars.shuffle(r)
    return chars.joinToString("")
}
