package com.personal.laserplan.bim.render

import android.view.View
import com.personal.laserplan.geometry.bim.BimOrbitCamera
import com.personal.laserplan.geometry.bim.BimScene

/** Trabajo hecho al mostrar una escena: piezas cargadas, total y tiempo. */
data class BimRenderLoad(val loaded: Int, val total: Int, val millis: Long)

/**
 * Motor de dibujo 3D (decisión D8). Solo pinta la escena derivada del modelo:
 * no guarda ni cambia geometría.
 */
interface SpatialRenderer {
    /** Superficie donde se dibuja. */
    val surface: View

    /**
     * Actualiza lo dibujado rehaciendo solo lo que cambia; [selected] son los
     * elementos resaltados. Nulo si no había nada nuevo.
     */
    fun show(scene: BimScene, selected: Set<String>): BimRenderLoad?

    fun look(camera: BimOrbitCamera, scene: BimScene)

    /** Llama a [callback] una vez, al dibujar el próximo fotograma. */
    fun whenDrawn(callback: () -> Unit)

    /** Libera los recursos del motor; después no se puede usar. */
    fun destroy()
}
