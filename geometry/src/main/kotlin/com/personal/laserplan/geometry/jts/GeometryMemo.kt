package com.personal.laserplan.geometry.jts

/**
 * Últimos resultados de un cálculo geométrico. Solo vale para funciones que
 * dependen únicamente de [K]: al cambiar el modelo se calcula lo que ha cambiado.
 */
internal class GeometryMemo<K : Any, V : Any>(private val capacity: Int) {
    private val values = object : LinkedHashMap<K, V>(256, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, V>?) = size > capacity
    }

    /** Valor de [key]; si no está, lo calcula fuera del candado y lo guarda. */
    fun get(key: K, compute: () -> V): V {
        synchronized(values) { values[key] }?.let { return it }
        return compute().also { synchronized(values) { values[key] = it } }
    }

    fun clear() = synchronized(values) { values.clear() }
}
