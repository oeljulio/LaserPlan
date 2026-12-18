package com.personal.laserplan.editor.application

import com.personal.laserplan.geometry.CircleElement
import com.personal.laserplan.geometry.DimensionElement
import com.personal.laserplan.geometry.DimensionPlan
import com.personal.laserplan.geometry.ElementNotFoundException
import com.personal.laserplan.geometry.FillStyle
import com.personal.laserplan.geometry.FloorPlan
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.GeometryTolerances
import com.personal.laserplan.geometry.InvalidGeometryException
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
    fun <T> execute(label: String, block: () -> T): T {
        val before = model.snapshot()
        val result = block()
        val after = model.snapshot()
        if (before != after) {
            history.record(
                label = label,
                delta = ElementDelta.between(before, after),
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
        snapToleranceMm: Double
    ): GeometryId = recorder.execute("Crear pared") {
        FloorPlan.createWallAt(
            model = model,
            start = start,
            end = end,
            thicknessMm = thicknessMm,
            snapToleranceMm = snapToleranceMm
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
        thicknessMm: Double
    ): WallCreationResult = recorder.execute("Crear pared") {
        FloorPlan.createWallBetweenDetailed(
            model = model,
            start = start,
            end = end,
            thicknessMm = thicknessMm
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
        roomName: String = "Habitación"
    ): RectangleResult = recorder.execute("Crear rectángulo") {
        FloorPlan.createRectangle(
            model = model,
            cornerA = cornerA,
            cornerB = cornerB,
            thicknessMm = thicknessMm,
            createRoom = createRoom,
            roomName = roomName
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
        fill: FillStyle? = null
    ): GeometryId =
        recorder.execute("Crear círculo") {
            FloorPlan.createCircle(model, center, radiusMm, fill = fill)
        }
}

class CreateSegmentUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(start: Point2D, end: Point2D): GeometryId =
        recorder.execute("Crear línea") {
            FloorPlan.createSegment(model, start, end)
        }
}

class CreateGeometricRectangleUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(
        cornerA: Point2D,
        cornerB: Point2D,
        fill: FillStyle? = null
    ): GeometryId =
        recorder.execute("Crear rectángulo geométrico") {
            FloorPlan.createGeometricRectangle(model, cornerA, cornerB, fill = fill)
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
        return recorder.execute("Crear habitación") {
            FloorPlan.createRoom(model, loop, name)
        }
    }
}

class PreviewRoomAtUseCase(
    private val model: GeometryModel
) {
    operator fun invoke(point: Point2D) = FloorPlan.previewRoomAt(model, point)
}

class CreateRoomFromPointUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(
        point: Point2D,
        number: String = "",
        name: String = ""
    ): GeometryId = recorder.execute("Crear habitación") {
        FloorPlan.createRoomFromPoint(
            model = model,
            point = point,
            number = number,
            name = name
        )
    }
}

class UpdateRoomUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(roomId: GeometryId, number: String, name: String) {
        recorder.execute("Editar habitación") {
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
        referenceFace: WallFace
    ): GeometryId = recorder.execute("Añadir hueco") {
        FloorPlan.addOpening(model, wallId, type, offsetMm, widthMm, heightMm, referenceFace)
    }
}

class MoveVertexUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(vertexId: GeometryId, newPosition: Point2D) {
        recorder.execute("Mover vértice") {
            FloorPlan.moveVertex(model, vertexId, newPosition)
        }
    }
}

class SplitWallUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(wallId: GeometryId, point: Point2D): SplitResult =
        recorder.execute("Dividir pared") {
            FloorPlan.splitWall(model, wallId, point)
        }
}

class ReverseWallUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(wallId: GeometryId): WallElement =
        recorder.execute("Invertir eje de pared") {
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
        recorder.execute("Cambiar espesor") {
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
        recorder.execute("Cambiar altura de pared") {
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
        recorder.execute("Cambiar longitud de pared") {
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
        recorder.execute("Cambiar ángulo de pared") {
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
        recorder.execute("Mover pared") {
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
        recorder.execute("Cambiar ancho de hueco") {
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
        recorder.execute("Cambiar alto de hueco") {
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
        recorder.execute("Cambiar posición de hueco") {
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

class FlipOpeningFaceUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(openingId: GeometryId) {
        recorder.execute("Invertir cara de hueco") {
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
        recorder.execute("Renombrar habitación") {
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
        recorder.execute("Cambiar radio de círculo") {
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
        recorder.execute("Mover círculo") {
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
        recorder.execute("Cambiar relleno de círculo") {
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
        recorder.execute("Cambiar relleno de rectángulo") {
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
                recorder.execute("Eliminar hueco") {
                    val tx = model.beginTransaction()
                    tx.applyRemoval(elementId)
                    tx.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
                    tx.commit(model)
                }
            }
            is RoomElement -> {
                recorder.execute("Eliminar habitación") {
                    FloorPlan.deleteRoom(model, elementId)
                }
            }
            is CircleElement -> {
                recorder.execute("Eliminar círculo") {
                    val tx = model.beginTransaction()
                    tx.applyRemoval(elementId)
                    tx.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
                    tx.commit(model)
                }
            }
            is SegmentElement -> {
                recorder.execute("Eliminar línea") {
                    val tx = model.beginTransaction()
                    tx.applyRemoval(elementId)
                    tx.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
                    tx.commit(model)
                }
            }
            is RectangleElement -> {
                recorder.execute("Eliminar rectángulo") {
                    val tx = model.beginTransaction()
                    tx.applyRemoval(elementId)
                    tx.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
                    tx.commit(model)
                }
            }
            is WallElement -> {
                recorder.execute("Eliminar pared") {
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
                recorder.execute("Eliminar vértice") {
                    val tx = model.beginTransaction()
                    tx.applyRemoval(elementId)
                    tx.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
                    tx.commit(model)
                }
            }
            is DimensionElement -> {
                recorder.execute("Eliminar cota") {
                    DimensionPlan.delete(model, elementId)
                }
            }
            else -> throw InvalidGeometryException(
                "Tipo de elemento no eliminable: ${element::class.simpleName}"
            )
        }
    }
}

class UndoUseCase(
    private val history: EditHistory
) {
    operator fun invoke(model: GeometryModel): String = history.undo(model)
}

class RedoUseCase(
    private val history: EditHistory
) {
    operator fun invoke(model: GeometryModel): String = history.redo(model)
}
