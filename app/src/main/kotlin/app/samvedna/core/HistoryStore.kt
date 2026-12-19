package app.samvedna.core

import java.io.File
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.util.Locale

/** Results in one CSV file, oldest first, so they can be opened in any spreadsheet app. */
class HistoryStore(private val file: File) {
    fun all(): List<TestResult> = if (file.exists()) file.readLines().mapNotNull(::parse) else emptyList()

    fun add(result: TestResult) {
        val line = line(result, advise(result, all()))
        when {
            !file.exists() -> file.writeText(HEADER + "\n")
            // A line cut short by a crash must not swallow the next one.
            !file.readText().endsWith("\n") -> file.appendText("\n")
        }
        file.appendText(line + "\n")
    }

    /** A copy to hand to other apps. Excel needs the mark at the start to read names in Indian languages. */
    fun copyForSpreadsheet(target: File) = target.writeText("\uFEFF" + file.readText())

    fun clear() {
        file.delete()
    }

    private companion object {
        const val HEADER = "time,person,place,frequency_hz,finish,threshold_db,uncertainty_db,strongest_pulse_m_s2," +
            "real_rounds,silent_rounds,false_answers,repeated_rounds,seconds,symptoms," +
            "threshold_m_s2,quality,advice,reason"

        /** The last four columns are for readers. The app works them out again when it needs them. */
        fun line(r: TestResult, advice: Advice): String = listOf(
            OffsetDateTime.ofInstant(Instant.ofEpochMilli(r.timeMs), ZoneId.systemDefault()),
            r.person.replace(Regex("[,\"=+@\\r\\n\\t]+"), " ").trim(),
            r.site, r.frequencyHz, r.finish, number(r.thresholdDb), number(r.spreadDb), number(r.strongest),
            r.realRounds, r.silentRounds, r.falseAnswers, r.repeats, r.seconds, r.symptoms,
            number(r.thresholdVibration), r.quality.score, advice.outcome, advice.reason,
        ).joinToString(",")

        fun number(value: Double?): String = if (value == null) "" else String.format(Locale.ROOT, "%.4f", value)

        /** Returns null for the header and for damaged lines. */
        fun parse(line: String): TestResult? = runCatching {
            val f = line.split(",")
            TestResult(
                timeMs = OffsetDateTime.parse(f[0]).toInstant().toEpochMilli(),
                person = f[1],
                site = Site.valueOf(f[2]),
                frequencyHz = f[3].toInt(),
                finish = Finish.valueOf(f[4]),
                thresholdDb = f[5].toDouble(),
                spreadDb = f[6].toDouble(),
                strongest = f[7].ifEmpty { null }?.toDouble(),
                realRounds = f[8].toInt(),
                silentRounds = f[9].toInt(),
                falseAnswers = f[10].toInt(),
                repeats = f[11].toInt(),
                seconds = f[12].toInt(),
                symptoms = f[13].toBooleanStrict(),
            )
        }.getOrNull()
    }
}
