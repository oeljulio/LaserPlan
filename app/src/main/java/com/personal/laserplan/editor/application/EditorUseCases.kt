package com.personal.laserplan.editor.application

import com.personal.laserplan.R
import com.personal.laserplan.editor.EditorMessage
import com.personal.laserplan.geometry.CadModifyPlan
import com.personal.laserplan.geometry.CadTransformPlan
import com.personal.laserplan.geometry.CircleElement
import com.personal.laserplan.geometry.DimensionElement
import com.personal.laserplan.geometry.DimensionPlan
import com.personal.laserplan.geometry.DoorHinge
import com.personal.laserplan.geometry.DoorSwing
import com.personal.laserplan.geometry.ElementNotFoundException
import com.personal.laserplan.geometry.ElementStylePlan
import com.personal.laserplan.geometry.FillStyle
import com.personal.laserplan.geometry.FloorPlan
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.GeometryTolerances
import com.personal.laserplan.geometry.InvalidGeometryException
import com.personal.laserplan.geometry.LayerElement
import com.personal.laserplan.geometry.LayerId
import com.personal.laserplan.geometry.LayerPlan
import com.personal.laserplan.geometry.LevelElement
import com.personal.laserplan.geometry.LevelId
import com.personal.laserplan.geometry.LevelPlan
import com.personal.laserplan.geometry.LinearEndpoint
import com.personal.laserplan.geometry.MaterialElement
import com.personal.laserplan.geometry.MaterialId
import com.personal.laserplan.geometry.MaterialPattern
import com.personal.laserplan.geometry.MaterialPlan
import com.personal.laserplan.geometry.OpeningType
import com.personal.laserplan.geometry.PlanGeometry
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.RectangleElement
import com.personal.laserplan.geometry.RectangleResult
import com.personal.laserplan.geometry.RoomElement
import com.personal.laserplan.geometry.SegmentElement
import com.personal.laserplan.geometry.SplitResult
import com.personal.laserplan.geometry.VertexElement
import com.personal.laserplan.geometry.WallElement
import com.personal.laserplan.geometry.WallAnchor
import com.personal.laserplan.geometry.WallCreationResult
import com.personal.laserplan.geometry.WallFace
import com.personal.laserplan.geometry.WallOpeningElement
import com.personal.laserplan.geometry.edit.LoopFinder

/**
 * Ejecuta una operación de edición y registra su delta en el historial.
 *
 * Captura el snapshot antes y después de la operación, de modo que funciona
 * tanto con operaciones de [FloorPlan] que abren su propia transacción como
 * con transacciones manuales de los casos de uso.
 */
class EditRecorder(
    private val model: GeometryModel,
    private val history: EditHistory
) {
    fun <T> execute(label: EditorMessage, block: () -> T): T {
        val beforeElements = model.snapshot()
        val beforeLevels = model.snapshotLevels()
        val beforeLayers = model.snapshotLayers()
        val beforeMaterials = model.snapshotMaterials()
        val result = block()
        val afterElements = model.snapshot()
        val afterLevels = model.snapshotLevels()
        val afterLayers = model.snapshotLayers()
        val afterMaterials = model.snapshotMaterials()
        val elementDelta = ElementDelta.between(beforeElements, afterElements)
        val levelDelta = LevelDelta.between(beforeLevels, afterLevels)
        val layerDelta = LayerDelta.between(beforeLayers, afterLayers)
        val materialDelta = MaterialDelta.between(beforeMaterials, afterMaterials)
        if (!elementDelta.isEmpty || !levelDelta.isEmpty ||
            !layerDelta.isEmpty || !materialDelta.isEmpty
        ) {
            history.record(
                label = label,
                delta = elementDelta,
                levelDelta = levelDelta,
                layerDelta = layerDelta,
                materialDelta = materialDelta,
                revisionAfter = model.currentRevision()
            )
        } else {
            history.syncRevision(model.currentRevision())
        }
        return result
    }
}

class CreateWallUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(
        start: Point2D,
        end: Point2D,
        thicknessMm: Double,
        snapToleranceMm: Double,
        levelId: LevelId = LevelId.DEFAULT
    ): GeometryId = recorder.execute(EditorMessage(R.string.undo_create_wall)) {
        FloorPlan.createWallAt(
            model = model,
            start = start,
            end = end,
            thicknessMm = thicknessMm,
            snapToleranceMm = snapToleranceMm,
            levelId = levelId
        )
    }
}

class CreateWallBetweenUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(
        start: WallAnchor,
        end: WallAnchor,
        thicknessMm: Double,
        levelId: LevelId = LevelId.DEFAULT
    ): WallCreationResult = recorder.execute(EditorMessage(R.string.undo_create_wall)) {
        FloorPlan.createWallBetweenDetailed(
            model = model,
            start = start,
            end = end,
            thicknessMm = thicknessMm,
            levelId = levelId
        )
    }
}

class CreateRectangleUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(
        cornerA: Point2D,
        cornerB: Point2D,
        thicknessMm: Double,
        createRoom: Boolean = false,
        roomName: String = "Habitación",
        levelId: LevelId = LevelId.DEFAULT
    ): RectangleResult = recorder.execute(EditorMessage(R.string.undo_create_rectangle)) {
        FloorPlan.createRectangle(
            model = model,
            cornerA = cornerA,
            cornerB = cornerB,
            thicknessMm = thicknessMm,
            createRoom = createRoom,
            roomName = roomName,
            levelId = levelId
        )
    }
}

class CreateCircleUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(
        center: Point2D,
        radiusMm: Double,
        fill: FillStyle? = null,
        levelId: LevelId = LevelId.DEFAULT
    ): GeometryId =
        recorder.execute(EditorMessage(R.string.undo_create_circle)) {
            FloorPlan.createCircle(model, center, radiusMm, fill = fill, levelId = levelId)
        }
}

class CreateSegmentUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(
        start: Point2D,
        end: Point2D,
        levelId: LevelId = LevelId.DEFAULT
    ): GeometryId =
        recorder.execute(EditorMessage(R.string.undo_create_line)) {
            FloorPlan.createSegment(model, start, end, levelId = levelId)
        }
}

class CreateGeometricRectangleUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(
        cornerA: Point2D,
        cornerB: Point2D,
        fill: FillStyle? = null,
        levelId: LevelId = LevelId.DEFAULT
    ): GeometryId =
        recorder.execute(EditorMessage(R.string.undo_create_geom_rectangle)) {
            FloorPlan.createGeometricRectangle(model, cornerA, cornerB, fill = fill, levelId = levelId)
        }
}

class CreateRoomFromWallUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(wallId: GeometryId, name: String): GeometryId {
        val loop = LoopFinder.findLoop(model, wallId)
        if (loop == null || loop.size < 3) {
            throw InvalidGeometryException("No se pudo cerrar la habitación")
        }
        return recorder.execute(EditorMessage(R.string.undo_create_room)) {
            FloorPlan.createRoom(model, loop, name)
        }
    }
}

class PreviewRoomAtUseCase(
    private val model: GeometryModel
) {
    operator fun invoke(point: Point2D, levelId: LevelId = LevelId.DEFAULT) =
        FloorPlan.previewRoomAt(model, point, levelId)
}

class CreateRoomFromPointUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(
        point: Point2D,
        number: String = "",
        name: String = "",
        levelId: LevelId = LevelId.DEFAULT
    ): GeometryId = recorder.execute(EditorMessage(R.string.undo_create_room)) {
        FloorPlan.createRoomFromPoint(
            model = model,
            point = point,
            number = number,
            name = name,
            levelId = levelId
        )
    }
}

class UpdateRoomUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(roomId: GeometryId, number: String, name: String) {
        recorder.execute(EditorMessage(R.string.undo_edit_room)) {
            FloorPlan.updateRoom(model, roomId, number, name)
        }
    }
}

class AddOpeningUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(
        wallId: GeometryId,
        type: OpeningType,
        offsetMm: Double,
        widthMm: Double,
        heightMm: Double,
        referenceFace: WallFace,
        frameDepthMm: Double? = null
    ): GeometryId = recorder.execute(EditorMessage(R.string.undo_add_opening)) {
        FloorPlan.addOpening(
            model,
            wallId,
            type,
            offsetMm,
            widthMm,
            heightMm,
            referenceFace,
            frameDepthMm = frameDepthMm
        )
    }
}

class MoveVertexUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(vertexId: GeometryId, newPosition: Point2D) {
        recorder.execute(EditorMessage(R.string.undo_move_vertex)) {
            FloorPlan.moveVertex(model, vertexId, newPosition)
        }
    }
}

class SplitWallUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(wallId: GeometryId, point: Point2D): SplitResult =
        recorder.execute(EditorMessage(R.string.undo_split_wall)) {
            FloorPlan.splitWall(model, wallId, point)
        }
}

class ReverseWallUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(wallId: GeometryId): WallElement =
        recorder.execute(EditorMessage(R.string.undo_reverse_wall)) {
            FloorPlan.reverseWall(model, wallId)
        }
}

class SetWallThicknessUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(wallId: GeometryId, thicknessMm: Double) {
        if (thicknessMm <= 0 || !thicknessMm.isFinite()) {
            throw InvalidGeometryException("El espesor debe ser positivo y finito")
        }
        recorder.execute(EditorMessage(R.string.undo_change_thickness)) {
            val wall = model.getOrNull(wallId) as? WallElement
                ?: throw ElementNotFoundException(wallId)
            val tx = model.beginTransaction()
            tx.applyChange(wall.copy(thicknessMm = thicknessMm))
            tx.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
            tx.commit(model)
        }
    }
}

class SetWallHeightUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(wallId: GeometryId, heightMm: Double) {
        if (heightMm <= 0 || !heightMm.isFinite()) {
            throw InvalidGeometryException("La altura debe ser positiva y finita")
        }
        recorder.execute(EditorMessage(R.string.undo_change_wall_height)) {
            val wall = model.getOrNull(wallId) as? WallElement
                ?: throw ElementNotFoundException(wallId)
            val tx = model.beginTransaction()
            tx.applyChange(wall.copy(heightMm = heightMm))
            tx.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
            tx.commit(model)
        }
    }
}

/**
 * Cambia la longitud de una pared manteniendo fijo su vértice inicial y
 * moviendo el vértice final a lo largo del eje. Si el vértice final es
 * compartido, la transacción de [FloorPlan.moveVertex] actualiza de forma
 * atómica paredes incidentes, huecos y contornos de habitaciones.
 */
class SetWallLengthUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(wallId: GeometryId, lengthMm: Double) {
        if (lengthMm <= GeometryTolerances.VERTEX_IDENTITY_MM || !lengthMm.isFinite()) {
            throw InvalidGeometryException(
                "La longitud debe ser mayor que ${GeometryTolerances.VERTEX_IDENTITY_MM} mm y finita"
            )
        }
        recorder.execute(EditorMessage(R.string.undo_change_wall_length)) {
            val wall = model.getOrNull(wallId) as? WallElement
                ?: throw ElementNotFoundException(wallId)
            val dirX = (wall.axis.end.x - wall.axis.start.x) / wall.lengthMm
            val dirY = (wall.axis.end.y - wall.axis.start.y) / wall.lengthMm
            val newEnd = Point2D(
                wall.axis.start.x + dirX * lengthMm,
                wall.axis.start.y + dirY * lengthMm
            )
            FloorPlan.moveVertex(model, wall.endVertexId, newEnd)
        }
    }
}

/**
 * Cambia el ángulo absoluto (grados) del eje de una pared manteniendo fijo el
 * vértice inicial y la longitud actual. El vértice final se mueve de forma
 * atómica con la misma validación de integridad que [SetWallLengthUseCase].
 */
class SetWallAngleUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(wallId: GeometryId, angleDeg: Double) {
        if (!angleDeg.isFinite()) {
            throw InvalidGeometryException("El ángulo debe ser finito")
        }
        recorder.execute(EditorMessage(R.string.undo_change_wall_angle)) {
            val wall = model.getOrNull(wallId) as? WallElement
                ?: throw ElementNotFoundException(wallId)
            val radians = Math.toRadians(angleDeg)
            val rawDx = kotlin.math.cos(radians) * wall.lengthMm
            val rawDy = kotlin.math.sin(radians) * wall.lengthMm
            val dx = if (kotlin.math.abs(rawDx) < 1e-9) 0.0 else rawDx
            val dy = if (kotlin.math.abs(rawDy) < 1e-9) 0.0 else rawDy
            val newEnd = Point2D(
                wall.axis.start.x + dx,
                wall.axis.start.y + dy
            )
            FloorPlan.moveVertex(model, wall.endVertexId, newEnd)
        }
    }
}

/**
 * Desplaza el vértice inicial de la pared a las coordenadas indicadas (mm).
 * La posición se define por el extremo inicial; el extremo final permanece.
 */
class SetWallPositionUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(wallId: GeometryId, xMm: Double, yMm: Double) {
        if (!xMm.isFinite() || !yMm.isFinite()) {
            throw InvalidGeometryException("La posición debe ser finita")
        }
        recorder.execute(EditorMessage(R.string.undo_move_wall)) {
            val wall = model.getOrNull(wallId) as? WallElement
                ?: throw ElementNotFoundException(wallId)
            FloorPlan.moveVertex(model, wall.startVertexId, Point2D(xMm, yMm))
        }
    }
}

class SetOpeningWidthUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(openingId: GeometryId, widthMm: Double) {
        if (widthMm <= 0 || !widthMm.isFinite()) {
            throw InvalidGeometryException("El ancho debe ser positivo y finito")
        }
        recorder.execute(EditorMessage(R.string.undo_change_opening_width)) {
            val snapshot = model.snapshot()
            val opening = snapshot[openingId] as? WallOpeningElement
                ?: throw ElementNotFoundException(openingId)
            val wall = snapshot[opening.wallId] as? WallElement
                ?: throw ElementNotFoundException(opening.wallId)
            if (opening.offsetFromStartMm + widthMm >
                wall.lengthMm + GeometryTolerances.GEOMETRIC_EPSILON
            ) {
                throw InvalidGeometryException("El hueco no cabe en la pared")
            }
            val newPlacement = PlanGeometry.openingSpan(
                wall,
                opening.offsetFromStartMm,
                widthMm
            )
            val tx = model.beginTransaction()
            tx.applyChange(opening.copy(widthMm = widthMm, placement = newPlacement))
            tx.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
            tx.commit(model)
        }
    }
}

class SetOpeningHeightUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(openingId: GeometryId, heightMm: Double) {
        if (heightMm <= 0 || !heightMm.isFinite()) {
            throw InvalidGeometryException("La altura debe ser positiva y finita")
        }
        recorder.execute(EditorMessage(R.string.undo_change_opening_height)) {
            val opening = model.getOrNull(openingId) as? WallOpeningElement
                ?: throw ElementNotFoundException(openingId)
            val tx = model.beginTransaction()
            tx.applyChange(opening.copy(heightMm = heightMm))
            tx.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
            tx.commit(model)
        }
    }
}

/**
 * Cambia la posición (offset desde el vértice inicial de la pared) de un hueco
 * manteniendo su ancho y validando que sigue dentro de la pared.
 */
class SetOpeningOffsetUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(openingId: GeometryId, offsetMm: Double) {
        if (offsetMm < 0 || !offsetMm.isFinite()) {
            throw InvalidGeometryException("El offset debe ser no negativo y finito")
        }
        recorder.execute(EditorMessage(R.string.undo_change_opening_offset)) {
            val snapshot = model.snapshot()
            val opening = snapshot[openingId] as? WallOpeningElement
                ?: throw ElementNotFoundException(openingId)
            val wall = snapshot[opening.wallId] as? WallElement
                ?: throw ElementNotFoundException(opening.wallId)
            if (offsetMm + opening.widthMm >
                wall.lengthMm + GeometryTolerances.GEOMETRIC_EPSILON
            ) {
                throw InvalidGeometryException("El hueco no cabe en la pared")
            }
            val newPlacement = PlanGeometry.openingSpan(
                wall,
                offsetMm,
                opening.widthMm
            )
            val tx = model.beginTransaction()
            tx.applyChange(
                opening.copy(
                    offsetFromStartMm = offsetMm,
                    placement = newPlacement
                )
            )
            tx.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
            tx.commit(model)
        }
    }
}

class SetOpeningFrameDepthUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(openingId: GeometryId, frameDepthMm: Double) {
        if (!frameDepthMm.isFinite() || frameDepthMm <= 0.0) {
            throw InvalidGeometryException(
                "La profundidad de marco debe ser positiva y finita: $frameDepthMm mm"
            )
        }
        recorder.execute(EditorMessage(R.string.undo_change_opening_frame)) {
            val opening = model.getOrNull(openingId) as? WallOpeningElement
                ?: throw ElementNotFoundException(openingId)
            if (opening.type != OpeningType.WINDOW) {
                throw InvalidGeometryException(
                    "Solo las ventanas pueden tener marco (hueco $openingId)"
                )
            }
            val tx = model.beginTransaction()
            tx.applyChange(opening.copy(frameDepthMm = frameDepthMm))
            tx.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
            tx.commit(model)
        }
    }
}

/**
 * F6.5.1.2: cambia la jamba de bisagra de una puerta batiente mediante
 * transacción validada y Undo/Redo. Solo admite puertas con DoorConfig.
 */
class SetOpeningDoorHingeUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(openingId: GeometryId, hinge: DoorHinge) {
        recorder.execute(EditorMessage(R.string.undo_change_door_hinge)) {
            val opening = model.getOrNull(openingId) as? WallOpeningElement
                ?: throw ElementNotFoundException(openingId)
            if (opening.type != OpeningType.DOOR) {
                throw InvalidGeometryException(
                    "Solo las puertas pueden cambiar la bisagra (hueco $openingId)"
                )
            }
            val config = opening.doorConfig
                ?: throw InvalidGeometryException(
                    "La puerta $openingId no tiene configuración de bisagra y giro"
                )
            if (config.hinge == hinge) return@execute
            val tx = model.beginTransaction()
            try {
                tx.applyChange(opening.copy(doorConfig = config.copy(hinge = hinge)))
                tx.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
                tx.commit(model)
            } catch (e: Exception) {
                try {
                    tx.rollback()
                } catch (_: Exception) {
                    // La transacción ya pudo quedar cerrada por el fallo de validación.
                }
                throw e
            }
        }
    }
}

/**
 * F6.5.1.2: cambia el sentido de giro de una puerta batiente mediante
 * transacción validada y Undo/Redo. Solo admite puertas con DoorConfig.
 */
class SetOpeningDoorSwingUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(openingId: GeometryId, swing: DoorSwing) {
        recorder.execute(EditorMessage(R.string.undo_change_door_swing)) {
            val opening = model.getOrNull(openingId) as? WallOpeningElement
                ?: throw ElementNotFoundException(openingId)
            if (opening.type != OpeningType.DOOR) {
                throw InvalidGeometryException(
                    "Solo las puertas pueden cambiar el sentido de giro (hueco $openingId)"
                )
            }
            val config = opening.doorConfig
                ?: throw InvalidGeometryException(
                    "La puerta $openingId no tiene configuración de bisagra y giro"
                )
            if (config.swing == swing) return@execute
            val tx = model.beginTransaction()
            try {
                tx.applyChange(opening.copy(doorConfig = config.copy(swing = swing)))
                tx.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
                tx.commit(model)
            } catch (e: Exception) {
                try {
                    tx.rollback()
                } catch (_: Exception) {
                    // La transacción ya pudo quedar cerrada por el fallo de validación.
                }
                throw e
            }
        }
    }
}

class FlipOpeningFaceUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(openingId: GeometryId) {
        recorder.execute(EditorMessage(R.string.undo_flip_opening_face)) {
            val opening = model.getOrNull(openingId) as? WallOpeningElement
                ?: throw ElementNotFoundException(openingId)
            val tx = model.beginTransaction()
            tx.applyChange(opening.copy(referenceFace = opening.referenceFace.opposite()))
            tx.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
            tx.commit(model)
        }
    }
}

class RenameRoomUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(roomId: GeometryId, name: String) {
        if (name.isBlank()) {
            throw InvalidGeometryException("El nombre no puede estar vacío")
        }
        recorder.execute(EditorMessage(R.string.undo_rename_room)) {
            val room = model.getOrNull(roomId) as? RoomElement
                ?: throw ElementNotFoundException(roomId)
            FloorPlan.updateRoom(model, roomId, room.number, name)
        }
    }
}

class SetCircleRadiusUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(circleId: GeometryId, radiusMm: Double) {
        if (radiusMm <= 0 || !radiusMm.isFinite()) {
            throw InvalidGeometryException("El radio debe ser positivo y finito")
        }
        recorder.execute(EditorMessage(R.string.undo_change_circle_radius)) {
            val circle = model.getOrNull(circleId) as? CircleElement
                ?: throw ElementNotFoundException(circleId)
            val tx = model.beginTransaction()
            tx.applyChange(circle.copy(radiusMm = radiusMm))
            tx.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
            tx.commit(model)
        }
    }
}

class SetCircleCenterUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(circleId: GeometryId, xMm: Double, yMm: Double) {
        if (!xMm.isFinite() || !yMm.isFinite()) {
            throw InvalidGeometryException("La posición debe ser finita")
        }
        recorder.execute(EditorMessage(R.string.undo_move_circle)) {
            val circle = model.getOrNull(circleId) as? CircleElement
                ?: throw ElementNotFoundException(circleId)
            val tx = model.beginTransaction()
            tx.applyChange(circle.copy(center = Point2D(xMm, yMm)))
            tx.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
            tx.commit(model)
        }
    }
}

class SetCircleFillUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(circleId: GeometryId, fill: FillStyle?) {
        recorder.execute(EditorMessage(R.string.undo_change_circle_fill)) {
            val circle = model.getOrNull(circleId) as? CircleElement
                ?: throw ElementNotFoundException(circleId)
            val tx = model.beginTransaction()
            tx.applyChange(circle.copy(fill = fill))
            tx.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
            tx.commit(model)
        }
    }
}

class SetRectangleFillUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(rectangleId: GeometryId, fill: FillStyle?) {
        recorder.execute(EditorMessage(R.string.undo_change_rectangle_fill)) {
            val rectangle = model.getOrNull(rectangleId) as? RectangleElement
                ?: throw ElementNotFoundException(rectangleId)
            val tx = model.beginTransaction()
            tx.applyChange(rectangle.copy(fill = fill))
            tx.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
            tx.commit(model)
        }
    }
}

class DeleteElementUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(elementId: GeometryId) {
        val snapshot = model.snapshot()
        val element = snapshot[elementId]
            ?: throw ElementNotFoundException(elementId)
        when (element) {
            is WallOpeningElement -> {
                recorder.execute(EditorMessage(R.string.undo_delete_opening)) {
                    val tx = model.beginTransaction()
                    tx.applyRemoval(elementId)
                    tx.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
                    tx.commit(model)
                }
            }
            is RoomElement -> {
                recorder.execute(EditorMessage(R.string.undo_delete_room)) {
                    FloorPlan.deleteRoom(model, elementId)
                }
            }
            is CircleElement -> {
                recorder.execute(EditorMessage(R.string.undo_delete_circle)) {
                    val tx = model.beginTransaction()
                    tx.applyRemoval(elementId)
                    tx.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
                    tx.commit(model)
                }
            }
            is SegmentElement -> {
                recorder.execute(EditorMessage(R.string.undo_delete_line)) {
                    val tx = model.beginTransaction()
                    tx.applyRemoval(elementId)
                    tx.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
                    tx.commit(model)
                }
            }
            is RectangleElement -> {
                recorder.execute(EditorMessage(R.string.undo_delete_rectangle)) {
                    val tx = model.beginTransaction()
                    tx.applyRemoval(elementId)
                    tx.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
                    tx.commit(model)
                }
            }
            is WallElement -> {
                recorder.execute(EditorMessage(R.string.undo_delete_wall)) {
                    FloorPlan.deleteWall(model, elementId)
                }
            }
            is VertexElement -> {
                val usedByWall = snapshot.values
                    .filterIsInstance<WallElement>()
                    .any { it.startVertexId == elementId || it.endVertexId == elementId }
                if (usedByWall) {
                    throw InvalidGeometryException(
                        "No se puede eliminar un vértice conectado a paredes"
                    )
                }
                recorder.execute(EditorMessage(R.string.undo_delete_vertex)) {
                    val tx = model.beginTransaction()
                    tx.applyRemoval(elementId)
                    tx.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
                    tx.commit(model)
                }
            }
            is DimensionElement -> {
                recorder.execute(EditorMessage(R.string.undo_delete_dimension)) {
                    DimensionPlan.delete(model, elementId)
                }
            }
            else -> throw InvalidGeometryException(
                "Tipo de elemento no eliminable: ${element::class.simpleName}"
            )
        }
    }
}

class CreateLevelUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(
        name: String,
        elevationMm: Double,
        heightMm: Double = LevelElement.DEFAULT_LEVEL_HEIGHT_MM
    ): LevelId = recorder.execute(EditorMessage(R.string.undo_create_level)) {
        LevelPlan.createLevel(model, name, elevationMm, heightMm)
    }
}

class UpdateLevelUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(
        levelId: LevelId,
        name: String,
        elevationMm: Double,
        heightMm: Double
    ): LevelElement = recorder.execute(EditorMessage(R.string.undo_edit_level)) {
        LevelPlan.updateLevel(model, levelId, name, elevationMm, heightMm)
    }
}

class ReorderLevelUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(levelId: LevelId, newIndex: Int): List<LevelElement> =
        recorder.execute(EditorMessage(R.string.undo_reorder_level)) {
            LevelPlan.reorderLevel(model, levelId, newIndex)
        }
}

class DeleteLevelUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(levelId: LevelId) {
        recorder.execute(EditorMessage(R.string.undo_delete_level)) {
            LevelPlan.deleteLevel(model, levelId)
        }
    }
}

class CreateLayerUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(
        name: String,
        colorArgb: Long = LayerElement.DEFAULT_COLOR_ARGB,
        lineWidthMm: Double = LayerElement.DEFAULT_LINE_WIDTH_MM,
        printEnabled: Boolean = true
    ): LayerId = recorder.execute(EditorMessage(R.string.undo_create_layer)) {
        LayerPlan.createLayer(model, name, colorArgb, lineWidthMm, printEnabled)
    }
}

class UpdateLayerUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(
        layerId: LayerId,
        name: String,
        colorArgb: Long,
        lineWidthMm: Double,
        printEnabled: Boolean,
        visible: Boolean,
        locked: Boolean
    ): LayerElement = recorder.execute(EditorMessage(R.string.undo_edit_layer)) {
        LayerPlan.updateLayer(
            model = model,
            layerId = layerId,
            name = name,
            colorArgb = colorArgb,
            lineWidthMm = lineWidthMm,
            printEnabled = printEnabled,
            visible = visible,
            locked = locked
        )
    }
}

class DeleteLayerUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(layerId: LayerId) {
        recorder.execute(EditorMessage(R.string.undo_delete_layer)) {
            LayerPlan.deleteLayer(model, layerId)
        }
    }
}

class CreateMaterialUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(
        name: String,
        category: String = MaterialElement.DEFAULT_CATEGORY,
        colorArgb: Long = MaterialElement.DEFAULT_COLOR_ARGB,
        pattern: MaterialPattern = MaterialPattern.NONE
    ): MaterialId = recorder.execute(EditorMessage(R.string.undo_create_material)) {
        MaterialPlan.createMaterial(model, name, category, colorArgb, pattern)
    }
}

class UpdateMaterialUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(
        materialId: MaterialId,
        name: String,
        category: String,
        colorArgb: Long,
        pattern: MaterialPattern
    ): MaterialElement = recorder.execute(EditorMessage(R.string.undo_edit_material)) {
        MaterialPlan.updateMaterial(model, materialId, name, category, colorArgb, pattern)
    }
}

class DeleteMaterialUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(materialId: MaterialId) {
        recorder.execute(EditorMessage(R.string.undo_delete_material)) {
            MaterialPlan.deleteMaterial(model, materialId)
        }
    }
}

class SetElementLayerUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(elementId: GeometryId, layerId: LayerId?) {
        recorder.execute(EditorMessage(R.string.undo_change_layer_assignment)) {
            ElementStylePlan.setLayer(model, elementId, layerId)
        }
    }
}

class SetElementVisibilityUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(elementId: GeometryId, visible: Boolean) {
        recorder.execute(EditorMessage(R.string.undo_toggle_visibility)) {
            ElementStylePlan.setVisible(model, elementId, visible)
        }
    }
}

class SetElementMaterialUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(elementId: GeometryId, materialId: MaterialId?) {
        recorder.execute(EditorMessage(R.string.undo_change_material_assignment)) {
            ElementStylePlan.setMaterial(model, elementId, materialId)
        }
    }
}

/**
 * F6.4: transformaciones y modificaciones CAD sobre la selección actual.
 * Cada caso de uso registra un único comando Undo/Redo transaccional.
 */
class MoveSelectionUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(
        selectedIds: Set<GeometryId>,
        deltaX: Double,
        deltaY: Double
    ): Set<GeometryId> = recorder.execute(EditorMessage(R.string.undo_move_selection)) {
        CadTransformPlan.move(model, selectedIds, deltaX, deltaY).selectedIds
    }
}

class CopySelectionUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(
        selectedIds: Set<GeometryId>,
        deltaX: Double,
        deltaY: Double
    ): Set<GeometryId> = recorder.execute(EditorMessage(R.string.undo_copy_selection)) {
        CadTransformPlan.copy(model, selectedIds, deltaX, deltaY).selectedIds
    }
}

class RotateSelectionUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(
        selectedIds: Set<GeometryId>,
        pivot: Point2D,
        angleDeg: Double
    ): Set<GeometryId> = recorder.execute(EditorMessage(R.string.undo_rotate_selection)) {
        CadTransformPlan.rotate(model, selectedIds, pivot, angleDeg).selectedIds
    }
}

class MirrorSelectionUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(
        selectedIds: Set<GeometryId>,
        axisStart: Point2D,
        axisEnd: Point2D
    ): Set<GeometryId> = recorder.execute(EditorMessage(R.string.undo_mirror_selection)) {
        CadTransformPlan.mirror(model, selectedIds, axisStart, axisEnd).selectedIds
    }
}

class TrimElementUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(
        targetId: GeometryId,
        cutterId: GeometryId,
        pickPoint: Point2D
    ): GeometryId = recorder.execute(EditorMessage(R.string.undo_trim_element)) {
        CadModifyPlan.trim(model, targetId, cutterId, pickPoint)
    }
}

class ExtendElementUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(
        targetId: GeometryId,
        cutterId: GeometryId,
        endpoint: LinearEndpoint
    ): GeometryId = recorder.execute(EditorMessage(R.string.undo_extend_element)) {
        CadModifyPlan.extend(model, targetId, cutterId, endpoint)
    }
}

class OffsetElementUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(
        targetId: GeometryId,
        distanceMm: Double
    ): GeometryId = recorder.execute(EditorMessage(R.string.undo_offset_element)) {
        CadModifyPlan.offset(model, targetId, distanceMm)
    }
}

class UndoUseCase(
    private val history: EditHistory
) {
    operator fun invoke(model: GeometryModel): EditorMessage = history.undo(model)
}

class RedoUseCase(
    private val history: EditHistory
) {
    operator fun invoke(model: GeometryModel): EditorMessage = history.redo(model)
}
