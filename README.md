# Samvedna (संवेदना)

Samvedna turns an Android phone's vibration motor into a test of feeling, so that people can notice fading sensation in their feet or fingers and get checked early. Its first users are adults with diabetes.

It finds the weakest vibration a person can feel, checks with the motion sensor that the phone really delivered it, and compares the result with the same person's earlier results. It needs one phone: no attachment, no account and no internet.

**Samvedna detects reduced vibration sensation. It does not diagnose the cause.** This is a prototype for the iQOO Builders Cup, India Edition 2026 (HealthTech). It has not been tested in patients.

| Home, in Hindi | Get ready | During a test | A result | Past results |
|---|---|---|---|---|
| ![Home screen in Hindi](docs/images/home-hindi.png) | ![How to place the phone and finger](docs/images/get-ready.png) | ![The circle for the tested finger and the answer button](docs/images/testing.png) | ![A result that advises a check](docs/images/result.png) | ![The trend over several tests](docs/images/history.png) |

*These are screens of the app on a virtual Android 16 phone. A robot gave the answers.*

## Try it

You need a phone with Android 8.0 or later that can control how strongly it vibrates. The app tells you if yours cannot.

1. Open https://samvedna-app.netlify.app on the phone, download the app and install it. Android asks you to allow installs from your browser.
2. Lay the phone on a folded cloth on a table. Open **Check this phone** and tap **Measure**. This shows whether the motion sensor can see the motor.
3. Go back, tap **Start a test** and choose a finger.
4. Rest that fingertip on the circle. With the other hand, press the blue button each time you feel a buzz.

After two good tests of the same finger, the next one is compared with them.

For a foot, choose first how you will answer: by voice, or with the button of wired earphones or a camera remote. The voice then guides you, because the phone lies face down under the foot. If your phone has no Hindi or Marathi voice stored, the app says so, with a button that opens the list of voices to add.

## How a test works

1. **Calibrate.** Five pulses, from strong to weak, show how strongly this phone shakes on this surface.
2. **Ask.** Each round plays one pulse after a random wait. One round in three is silent, so guessing shows up.
3. **Measure.** The motion sensor records every round. If the phone moved, or the pulse did not arrive, the round is repeated.
4. **Adapt.** A Bayesian staircase picks the next strength: the one that will teach it the most about this person's limit. It stops when it is sure enough.
5. **Advise.** The person gets one next step.

| Result | When | What the app says |
|---|---|---|
| **Starting point** | There are fewer than two earlier good tests | "Saved. Test again on another day, so the app can compare." |
| **Steady** | The limit is close to the person's usual one | "No clear change. Continue your regular foot checks." |
| **Repeat** | The person answered silent rounds, the answers did not agree, or the phone kept moving | "Please try again on a firm surface." |
| **Check** | The person could not feel the strongest buzz, needed a buzz at least twice as strong as usual, or has pain, burning, tingling or numbness | "Please get your feet examined." |

When someone cannot feel the strongest buzz, the app says that the limit is above the phone's range. It does not invent a number.

The reasons behind these choices are in [docs/design.md](docs/design.md).

## What has been checked, and what has not

| | Status |
|---|---|
| Test logic | 79 unit tests pass. In 3,000 simulated tests with known limits, the median error was −0.2 to +0.5 dB, and 90% of errors were within 1.2 to 4.3 dB, depending on the case. These are simulated people, not real ones |
| Virtual phone | Whole finger and foot tests ran on Android 16, with a robot that answers only above a known strength. Its real limit and the app's result, in % of full strength: finger 10 and 9.6, 11 and 11, 15 and 15, 35 and 32; foot 20 and 21. Every kind of result came up as it should, and a robot that answers everything got "Repeat". In flight mode, the guide read a result aloud in Hindi and in Marathi, both with a stored Hindi voice. The virtual motion sensor cannot see the motor, and nobody spoke to the virtual microphone, so this did not test the signal check or voice answers |
| Real phones | Not tested yet |
| 80 Hz setting | The virtual phone plays it, and a robot with a limit of 10% was measured at 9.6%. Not tested on a real motor |
| People with diabetes | Not tested. That needs ethics approval and clinical supervision |

Known limits:

- A phone motor can be heard. In a quiet room, someone may hear a buzz that they cannot feel, and their result then looks better than it is.
- Results can be compared only for the same person on the same phone.
- The rules for "Steady" and "Check" are starting values. They have not been validated clinically.
- For voice answers, the app reacts to any voice. It does not recognise the word "haan".
- A normal result is not an all-clear. Some nerve damage does not change vibration sense.

## Safety and privacy

- Test sitting down, and never stand on the phone.
- Do not test on a wound or on broken skin.
- The app has no internet permission, and the spoken guide uses only voices that are stored on the phone. Results stay on the phone until the person shares or deletes them. Android does not back them up or copy them to a new phone.
- The microphone is used only when the person chooses voice answers. No sound is stored.

## Build it

You need JDK 17 and the Android SDK with platform 36.

```
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleRelease
```

The APK is written to `app/build/outputs/apk/release/app-release.apk`. It is signed with the debug key of the computer that built it, which is enough for testers but not for a store.

| Folder in `app/src/main/kotlin/app/samvedna` | What it holds |
|---|---|
| `core` | The test logic in plain Kotlin: staircase, signal check, advice and history |
| `run` | The order of events in one test, from placing the phone to the last round |
| `device` | Motor, motion sensor, microphone and voice guide |
| `ui` | The screens, in Jetpack Compose |

The app uses two typefaces by Ek Type: Gotu and Anek Devanagari. Both are free under the SIL Open Font License, and the texts of the licences are in [licenses](licenses). The Anek files are changed: they leave less room below the letters, so that words sit in the middle of a button.

## Evidence behind the idea

Other teams have tested vibration sense with phones. These are their results, measured on iPhones:

- Repeated fingertip tests agreed well in 10 healthy adults: ICC 0.924 (95% CI 0.802 to 0.979). [Adenekan et al., 2024](https://arxiv.org/abs/2401.14468)
- At 80 Hz, a phone separated reduced from normal vibration sense with an AUC of 0.86 (95% CI 0.75 to 0.97) in 68 people with diabetes or prediabetes. [Adenekan et al., preprint](https://pmc.ncbi.nlm.nih.gov/articles/PMC12934888/)
- In a hospital study in north India, 29.2% of 2,006 people with type 2 diabetes had nerve damage. [Bansal et al., 2014](https://doi.org/10.1111/jdi.12223)
