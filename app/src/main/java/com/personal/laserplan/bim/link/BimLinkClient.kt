package com.personal.laserplan.bim.link

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject

/** El servidor rechazó la clave: reintentar solo bloquearía el acceso. */
class BimLinkRejected(message: String) : IOException(message)

/** Habla con el buzón: pide una consulta y entrega su respuesta. */
class BimLinkClient(private val server: String, private val key: String) {
    /** Comprueba dirección y clave. */
    fun ping() {
        request("GET", "/app/ping", null)
    }

    /** Espera una consulta hasta unos 25 s; `null` si no llegó ninguna. */
    fun next(): JSONObject? = request("GET", "/app/wait", null)?.let(::JSONObject)

    /** Devuelve a Claude la respuesta de la consulta [id]. */
    fun reply(id: String, result: JSONObject) {
        request("POST", "/app/result", JSONObject(result.toString()).put("id", id).toString())
    }

    private fun request(method: String, path: String, body: String?): String? {
        val connection = URL(server + path).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.connectTimeout = 15_000
            connection.readTimeout = 40_000
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("Authorization", "Bearer $key")
            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.outputStream.use { it.write(body.toByteArray()) }
            }
            return when (val code = connection.responseCode) {
                200 -> connection.inputStream.use { it.readBytes().decodeToString() }
                204 -> null
                401 -> throw BimLinkRejected("La clave no es correcta.")
                429 -> throw BimLinkRejected("Demasiados intentos. Espera 15 minutos.")
                // La consulta caducó mientras se preparaba la respuesta.
                404 -> if (path == "/app/result") null else throw IOException("La dirección no es la del buzón.")
                else -> throw IOException("El servidor respondió $code.")
            }
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        /** Dirección escrita por el usuario, sin la ruta de Claude; solo `https`. */
        fun normalize(address: String): String? {
            val clean = address.trim().trimEnd('/').removeSuffix("/mcp").trimEnd('/')
            val url = clean.takeIf { it.startsWith("https://", ignoreCase = true) }
                ?.let { runCatching { URL(it) }.getOrNull() } ?: return null
            return clean.takeIf { url.host.isNotEmpty() }
        }
    }
}
