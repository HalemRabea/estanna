package app.estanna.ai

import app.estanna.core.ScanInput
import app.estanna.core.VerdictLevel
import app.estanna.core.rules.RulesEngine
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Runs the rules engine on data/samples.jsonl and prints the numbers that go in your README.
 *
 * "Caught" = LIKELY_SCAM or SUSPICIOUS for a scam message.
 * "False alarm" = LIKELY_SCAM for a legit message (SUSPICIOUS on legit is tolerated but reported).
 *
 * Run: ./gradlew :ai:jvmTest --tests "*DatasetEvalTest*"
 */
class DatasetEvalTest {

    data class Sample(val id: String, val label: String, val category: String, val text: String)

    private fun load(): List<Sample> {
        val dir = System.getProperty("estanna.dataDir") ?: "../data"
        return File(dir, "samples.jsonl").readLines().filter { it.isNotBlank() }.map { line ->
            val o = Json.parseToJsonElement(line) as JsonObject
            Sample(
                id = o["id"]!!.jsonPrimitive.content,
                label = o["label"]!!.jsonPrimitive.content,
                category = o["category"]!!.jsonPrimitive.content,
                text = o["text"]!!.jsonPrimitive.content,
            )
        }
    }

    @Test fun rulesEngineOnDataset() {
        val engine = RulesEngine()
        val samples = load()
        val scams = samples.filter { it.label == "scam" }
        val legit = samples.filter { it.label == "legit" }

        val missed = scams.filter { engine.scan(ScanInput(it.text)).level == VerdictLevel.LOOKS_OK }
        val falseAlarms = legit.filter { engine.scan(ScanInput(it.text)).level == VerdictLevel.LIKELY_SCAM }
        val legitSuspicious = legit.filter { engine.scan(ScanInput(it.text)).level == VerdictLevel.SUSPICIOUS }

        val recall = (scams.size - missed.size).toDouble() / scams.size
        val falseAlarmRate = falseAlarms.size.toDouble() / legit.size

        println("=== Estanna rules eval (${samples.size} samples: ${scams.size} scam / ${legit.size} legit) ===")
        println("Scams caught:      ${scams.size - missed.size}/${scams.size}  (${pct(recall)})")
        println("False alarms:      ${falseAlarms.size}/${legit.size}  (${pct(falseAlarmRate)})")
        println("Legit marked suspicious: ${legitSuspicious.size}/${legit.size}")
        missed.forEach { println("  MISSED  ${it.id} [${it.category}] ${it.text.take(70)}") }
        falseAlarms.forEach { println("  FALSE!  ${it.id} ${it.text.take(70)}") }
        legitSuspicious.forEach { println("  SUSP.   ${it.id} ${it.text.take(70)}") }

        // Regression gates — raise these as the engine improves.
        assertTrue(recall >= 0.80, "recall dropped to ${pct(recall)}")
        assertTrue(falseAlarmRate <= 0.10, "false alarms rose to ${pct(falseAlarmRate)}")
    }

    private fun pct(d: Double) = "${(d * 1000).toInt() / 10.0}%"
}
