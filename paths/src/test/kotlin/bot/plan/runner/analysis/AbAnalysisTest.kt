package bot.plan.runner.analysis

import bot.plan.runner.TrialSummary
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import org.junit.Test

class AbAnalysisTest {

    private fun trial(
        label: String,
        elapsedFrames: Int,
        experiment: String = "level7plan",
        start: String = "-1_-1",
        runId: String = "run1",
        result: String = "complete"
    ) = TrialSummary(
        date = "", label = label, runId = runId, config = "", gitSha = "", experiment = experiment,
        file = "", trial = 1, start = start, result = result, percent = 100, end = "0_1",
        elapsedFrames = elapsedFrames, totalFrames = 1000, heartsStart = 14.0, heartsEnd = 14.0,
        netHeartsLost = 0.0, damagedEvents = 1, damagedFrames = 1, bombsUsed = 0, rupees = 0,
        rawHits = 1, rawDamage = 1.0, rawHeal = 0.0, sword = "", ring = "", bombs = 0, boom = "",
        shield = false
    )

    private fun arm(label: String, from: Int, experiment: String = "level7plan") =
        (0 until 10).map { trial(label, from + it * 10, experiment) }

    private fun compare(rows: List<TrialSummary>) = AbAnalysis.compare("test", rows, "A", "B")

    private fun AbReport.experimentWarnings() = warnings.filter { it.startsWith("mixes experiments") }

    @Test
    fun `select keeps only the named experiment`() {
        val rows = arm("A", 1000) + arm("A", 500, "level2plan")
        AbAnalysis.select(rows, experiments = listOf("level2plan")).map { it.experiment }.distinct() shouldBe
                listOf("level2plan")
    }

    @Test
    fun `select with no filters keeps everything`() {
        val rows = arm("A", 1000) + arm("A", 500, "level2plan")
        AbAnalysis.select(rows) shouldBe rows
    }

    @Test
    fun `select applies room, experiment and excluded run together`() {
        val wanted = trial("A", 1, "room_8_62", "8_62")
        val rows = listOf(
            wanted,
            trial("A", 2, "room_8_62", "8_62", runId = "bad"),
            trial("A", 3, "room_8_94", "8_94"),
            trial("A", 4)
        )
        AbAnalysis.select(rows, listOf("8_62"), listOf("room_8_62"), listOf("bad")) shouldBe listOf(wanted)
    }

    @Test
    fun `elapsed frames are tested even when decision frames are equal`() {
        val comparisons = compare(arm("A", 2000) + arm("B", 1000)).comparisons
        val elapsed = comparisons.first { it.metric == Metric.speed }
        elapsed.medianA shouldBe 2045.0
        elapsed.medianB shouldBe 1045.0
        (elapsed.p < Metric.ALPHA) shouldBe true
        comparisons.first { it.metric.name == "totalFrames" }.p.isNaN() shouldBe true
    }

    @Test
    fun `speed interval is measured in frames and excludes deaths`() {
        val deaths = List(5) { trial("B", 10, result = "dead") }
        val speed = compare(arm("A", 2000) + arm("B", 1000) + deaths).speed
        (speed.low >= -1090 && speed.high <= -910) shouldBe true
    }

    @Test
    fun `mixing levels in an arm is warned about`() {
        val rows = arm("A", 1000) + arm("A", 500, "level2plan") + arm("B", 1000)
        compare(rows).experimentWarnings() shouldHaveSize 1
    }

    @Test
    fun `comparing different levels is warned about`() {
        compare(arm("A", 1000) + arm("B", 500, "level2plan")).experimentWarnings() shouldHaveSize 1
    }

    @Test
    fun `one level per comparison is not warned about`() {
        compare(arm("A", 1000) + arm("B", 1000)).experimentWarnings().shouldBeEmpty()
    }
}
