# Samvedna Prototype Implementation Plan

> This is the plan as it was written before the build. Some names and rules changed along the way. [design.md](design.md) describes what was built.

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A native Android app that finds the weakest vibration a person can feel, checks every pulse with the phone's own motion sensor, and gives one clear next step, offline.

**Architecture:** Pure Kotlin logic (`core/`) decides every round, checks the sensor data and judges the result, so all of it runs in ordinary unit tests. Thin device classes (`device/`) play pulses, read the motion sensor, listen for a voice and speak. Compose screens (`ui/`) show one step at a time.

**Tech Stack:** Kotlin 2.2.21, Jetpack Compose (BOM 2025.10.01), AGP 8.13.2, Gradle 8.14.3, JDK 17, JUnit 4. compileSdk and targetSdk 36, minSdk 26.

**Spec:** [docs/design.md](design.md)

## Global Constraints

- Package `app.samvedna`. No INTERNET permission, ever.
- The screen and voice look and sound identical in silent and real rounds.
- Never show a threshold number when the person cannot feel the strongest pulse.
- "Steady" needs at least two earlier reliable results at the same place on the body and the same vibration frequency.
- User text lives in `res/values`, `values-hi`, `values-mr`. Body text at least 18sp; main buttons at least 64dp tall.
- Every result screen says the app does not diagnose and that regular foot checks are still needed.
- Test settings: strength in dB relative to motor level 255; grid -60 to +12 dB in 0.5 dB steps; logistic slope 2.0 dB; assumed guess rate 0.10 and slip rate 0.05; stop at spread ≤ 2.0 dB after ≥ 12 real rounds; range stops at 95% after ≥ 6 real rounds; max 30 real rounds; silent rounds 1 in 3; pulse 500 ms after a random 800 to 2000 ms wait; answers accepted until 1500 ms after the pulse.

## Review Focus

1. The phone moves or the foot lifts mid-round: the round is repeated, never counted as "not felt". (Task 4)
2. A notification buzzes during a silent round: the round is thrown out, never counted as a false answer. (Task 4)
3. Someone answers yes to everything: the result is "Repeat", never a low threshold. (Tasks 2, 4)
4. Someone feels nothing at all: "above the phone's range" and "Check", with no number. (Tasks 2, 4)
5. Earlier results from the other foot, or from a different vibration frequency, are never used as the baseline. (Task 4)

---

### Task 1: App that builds

**Files:** Create `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `.gitignore`, `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`, `res/values/{strings,colors,themes}.xml`, launcher icon, `ui/Theme.kt`, `MainActivity.kt`; generate the Gradle wrapper.

- [ ] Write the Gradle files and a MainActivity showing the app name.
- [ ] Run `gradlew :app:assembleDebug`. Expected: BUILD SUCCESSFUL and `app/build/outputs/apk/debug/app-debug.apk` exists.

### Task 2: Adaptive test (`core/Strength.kt`, `core/Staircase.kt`, `core/SilentSchedule.kt`)

**Interfaces — Produces:**
- `object Strength { const val STRONGEST = 255; val LEVELS: List<Int>; fun toDb(level: Int): Double; fun toFraction(db: Double): Double }`
- `enum class Finish { RESOLVED, ABOVE_RANGE, BELOW_RANGE, ROUND_LIMIT, MOVEMENT }`
- `class Staircase { val realRounds: Int; val estimateDb: Double; val spreadDb: Double; val aboveRange: Double; val belowRange: Double; fun nextLevel(): Int; fun answer(level: Int, felt: Boolean); fun finish(): Finish? }`
- `class SilentSchedule(random: Random) { fun nextIsSilent(): Boolean }`

**Tests (`StrengthTest`, `StaircaseTest`, `SilentScheduleTest`, `SimulatedPersonTest`):**
- `toDb(255) == 0.0`; `toDb(128) ≈ -5.99 ± 0.01`; LEVELS starts at 1, ends at 255, neighbours ≥ 1 dB apart (255 may be closer).
- New staircase: estimate -24.0 ± 0.1, spread > 20.
- Never felt: `ABOVE_RANGE` after ≥ 6 and ≤ 30 real rounds. Always felt: `BELOW_RANGE` within 30.
- Every block of three has exactly one silent round, and its position varies.
- 200 simulated people per case (thresholds -45 to -5 dB, slopes 1.2, 2.0, 3.5 dB, 5% guesses, 2% slips): |median error| ≤ 1.0 dB; 90% of errors ≤ 5.0 dB; median rounds including silent ≤ 24. Threshold +20 dB: ≥ 98% `ABOVE_RANGE`.

### Task 3: Signal check (`core/Signal.kt`)

**Interfaces — Produces:**
- `class Samples(val timesNs: LongArray, val x: FloatArray, val y: FloatArray, val z: FloatArray)`
- `enum class SignalVerdict { OK, MOVED, STRAY_VIBRATION, WEAK }`
- `data class SignalCheck(val verdict: SignalVerdict, val vibration: Double, val noise: Double, val shift: Double)` (m/s²)
- `fun checkRound(samples: Samples, pulseStartNs: Long, pulseEndNs: Long, pulsePlayed: Boolean, expected: Double?): SignalCheck`
- `fun dominantFrequencyHz(samples: Samples, fromNs: Long, toNs: Long): Double?`
- `fun calibrationGain(measured: List<Pair<Int, Double>>): Double?` (level to m/s² at full strength)

**Tests (synthetic data: gravity plus 0.02 m/s² noise, 500 Hz):**
- 80 Hz pulse of 0.71 m/s² rms: OK, vibration within 10%, dominant frequency 80 ± 3 Hz.
- 170 Hz pulse sampled at 200 Hz: vibration > 0.3 m/s² (aliased but detected).
- 1.0 m/s² tilt during the round: MOVED. 3 Hz, 0.6 m/s² sway before the pulse: MOVED.
- Buzz during a silent round: STRAY_VIBRATION. Quiet silent round: OK, vibration < 0.05.
- Expected 2.0 m/s², measured 0.2: WEAK.

### Task 4: Session, quality, outcome, history (`core/TestSession.kt`, `core/Quality.kt`, `core/Outcome.kt`, `core/History.kt`)

**Interfaces — Produces:**
- `enum class Site { RIGHT_FINGER, LEFT_FINGER, RIGHT_FOOT, LEFT_FOOT }`
- `class RoundPlan(val silent: Boolean, val level: Int)`
- `class TestSession(random: Random) { val rounds: List<RoundRecord>; fun next(): RoundPlan; fun record(plan: RoundPlan, felt: Boolean, check: SignalCheck?); val finish: Finish?; fun result(timeMs: Long, site: Site, frequencyHz: Int, gain: Double?, symptoms: Boolean, earlier: List<TestResult>): TestResult }`
- `data class Quality(val score: Int, val issues: Set<QualityIssue>)`, `enum class QualityIssue { GUESSING, UNCERTAIN, MOVEMENT }`
- `enum class Outcome { STEADY, CHECK, REPEAT, BASELINE }`, `enum class Reason { SYMPTOMS, QUALITY, ABOVE_RANGE, ROSE, NO_BASELINE, WITHIN_USUAL }`
- `data class TestResult(...)` with `toLine()` / `parseLine()`; `class HistoryStore(file: File) { fun all(); fun add(result) }`

**Tests:**
- A MOVED round is offered again unchanged and does not move the estimate. (Review Focus 1)
- A STRAY_VIBRATION silent round is not a false answer. (Review Focus 2)
- More than 10 repeats: finish MOVEMENT, outcome REPEAT.
- 2 of 6 false answers: GUESSING, not reliable. 1 of 6: reliable. Always-yes session: REPEAT. (Review Focus 3)
- Never-felt session: CHECK, ABOVE_RANGE, and the result text carries no number. (Review Focus 4)
- Symptoms: CHECK even when quality is poor.
- First two reliable results: BASELINE. Usual -20 dB, now -18: STEADY. Now -12 (spread 1.5): CHECK, ROSE. Now -14 with spreads of 3.5: STEADY (inside the uncertainty).
- Baseline ignores the other foot, another frequency and unreliable results. (Review Focus 5)
- A result survives a round trip through its line; a damaged line is skipped, the rest kept.

### Task 5: Motor, motion sensor, phone check screen (`device/Motor.kt`, `device/MotionSensor.kt`, `ui/CheckScreen.kt`)

- `Motor.info` (strength control, frequency control, range, output near 80 Hz, resonant frequency); `Motor.pulse(level, durationMs, frequencyHz: Int?)`.
- `MotionSensor.start()/stop()`, `samples(fromNs, toNs)`, `measuredRateHz`. Fastest rate, `HIGH_SAMPLING_RATE_SENSORS`.
- Screen: capabilities in plain words, and a strength sweep (10 to 100%) drawn as measured vibration against setting.
- [ ] Verify on a phone: the sweep chart rises with strength; the dominant frequency is shown.

### Task 6: Test flow (`device/Answers.kt`, `test/TestRunner.kt`, `ui/SetupScreen.kt`, `ui/TestScreen.kt`, `ui/ResultScreen.kt`)

- Setup: place on the body, symptom questions, broken-skin stop. Calibration: three pulses. Rounds as in the constraints. Result: outcome, threshold with its uncertainty, quality breakdown, round chart.
- Finger test: tap anywhere or a volume key. Foot test: touch off, voice or volume key.
- [ ] Verify on a phone: a finger test finishes in under 2 minutes; tapping on every round gives "Repeat"; never tapping gives "above the phone's range".

### Task 7: History and export (`ui/HistoryScreen.kt`)

- Results by place on the body, newest first, with the trend against the usual result. Export as a spreadsheet file through the share sheet.

### Task 8: Languages, spoken guidance, voice answers (`values-hi`, `values-mr`, `device/Guide.kt`, `device/VoiceAnswer.kt`)

- Language choice on first start. Spoken guidance before and after the test, never during rounds. Voice answer: sound in the speech band, at least 120 ms long, starting after the pulse has ended. Without microphone permission the app says so and keeps tap and volume-key answers.
- [ ] Verify on a phone: "haan" in each language answers a round; silent rounds stay quiet.

### Task 9: Release

- Signed release APK, README with screenshots and honest limits, public GitHub repo with the APK as a release (with Niraj's go-ahead), demo-video script, team-video script, new deck slides.
