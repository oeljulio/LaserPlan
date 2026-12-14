package com.personal.laserplan.editor.application

import com.personal.laserplan.geometry.ElementNotFoundException
import com.personal.laserplan.geometry.FloorPlan
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.GeometryTolerances
import com.personal.laserplan.geometry.InvalidGeometryException
import com.personal.laserplan.geometry.OpeningType
import com.personal.laserplan.geometry.PlanGeometry
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.RectangleResult
import com.personal.laserplan.geometry.RoomElement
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
    operator fun invoke(center: Point2D, radiusMm: Double): GeometryId =
        recorder.execute("Crear círculo") {
            FloorPlan.createCircle(model, center, radiusMm)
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
            val tx = model.beginTransaction()
            tx.applyChange(room.copy(name = name))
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
        val element = model.getOrNull(elementId)
            ?: throw ElementNotFoundException(elementId)
        val label = when (element) {
            is WallOpeningElement -> "Eliminar hueco"
            is RoomElement -> "Eliminar habitación"
            else -> throw InvalidGeometryException(
                "Solo se pueden eliminar huecos y habitaciones"
            )
        }
        recorder.execute(label) {
            val tx = model.beginTransaction()
            tx.applyRemoval(elementId)
            tx.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
            tx.commit(model)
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
