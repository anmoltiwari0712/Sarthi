package `in`.sarthi.guide

import org.junit.Assert.*
import org.junit.Test

class ExampleTurnTest {
    private fun sharedTurn(): ExampleTurn =
        requireNotNull(javaClass.getResourceAsStream("/turn.json")).bufferedReader().use(::readTurn)

    @Test fun sharedExampleHasAnObservedTarget() {
        val turn = sharedTurn()
        assertTrue(turn.targetLabel().isNotBlank())
        assertEquals(turn.step.step_id, turn.observation.after_step)
        assertNotEquals(turn.screen.snapshot_id, turn.observation.screen.snapshot_id)
    }

    @Test(expected = IllegalArgumentException::class)
    fun anotherSnapshotCannotSupplyThePreviewLabel() {
        val turn = sharedTurn()
        turn.copy(step = turn.step.copy(snapshot_id = "other")).targetLabel()
    }
}
