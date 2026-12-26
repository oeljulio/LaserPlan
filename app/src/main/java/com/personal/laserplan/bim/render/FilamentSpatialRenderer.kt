package com.personal.laserplan.bim.render

import android.content.Context
import android.view.Choreographer
import android.view.Surface
import android.view.TextureView
import android.view.View
import com.google.android.filament.Camera
import com.google.android.filament.ColorGrading
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.Filament
import com.google.android.filament.Skybox
import com.google.android.filament.SwapChain
import com.google.android.filament.ToneMapper
import com.google.android.filament.Viewport
import com.google.android.filament.android.UiHelper
import com.google.android.filament.gltfio.AssetLoader
import com.google.android.filament.gltfio.FilamentAsset
import com.google.android.filament.gltfio.Gltfio
import com.google.android.filament.gltfio.ResourceLoader
import com.google.android.filament.gltfio.UbershaderProvider
import com.personal.laserplan.geometry.bim.BimOrbitCamera
import com.personal.laserplan.geometry.bim.BimScene
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * [SpatialRenderer] con Filament. Dibuja solo cuando algo cambia. El constructor
 * falla si el dispositivo no puede cargar el motor.
 */
class FilamentSpatialRenderer(context: Context) : SpatialRenderer {
    private val engine: Engine
    private val textureView = TextureView(context)
    private val uiHelper = UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK)

    init {
        Filament.init()
        Gltfio.init()
        engine = Engine.create()
    }

    private val renderer = engine.createRenderer()
    private val world = engine.createScene()
    private val view = engine.createView()
    private val cameraEntity = EntityManager.get().create()
    private val camera = engine.createCamera(cameraEntity)
    private val sky = Skybox.Builder()
        .color(BimGlb.linear(0.95f), BimGlb.linear(0.96f), BimGlb.linear(0.97f), 1f).build(engine)
    // Sin curva de tono: los colores salen como se definen.
    private val grading = ColorGrading.Builder().toneMapper(ToneMapper.Linear()).build(engine)
    private val materials = UbershaderProvider(engine)
    private val loader = AssetLoader(engine, materials, EntityManager.get())
    private val choreographer = Choreographer.getInstance()
    private var swapChain: SwapChain? = null
    private var asset: FilamentAsset? = null
    private var shown: Pair<BimScene, Set<String>>? = null
    private var looking: Pair<BimOrbitCamera, BimScene>? = null
    private var aspect = 1.0
    private var pendingFrames = 0
    private var scheduled = false
    private var destroyed = false

    private val frame = Choreographer.FrameCallback { time -> draw(time) }

    override val surface: View get() = textureView

    init {
        world.skybox = sky
        view.scene = world
        view.camera = camera
        // Con posprocesado el motor usa su propio búfer de profundidad, así lo
        // cercano tapa siempre a lo lejano y coincide con lo que se puede tocar.
        view.colorGrading = grading
        uiHelper.renderCallback = object : UiHelper.RendererCallback {
            override fun onNativeWindowChanged(surface: Surface) {
                swapChain?.let { engine.destroySwapChain(it) }
                swapChain = engine.createSwapChain(surface, uiHelper.swapChainFlags)
                requestFrames()
            }

            override fun onDetachedFromSurface() {
                swapChain?.let {
                    engine.destroySwapChain(it)
                    engine.flushAndWait()
                    swapChain = null
                }
            }

            override fun onResized(width: Int, height: Int) {
                if (width <= 0 || height <= 0) return
                view.viewport = Viewport(0, 0, width, height)
                aspect = width.toDouble() / height
                looking?.let { apply(it.first, it.second) }
                requestFrames()
            }
        }
        uiHelper.attachTo(textureView)
    }

    override fun show(scene: BimScene, selected: Set<String>) {
        if (destroyed || shown?.let { it.first === scene && it.second == selected } == true) return
        shown = scene to selected
        removeAsset()
        val bytes = BimGlb.write(scene, selected) ?: return requestFrames()
        val buffer = ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder())
        buffer.put(bytes).flip()
        asset = loader.createAsset(buffer)?.also {
            val resources = ResourceLoader(engine)
            resources.loadResources(it)
            resources.destroy()
            it.releaseSourceData()
            world.addEntities(it.entities)
        }
        requestFrames()
    }

    override fun look(camera: BimOrbitCamera, scene: BimScene) {
        if (destroyed) return
        looking = camera to scene
        apply(camera, scene)
        requestFrames()
    }

    private fun apply(orbit: BimOrbitCamera, scene: BimScene) {
        val centre = BimGlb.centre(scene)
        // Mismo cambio de ejes y de origen que la geometría.
        fun x(mm: Double) = (mm - centre.xMm) / 1000.0
        fun y(mm: Double) = (mm - centre.zMm) / 1000.0
        fun z(mm: Double) = -(mm - centre.yMm) / 1000.0
        val eye = orbit.eye()
        val target = orbit.target
        val up = orbit.upDirection()
        val dx = scene.maximum.xMm - scene.minimum.xMm
        val dy = scene.maximum.yMm - scene.minimum.yMm
        val dz = scene.maximum.zMm - scene.minimum.zMm
        val size = sqrt(dx * dx + dy * dy + dz * dz) / 1000.0
        val distance = orbit.distanceMm / 1000.0
        // En paralela el ojo se aleja para que nada quede detrás de la cámara.
        val back = if (orbit.parallel) size + 10.0 else 0.0
        val towards = orbit.basis().third
        val far = distance * 4.0 + size * 4.0 + back + 10.0
        if (orbit.parallel) {
            val half = distance * tan(Math.toRadians(orbit.fovDegrees) / 2.0)
            camera.setProjection(Camera.Projection.ORTHO, -half * aspect, half * aspect, -half, half, 0.05, far)
        } else {
            camera.setProjection(
                orbit.fovDegrees, aspect, maxOf(0.05, distance / 500.0), far, Camera.Fov.VERTICAL
            )
        }
        camera.lookAt(
            x(eye.xMm) + towards.xMm * back, y(eye.yMm) + towards.zMm * back, z(eye.zMm) - towards.yMm * back,
            x(target.xMm), y(target.yMm), z(target.zMm),
            up.xMm, up.zMm, -up.yMm
        )
    }

    /** Varios fotogramas: el primero puede saltarse mientras el motor se prepara. */
    private fun requestFrames() {
        pendingFrames = 20
        schedule()
    }

    private fun schedule() {
        if (scheduled || destroyed) return
        scheduled = true
        choreographer.postFrameCallback(frame)
    }

    private fun draw(timeNanos: Long) {
        scheduled = false
        val chain = swapChain ?: return
        if (destroyed) return
        if (uiHelper.isReadyToRender && renderer.beginFrame(chain, timeNanos)) {
            renderer.render(view)
            renderer.endFrame()
        }
        pendingFrames--
        if (pendingFrames > 0) schedule()
    }

    private fun removeAsset() {
        asset?.let {
            world.removeEntities(it.entities)
            loader.destroyAsset(it)
        }
        asset = null
    }

    override fun destroy() {
        if (destroyed) return
        destroyed = true
        choreographer.removeFrameCallback(frame)
        uiHelper.detach()
        removeAsset()
        loader.destroy()
        materials.destroyMaterials()
        materials.destroy()
        engine.destroyRenderer(renderer)
        engine.destroyView(view)
        engine.destroyScene(world)
        engine.destroySkybox(sky)
        engine.destroyColorGrading(grading)
        engine.destroyCameraComponent(cameraEntity)
        EntityManager.get().destroy(cameraEntity)
        engine.destroy()
    }
}
