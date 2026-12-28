package com.personal.laserplan.geometry

/** Temporal: medición de tiempos; se elimina. */
object Prof {
    val nanos = java.util.concurrent.ConcurrentHashMap<String, LongArray>()
    fun <T> t(name: String, block: () -> T): T {
        val s = System.nanoTime()
        try { return block() } finally {
            val v = nanos.getOrPut(name) { LongArray(2) }
            synchronized(v) { v[0] += System.nanoTime() - s; v[1]++ }
        }
    }
    fun report() = nanos.entries.sortedByDescending { it.value[0] }
        .joinToString(" ") { "${it.key}=${it.value[0] / 1_000_000}ms/${it.value[1]}" }
}
