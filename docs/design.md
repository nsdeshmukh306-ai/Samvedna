# Samvedna prototype: design

Round 2, iQOO Builders Cup 2026 (HealthTech). Written 19 December 2026. Due 20 December, 23:59 IST.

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

1. **Phone check.** Shows whether this phone can control vibration strength and frequency, how strong it is near 80 Hz, how fast the motion sensor samples, and the vibration it measures at each strength.
2. **Test, fingertip or foot.** The app picks each next strength. The person taps, or says "haan", when they feel it. About 1 round in 3 is silent. The motion sensor records every pulse: a round where the phone moved, or where the pulse did not arrive, is repeated.
3. **Result.** The threshold, how certain it is, a quality score, and one next step.
4. **History.** Results stay on the phone. Each new result is compared with earlier ones for the same place on the body.
5. **Languages and voice.** English, Hindi and Marathi, with spoken guidance. A spoken answer counts as any word said just after a pulse. Audio is never saved or sent.

If time allows: a PDF report to share.

## Decisions made while designing

These are the builder's calls. Any of them can change.

**Test**

- Strength is the motor level (1 to 255) written in decibels relative to the strongest level.
- Every test starts with an even guess across the range. It never starts from the person's usual result, because that would hide a real change.
- After each answer the app updates its belief about the threshold, then picks the strength that will teach it the most (Bayesian staircase, minimum expected entropy).
- The test ends when the estimate is certain to within 2 dB (after at least 12 real rounds). It also ends when the app is 95% sure the person cannot feel even the strongest pulse, or can feel even the weakest (after at least 6 real rounds). It always stops after 30 real rounds.
- Silent rounds: one at a random position in every group of three. A simulation showed that one in five leaves only about three silent rounds in a test, too few to tell guessing from a slip. One in three gives about six, and a test still takes about a minute.
- In the foot test the foot covers the screen, so touch answers are switched off. The person answers by voice, or with the volume keys. A cheap Bluetooth camera remote works too, because it sends the volume key.
- Each pulse comes after a random wait of 0.8 to 2 seconds, so answers cannot be timed. The screen and the voice guide look and sound the same whether or not a pulse plays.

**Signal check**

- The motion sensor runs at its fastest rate. Each round compares the pulse with the quiet moment just before it.
- If the phone moved, the round is thrown out and repeated. If a stray vibration, such as a notification, lands in a silent round, that round is thrown out too.
- The threshold is also reported in measured vibration (m/s²). That accounts for foot pressure and soft surfaces, which change how strongly the phone really shakes.

**Result**

- Quality is a score out of 100 built from three things: false answers in silent rounds, how certain the estimate is, and how many rounds were repeated. Two or more false answers, in more than a quarter of the silent rounds, count as guessing. Poor quality gives "Repeat".
- "Check" appears when the person reports pain, burning, tingling or numbness; when they cannot feel the strongest pulse; or when the threshold has risen by 6 dB or more (twice the strength) above their usual result, beyond the test's own uncertainty.
- "Steady" needs at least two earlier good results to compare with. Until then the app says the result is saved as a starting point.
- These cut-offs are prototype rules. They have not been clinically validated.

**Storage and privacy**

- One text file in the app's private storage. Phones that launched with Android 10 or later encrypt this storage.
- No internet permission.

## Still open

- Niraj's phone model and Android version. The app runs on Android 8 or later. Frequency control appears only on phones that support it.
