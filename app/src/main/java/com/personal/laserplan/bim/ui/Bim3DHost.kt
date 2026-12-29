package com.personal.laserplan.bim.ui

import android.content.ComponentCallbacks2
import android.content.Context
import android.content.res.Configuration
import android.view.ViewGroup
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.personal.laserplan.bim.render.FilamentSpatialRenderer
import com.personal.laserplan.bim.render.SpatialRenderer
import com.personal.laserplan.geometry.bim.BimScene

/**
 * Conserva el motor 3D y lo que ya tiene cargado mientras dura el editor, para
 * que volver al 3D solo actualice lo que haya cambiado. Si Android pide memoria
 * con el 3D oculto, lo suelta y se vuelve a crear al abrirlo.
 */
internal class Bim3DHost(private val create: () -> SpatialRenderer?) : ComponentCallbacks2 {
    private var renderer: SpatialRenderer? = null
    private var failed = false
    private var visible = 0

    /** Última escena mostrada; se ve mientras se calcula la siguiente. */
    var scene: BimScene? = null

    /** El motor, creado la primera vez que se pide; nulo si el dispositivo no puede. */
    fun renderer(): SpatialRenderer? {
        if (renderer == null && !failed) {
            renderer = create()
            failed = renderer == null
        }
        return renderer
    }

    fun shown() { visible++ }

    fun hidden() { visible-- }

    /** La superficie del motor, libre para colocarla en otra vista. */
    fun detached(surface: View): View = surface.also { (it.parent as? ViewGroup)?.removeView(it) }

    fun release() {
        renderer?.destroy()
        renderer = null
        scene = null
    }

    override fun onTrimMemory(level: Int) {
        if (visible <= 0 && level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) release()
    }

    @Deprecated("Exigido por ComponentCallbacks")
    override fun onLowMemory() {
        if (visible <= 0) release()
    }

    override fun onConfigurationChanged(newConfig: Configuration) = Unit
}

/** Motor 3D de la pantalla: se libera al salir del editor o al cambiar de [project]. */
@Composable
internal fun rememberBim3DHost(project: Any = Unit): Bim3DHost {
    val context: Context = LocalContext.current
    val host = remember(context, project) {
        Bim3DHost { runCatching<SpatialRenderer> { FilamentSpatialRenderer(context) }.getOrNull() }
    }
    DisposableEffect(host) {
        context.registerComponentCallbacks(host)
        onDispose {
            context.unregisterComponentCallbacks(host)
            host.release()
        }
    }
    return host
}
