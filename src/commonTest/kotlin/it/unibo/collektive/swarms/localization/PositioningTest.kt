package it.unibo.collektive.swarms.localization

import it.unibo.collektive.swarms.geometry.Position
import it.unibo.collektive.swarms.geometry.minus
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import it.unibo.collektive.testing.Position as GridPosition

class PositioningTest {
    @Test
    fun `global positioning sees the true offsets of the neighbors`() {
        val env = grid(4, global).cycles(3)
        env.frames().forEach { (id, frame) ->
            assertEquals(env.where(id), frame.position)
            assertSameVectors(env.trueOffsets(id), frame.offsets, "Offsets of device $id")
        }
    }

    @Test
    fun `leader-relative positioning places every device relative to the leader`() {
        grid(5, leaderRelative).cycles(20).assertLeaderRelativeIsExact()
    }

    @Test
    fun `a device joining late is positioned like the others`() {
        // The new device is first seen as unaligned (field default) by its neighbors, and vice versa.
        val env = grid(4, leaderRelative).cycles(20)
        env.addNode(GridPosition(4.0, 4.0, 0.0), null, program = leaderRelative)
        env.cycles(20).assertLeaderRelativeIsExact()
        val globalEnv = grid(4, global).cycles(3)
        globalEnv.addNode(GridPosition(4.0, 4.0, 0.0), null, program = global)
        globalEnv.cycles(3).frames().forEach { (id, frame) ->
            assertSameVectors(globalEnv.trueOffsets(id), frame.offsets, "Offsets of device $id")
        }
    }

    @Test
    fun `anchor-based positioning elects three anchors and localizes everyone`() {
        val env = grid(10, anchorBased(AnchorParameters(anchorsSize = 6.0, minAnchorsHeight = 4.0))).cycles(300)
        val frames = env.frames()
        listOf(AnchorRole.ANCHOR_1, AnchorRole.ANCHOR_2, AnchorRole.ANCHOR_3).forEach { role ->
            assertEquals(1, frames.values.count { it.anchorRole == role }, "Exactly one $role expected")
        }
        assertEquals(1, frames.values.map { it.center }.distinct().size, "All devices must agree on the frame")
        val positions = frames.mapValues { (id, frame) -> assertNotNull(frame.position, "Device $id not localized") }
        val anchor1 = positions.getValue(frames.filterValues { it.anchorRole == AnchorRole.ANCHOR_1 }.keys.single())
        assertEquals(0.0, anchor1.x, 1e-6)
        assertEquals(0.0, anchor1.y, 1e-6)
        // DV-distance on a grid is approximate (path != straight line): check the shape of the swarm, up to an
        // isometry, through the distances between estimated positions.
        val ids = positions.keys.toList()
        val errors = ids.flatMapIndexed { i, a ->
            ids.drop(i + 1).map { b ->
                abs((positions.getValue(a) - positions.getValue(b)).norm - (env.where(a) - env.where(b)).norm)
            }
        }
        val meanError = errors.average()
        assertTrue(meanError < 1.5, "Mean error on the distances between devices too large: $meanError")
        // The offsets keep the measured lengths (1 or sqrt(2) in a Moore grid).
        frames.forEach { (id, frame) ->
            assertTrue(frame.offsets.isNotEmpty(), "Device $id has no offsets")
            assertTrue(
                frame.offsets.all { abs(it.norm - 1.0) < 1e-6 || abs(it.norm - sqrt(2.0)) < 1e-6 },
                "Offsets of device $id do not keep the measured distances: ${frame.offsets}",
            )
        }
    }

    @Test
    fun `an isolated device`() {
        val alone = grid(1, global).cycles(2).frames().getValue(0)
        assertEquals(Position.origin, alone.position)
        assertTrue(alone.offsets.isEmpty())
        val leader = grid(1, leaderRelative).cycles(2).frames().getValue(0)
        assertTrue(leader.isLeader)
        assertEquals(Position.origin, leader.position)
        assertTrue(leader.offsets.isEmpty())
        val anchor = grid(1, anchorBased(AnchorParameters())).cycles(2).frames().getValue(0)
        assertEquals(AnchorRole.ANCHOR_1, anchor.anchorRole)
        assertNull(anchor.position, "No frame with a single anchor")
        assertTrue(anchor.offsets.isEmpty())
    }
}
