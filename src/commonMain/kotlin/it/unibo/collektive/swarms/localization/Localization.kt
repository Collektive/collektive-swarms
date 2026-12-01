package it.unibo.collektive.swarms.localization

import it.unibo.collektive.aggregate.Field
import it.unibo.collektive.aggregate.api.Aggregate
import it.unibo.collektive.aggregate.api.field.alignedMapValues
import it.unibo.collektive.aggregate.api.mapNeighborhood
import it.unibo.collektive.aggregate.api.neighboring
import it.unibo.collektive.aggregate.values
import it.unibo.collektive.stdlib.spreading.distanceTo
import it.unibo.collektive.stdlib.spreading.gradientCast
import it.unibo.collektive.swarms.geometry.Position
import it.unibo.collektive.swarms.geometry.Vector2D
import it.unibo.collektive.swarms.geometry.minus
import it.unibo.collektive.swarms.geometry.plus
import it.unibo.collektive.swarms.geometry.times
import it.unibo.collektive.swarms.geometry.zeroSpeed
import it.unibo.collektive.swarms.sensors.RelativePositionSensor
import kotlin.Double.Companion.NaN
import kotlin.Double.Companion.POSITIVE_INFINITY

/**
 * Where a device is in the [frame] fixed by the anchors.
 *
 * @property frame the frame fixed by the anchors.
 * @property position the estimated position in the [frame], null until the frame is known.
 */
data class Localization(val frame: AnchorFrame, val position: Position?)

/**
 * Range-only localization (DV-distance, as in the APS of Niculescu & Nath): given its [role], every device measures
 * its path distances to the three anchors over the [neighborDistances], the anchors broadcast their mutual distances,
 * and the device trilaterates its position in the frame they fix.
 */
fun Aggregate<Int>.localize(role: AnchorRole, neighborDistances: Field<Int, Double>): Localization {
    val isAnchor2 = role == AnchorRole.ANCHOR_2
    val isAnchor3 = role == AnchorRole.ANCHOR_3
    val distanceToAnchor1 = distanceTo(role == AnchorRole.ANCHOR_1, neighborDistances)
    val distanceToAnchor2 = distanceTo(isAnchor2, neighborDistances)
    val distanceToAnchor3 = distanceTo(isAnchor3, neighborDistances)
    // The anchors broadcast their mutual distances (NaN until they get here).
    val anchor1ToAnchor2 = gradientCast(isAnchor2, if (isAnchor2) distanceToAnchor1 else NaN, neighborDistances)
    val (anchor1ToAnchor3, anchor2ToAnchor3) = gradientCast(
        isAnchor3,
        if (isAnchor3) distanceToAnchor1 to distanceToAnchor2 else NaN to NaN,
        neighborDistances,
    )
    val frame = AnchorFrame(anchor1ToAnchor2, anchor1ToAnchor3, anchor2ToAnchor3)
    return Localization(frame, frame.trilaterate(distanceToAnchor1, distanceToAnchor2, distanceToAnchor3))
}

/**
 * The offsets of the neighbors (`neighbor - self`), in the anchor frame: the direction comes from the estimated
 * [position]s, the length from the measured [neighborDistances]. Empty until the device is localized.
 */
fun Aggregate<Int>.offsetsFromEstimates(position: Position?, neighborDistances: Field<Int, Double>): List<Vector2D> =
    neighboring(position).alignedMapValues(neighborDistances) { neighborPosition, measuredDistance ->
        when {
            position == null || neighborPosition == null -> null
            else -> (neighborPosition - position).let { it * (measuredDistance / it.norm) }
        }
    }.neighbors.values.list.filterNotNull().filter { it.norm.isFinite() }

/**
 * Computes the position of the device in the frame of the [source] (which sits at the origin),
 * accumulating the (dx, dy) perceived by [sensor] along the shortest path towards the source.
 */
fun Aggregate<Int>.positionRelativeTo(source: Boolean, sensor: RelativePositionSensor): Position {
    val (_, relative) = gradientCast(
        source = source,
        local = localId to zeroSpeed,
        metric = mapNeighborhood(default = POSITIVE_INFINITY) { sensor.relativeTo(it).norm },
        accumulateData = { _, _, (neighbor, position) -> localId to position + sensor.relativeTo(neighbor) },
    )
    return Position(relative.x, relative.y)
}
