package it.unibo.collektive.swarms.sensors

import it.unibo.collektive.swarms.geometry.Position
import it.unibo.collektive.swarms.geometry.SpeedControl2D
import it.unibo.collektive.swarms.geometry.Vector2D
import kotlin.Double.Companion.POSITIVE_INFINITY

// What a device perceives of space: the library reads its sensors only through these interfaces, so that the same
// program runs on a simulator or on a real robot, whichever implements them.

/** A sensor of the global coordinates of the device (e.g., GPS or a motion-capture system). */
fun interface LocationSensor {
    /** The coordinates of the device in the global frame. */
    fun coordinates(): Position
}

/**
 * A sensor of the displacement (dx, dy) of the neighbors, in a frame aligned with the global one, without positions.
 */
fun interface RelativePositionSensor {
    /** The vector going from [neighbor] to this device (`self - neighbor`). */
    fun relativeTo(neighbor: Int): Vector2D

    /** Well-known displacements. */
    companion object {
        /** The displacement of a device without a reading: infinitely far, so that it is never picked. */
        val unknownOffset: SpeedControl2D = SpeedControl2D(POSITIVE_INFINITY, POSITIVE_INFINITY)
    }
}

/** A range-only sensor: the distance from each neighbor, without bearing (e.g., UWB ranging). */
fun interface DistanceSensor {
    /** The distance from [neighbor]. */
    fun distanceTo(neighbor: Int): Double
}
