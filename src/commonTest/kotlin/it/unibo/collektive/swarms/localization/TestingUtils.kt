package it.unibo.collektive.swarms.localization

import it.unibo.collektive.aggregate.alignment.PerformanceProfile
import it.unibo.collektive.aggregate.api.Aggregate
import it.unibo.collektive.swarms.geometry.Position
import it.unibo.collektive.swarms.geometry.Vector2D
import it.unibo.collektive.swarms.geometry.minus
import it.unibo.collektive.swarms.sensors.DistanceSensor
import it.unibo.collektive.swarms.sensors.LocationSensor
import it.unibo.collektive.swarms.sensors.RelativePositionSensor
import it.unibo.collektive.testing.Environment
import it.unibo.collektive.testing.EnvironmentWithMeshNetwork
import it.unibo.collektive.testing.mooreGrid
import kotlin.math.roundToLong
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

private const val TOLERANCE = 1e-9

internal typealias Program = Aggregate<Int>.(Environment<ReferenceFrame?>) -> ReferenceFrame?

/** The true position of device [id]. */
internal fun Environment<*>.where(id: Int): Position = positionOf(id).let { Position(it.x, it.y) }

/** The true offsets (`neighbor - self`) of the neighbors of device [id]. */
internal fun Environment<*>.trueOffsets(id: Int): List<Vector2D> =
    neighborsOf(get(id)).map { where(it.id) - where(id) }

// Ideal sensors, reading the positions in the environment.
internal val global: Program = { env -> globalPositioning(LocationSensor { env.where(localId) }) }
internal val leaderRelative: Program = { env ->
    leaderPositioning(RelativePositionSensor { env.where(localId) - env.where(it) })
}

internal fun anchorBased(parameters: AnchorParameters): Program = { env ->
    anchorPositioning(DistanceSensor { (env.where(localId) - env.where(it)).norm }, parameters)
}

internal fun grid(size: Int, program: Program) =
    mooreGrid<ReferenceFrame?>(size, size, null, PerformanceProfile.ForSimulation, program)

internal fun EnvironmentWithMeshNetwork<ReferenceFrame?>.cycles(rounds: Int) =
    apply { repeat(rounds) { cycleInOrder() } }

internal fun EnvironmentWithMeshNetwork<ReferenceFrame?>.frames(): Map<Int, ReferenceFrame> =
    status().mapValues { (id, frame) -> assertNotNull(frame, "Device $id has no frame") }

internal fun assertSameVectors(expected: List<Vector2D>, actual: List<Vector2D>, message: String) {
    assertEquals(expected.size, actual.size, message)
    // Rounded keys, so that 0.0 and -0.0 (or tiny errors) do not change the order.
    val order = compareBy<Vector2D>({ (it.x * 1e6).roundToLong() }, { (it.y * 1e6).roundToLong() })
    expected.sortedWith(order).zip(actual.sortedWith(order)).forEach { (e, a) ->
        assertEquals(e.x, a.x, TOLERANCE, message)
        assertEquals(e.y, a.y, TOLERANCE, message)
    }
}

internal fun EnvironmentWithMeshNetwork<ReferenceFrame?>.assertLeaderRelativeIsExact() {
    val frames = frames()
    val leaders = frames.filterValues { it.isLeader }.keys
    assertEquals(1, leaders.size, "Exactly one leader expected, got $leaders")
    val leader = where(leaders.single())
    frames.forEach { (id, frame) ->
        val position = assertNotNull(frame.position, "Device $id is not localized")
        val expected = where(id) - leader
        assertEquals(expected.x, position.x, TOLERANCE, "x of device $id")
        assertEquals(expected.y, position.y, TOLERANCE, "y of device $id")
        assertSameVectors(trueOffsets(id), frame.offsets, "Offsets of device $id")
    }
}
