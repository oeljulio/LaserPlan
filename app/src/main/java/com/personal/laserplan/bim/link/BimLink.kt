package com.personal.laserplan.bim.link

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Estado compartido entre la pantalla y el servicio que atiende a Claude. */
object BimLink {
    /** Quien atiende las consultas; existe mientras la app tiene un proyecto abierto. */
    @Volatile
    var host: BimLinkHost? = null

    /** Si Claude, además de mirar, puede modificar. Apagado hasta que el usuario lo activa. */
    var canModify by mutableStateOf(false)
        private set

    /** Lee la elección guardada. */
    fun load(context: Context) {
        canModify = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean("modify", false)
    }

    /** Activa o quita el permiso de modificar. */
    fun allowModify(context: Context, allowed: Boolean) {
        canModify = allowed
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean("modify", allowed).apply()
    }

    /** Verdadero mientras el servicio está encendido. */
    var active by mutableStateOf(false)

    /** Verdadero mientras el servidor responde. */
    var reached by mutableStateOf(false)

    /** Última situación conocida, para enseñarla al usuario. */
    var status by mutableStateOf("Desconectado.")

    private const val FILE = "claude-link"
    private const val ALIAS = "laserplan-claude-link"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    /** Dirección guardada del buzón; vacía si nunca se conectó. */
    fun server(context: Context): String =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString("server", "").orEmpty()

    /** Clave guardada, descifrada con el almacén de claves de Android; `null` si no hay. */
    fun key(context: Context): String? = runCatching {
        val stored = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString("key", null) ?: return null
        val bytes = Base64.decode(stored, Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secret(), GCMParameterSpec(128, bytes, 0, 12))
        cipher.doFinal(bytes, 12, bytes.size - 12).decodeToString()
    }.getOrNull()

    /** Guarda la dirección y la clave; la clave nunca queda en claro. */
    fun save(context: Context, server: String, key: String) {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secret())
        val bytes = cipher.iv + cipher.doFinal(key.toByteArray())
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putString("server", server)
            .putString("key", Base64.encodeToString(bytes, Base64.NO_WRAP))
            .apply()
    }

    private fun secret(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(ALIAS, null) as SecretKey?)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        )
        return generator.generateKey()
    }
}
