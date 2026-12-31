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
import com.personal.laserplan.geometry.bim.BimPoint3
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
    private val assets = HashMap<String, FilamentAsset>()
    private var pieces = HashMap<String, BimScenePiece>()
    private var origin: BimPoint3? = null
    /** Desplazamiento de las aristas hacia la cámara, para que no peleen con las caras. */
    private var lift = floatArrayOf(0f, 0f, 0f)
    private var shown: Pair<BimScene, Set<String>>? = null
    private var looking: Pair<BimOrbitCamera, BimScene>? = null
    private var aspect = 1.0
    private var pendingFrames = 0
    private var scheduled = false
    private var destroyed = false
    private var drawn: (() -> Unit)? = null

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

    override fun show(scene: BimScene, selected: Set<String>): BimRenderLoad? {
        if (destroyed || shown?.let { it.first === scene && it.second == selected } == true) return null
        val started = System.nanoTime()
        shown = scene to selected
        val next = BimScenePieces.of(scene, selected)
        val at = BimGlb.origin(origin, scene)
        if (at != origin) removeAll()
        origin = at
        val changes = BimScenePieces.changes(pieces, next)
        changes.removed.forEach(::remove)
        if (changes.loaded.isNotEmpty()) {
            val resources = ResourceLoader(engine)
            changes.loaded.forEach { (id, piece) ->
                remove(id)
                val bytes = BimGlb.write(piece, at)
                if (bytes != null) {
                    val buffer = ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder())
                    buffer.put(bytes).flip()
                    loader.createAsset(buffer)?.also {
                        resources.loadResources(it)
                        it.releaseSourceData()
                        world.addEntities(it.entities)
                        liftEdges(it)
                        assets[id] = it
                        pieces[id] = piece
                    }
                }
            }
            resources.destroy()
        }
        requestFrames()
        return BimRenderLoad(changes.loaded.size, next.size, (System.nanoTime() - started) / 1_000_000)
    }

    override fun look(camera: BimOrbitCamera, scene: BimScene) {
        if (destroyed) return
        looking = camera to scene
        apply(camera, scene)
        requestFrames()
    }

    override fun whenDrawn(callback: () -> Unit) {
        if (destroyed) return
        drawn = callback
        requestFrames()
    }

    private fun apply(orbit: BimOrbitCamera, scene: BimScene) {
        val pose = BimGlb.pose(orbit, scene, origin ?: BimGlb.centre(scene))
        val dx = scene.maximum.xMm - scene.minimum.xMm
        val dy = scene.maximum.yMm - scene.minimum.yMm
        val dz = scene.maximum.zMm - scene.minimum.zMm
        val size = sqrt(dx * dx + dy * dy + dz * dz) / 1000.0
        val distance = orbit.distanceMm / 1000.0
        val far = distance * 4.0 + size * 4.0 + pose.back + 10.0 +
            BimGlb.terrainReach(scene, orbit.target)
        if (orbit.parallel) {
            val half = distance * tan(Math.toRadians(orbit.fovDegrees) / 2.0)
            camera.setProjection(Camera.Projection.ORTHO, -half * aspect, half * aspect, -half, half, 0.05, far)
        } else {
            camera.setProjection(
                orbit.fovDegrees, aspect, maxOf(0.05, distance / 500.0), far, Camera.Fov.VERTICAL
            )
        }
        val (ex, ey, ez) = pose.eye
        val (tx, ty, tz) = pose.target
        val (ux, uy, uz) = pose.up
        camera.lookAt(ex, ey, ez, tx, ty, tz, ux, uy, uz)
        val vx = (ex - tx).toDouble()
        val vy = (ey - ty).toDouble()
        val vz = (ez - tz).toDouble()
        val length = sqrt(vx * vx + vy * vy + vz * vz)
        if (length > 0.0) {
            val step = maxOf(0.002, distance * 0.001) / length
            lift = floatArrayOf((vx * step).toFloat(), (vy * step).toFloat(), (vz * step).toFloat())
            assets.values.forEach(::liftEdges)
        }
    }

    private fun liftEdges(asset: com.google.android.filament.gltfio.FilamentAsset) {
        val entity = asset.getFirstEntityByName(BimGlb.EDGES_NODE)
        if (entity == 0) return
        val transforms = engine.transformManager
        val instance = transforms.getInstance(entity)
        if (instance == 0) return
        transforms.setTransform(instance, floatArrayOf(
            1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f, 0f, lift[0], lift[1], lift[2], 1f
        ))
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
            drawn?.let { drawn = null; it() }
        }
        pendingFrames--
        if (pendingFrames > 0) schedule()
    }

    private fun remove(id: String) {
        assets.remove(id)?.let {
            world.removeEntities(it.entities)
            loader.destroyAsset(it)
        }
        pieces.remove(id)
    }

    private fun removeAll() = assets.keys.toList().forEach(::remove)

    override fun destroy() {
        if (destroyed) return
        destroyed = true
        choreographer.removeFrameCallback(frame)
        uiHelper.detach()
        removeAll()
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
