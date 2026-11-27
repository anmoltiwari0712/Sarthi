package `in`.sarthi.guide

import com.google.gson.Gson
import java.io.Reader

internal data class ExampleControl(val id: String, val label: String)
internal data class ExampleScreen(val snapshot_id: String, val elements: List<ExampleControl>)
internal data class ExampleStep(val snapshot_id: String, val target: String, val step_id: String)
internal data class ExampleObservation(val after_step: String, val screen: ExampleScreen)
internal data class ExampleTurn(
    val screen: ExampleScreen,
    val step: ExampleStep,
    val observation: ExampleObservation
) {
    fun targetLabel(): String {
        require(step.snapshot_id == screen.snapshot_id) { "The example step belongs to another screen" }
        return screen.elements.single { it.id == step.target }.label
    }
}

internal fun readTurn(reader: Reader): ExampleTurn = Gson().fromJson(reader, ExampleTurn::class.java)
