# Samvedna prototype: design

Round 2, iQOO Builders Cup 2026 (HealthTech). Written 19 December 2026, and updated the same day to match what was built.

## Why

Round 1 promised a phone that tests sensation with its own hardware: no attachment, no internet, and a check that each pulse was really delivered. The prototype has to make that true on a real Android phone. It succeeds if a judge can install the APK, finish a fingertip test in under two minutes, and see a result that says how sure it is.

## Goals

- Control vibration strength, and frequency where the phone allows it.
- Find the weakest vibration a person can feel, with an adaptive test.
- Check every pulse with the phone's own motion sensor.
- Catch guessing with silent rounds.
- Compare each result with the same person's earlier results.
- Work in English, Hindi and Marathi, with spoken guidance and a voice answer.

## Non-goals

- Diagnosing disease, or claiming clinical accuracy.
- An AI quality model (LiteRT). Quality checks are rules first, as the Round 1 deck planned.
- A Room database. The prototype keeps results in one text file inside the app's private storage.
- iPhone or web versions.

## Anti-goals

These would make the prototype a failure even if it ran:

- Making up a threshold for someone who cannot feel the strongest pulse.
- Any sight or sound that gives away whether a pulse played.
- Telling a first-time user they are "steady" when there is nothing to compare with.

## Constraints

- About 47 hours from start to deadline.
- The Android emulator has no vibration motor, so real tests happen on Niraj's phone.
- The test must work offline.

## Approaches considered

| Approach | Trade-off |
|---|---|
| **Native Android app: Kotlin, Jetpack Compose** (picked) | Full control of vibration strength (Android 8+) and frequency (Android 16+, if the motor supports it), motion sensor faster than 200 readings a second, microphone. Only runs on Android. |
| Web app | Works on any phone, but browsers can only switch the motor on and off, and read the motion sensor about 60 times a second. It cannot keep the Round 1 promise. |
| Flutter or React Native | The parts that matter most (vibration frequency, fast motion readings) would still need native Android code. An extra layer for no gain. |

Niraj gave the go-ahead for the native app on 19 December 2026.

## What it does

1. **Phone check.** Shows whether this phone can control vibration strength and play 80 Hz, how fast the motion sensor samples, and the vibration it measures at ten strengths.
2. **Test, fingertip or foot.** The app picks each next strength. The person taps, or says "haan", when they feel it. 1 round in 3 is silent. The motion sensor records every pulse: a round where the phone moved, or where the pulse did not arrive, is repeated.
3. **Result.** The threshold, how certain it is, a quality score, and one next step.
4. **History.** Results stay on the phone. Each new result is compared with earlier ones for the same place on the body.
5. **Languages and voice.** English, Hindi and Marathi, with spoken guidance. The guide uses only voices that are stored on the phone: an online voice would send the words to a server, and would be silent without internet. A spoken answer counts as any word said just after a pulse. Audio is never saved or sent.

If time allows: a PDF report to share.

## Decisions made while designing

These are the builder's calls. Any of them can change.

**Test**

- Strength is the vibration the motion sensor **measured**, in decibels relative to this phone's strongest pulse. Every test starts with five calibration pulses. Trusting the motor setting instead would distort results, because motors do not follow it evenly and some stall at low settings.
- Every test starts with an even guess across the range. It never starts from the person's usual result, because that would hide a real change.
- After each answer the app updates its belief about the threshold, then picks the strength that will teach it the most (Bayesian staircase, minimum expected entropy).
- The test ends when the estimate is certain to within 2 dB (after at least 12 real rounds). It also ends when the app is 95% sure the person cannot feel even the strongest pulse, or can feel even the weakest (after at least 6 real rounds). It always stops after 30 real rounds.
- Silent rounds: one at a random position in every group of three. A simulation showed that one in five leaves only about three silent rounds in a test, too few to tell guessing from a slip. One in three gives about six.
- Finger test: the phone lies on a folded cloth and the fingertip rests on a circle on the screen. The other hand presses a large button, so the answer never moves the tested finger. Lifting the finger repeats the round.
- Foot test: the phone lies face down on a folded cloth and the bare foot rests on its back, so no foot presses on the glass. The test starts by itself when the phone lies still. The person answers by voice, or with the button of wired earphones or a camera remote. Bluetooth earphones do not work: Android sends their buttons to the media player, not to the app.
- The person picks one way to answer. A foot test has no choice made in advance, because nobody can tap the screen under a foot.
- The app waits for one spoken "haan", or in a foot test for one press of the button, before it starts. An answer that cannot reach the phone would otherwise look like lost feeling. If no "haan" arrives, the app offers the button. The guide asks for each spoken answer when the buzz stops, because during a buzz the microphone also hears the motor.
- Each pulse comes after a random wait of 0.9 to 2.1 seconds, so answers cannot be timed. The screen and the voice guide look and sound the same whether or not a pulse plays.
- The test stops when the app leaves the screen.

**Signal check**

- The motion sensor runs at its fastest rate. Each round compares the pulse with the quiet moment just before it.
- The size of a vibration is its strongest single tone above 20 Hz (windowed Fourier transform on the sensor's own timestamps). That sees weaker pulses than an overall average does, and it ignores taps and slow movement.
- When pulses arrive weaker than they did at calibration, for example because a foot presses harder, the app raises the next strengths to match. It goes by the middle one of the last three differences, so that a single shake from outside changes nothing.
- If the phone moved, the round is thrown out and repeated. If a stray vibration, such as a notification, lands in a silent round, that round is thrown out too.
- The threshold is also reported in measured vibration (m/s²). That accounts for foot pressure and soft surfaces, which change how strongly the phone really shakes.

**Result**

- Quality is a score out of 100 built from three things: false answers in silent rounds, how certain the estimate is, and how many rounds were repeated. Two or more false answers, in more than a quarter of the silent rounds, count as guessing. Poor quality gives "Repeat".
- "Check" appears when the person reports pain, burning, tingling or numbness; when they cannot feel the strongest pulse; or when the threshold has risen by 6 dB or more (twice the strength) above their usual result, beyond the test's own uncertainty.
- "Steady" needs at least two earlier good results to compare with. Until then the app says the result is saved as a starting point.
- The usual result is the middle value of the person's **first** five good results, not their latest five. Otherwise a slow loss of feeling would quietly become the new normal.
- A result that has to be repeated shows no threshold, and it is left out of the trend chart.
- Every result carries a name or code, so two people who share a phone are never compared with each other.
- These cut-offs are prototype rules. They have not been clinically validated.

**Screens**

- Before a test, each screen asks for one thing, and the main button always stands at the bottom. In a foot test, "Stay seated. Never stand on the phone." stands at that button, so nobody starts without seeing it.
- During a test the screen is dark. It shows one line of text, the circle for the finger and the answer button.
- A result shows a sign, one word and the next step on a coloured top. The chart of all rounds and the measurements are folded under "Details", because most people need only the next step.
- The typefaces, Gotu and Anek Devanagari, have Latin and Devanagari letters, so all three languages look alike on every phone.

**Storage and privacy**

- One text file in the app's private storage. Phones that launched with Android 10 or later encrypt this storage.
- No internet permission.
- Android is told not to put the results in a backup or copy them to a new phone. Another phone has another motor, so old results would mislead there.
- "Delete all results" also deletes the copy that was made for sharing.

## Still open

- How the app behaves on a real phone. Everything so far was checked with unit tests, simulated people and an emulator.
- The 80 Hz setting on a real motor. It appears only on Android 16 or later, and only when the motor reports that it can play 80 Hz. So far only a virtual phone has played it.
