# Secret Hitler Android (unofficial) — development checkpoint 0.2.0

A noncommercial, native Kotlin/Jetpack Compose adaptation of the 5–10 player social deduction board game. This candidate adds offline solo and mixed human/AI play to shared-device pass-and-play, with independently executable rules and bot engines. No cloud, analytics, permissions, accounts or internet required by the app. This is source code, not a verified Android APK or a finished release.

## Build
Requires a trusted JDK 17, Gradle 8.9 and Android SDK platform 35. The candidate pins AGP 8.7.3, Kotlin 2.0.21, Compose BOM 2024.12.01; compatibility and dependency advisories have not been checked by a successful Android build. No Gradle wrapper binary is supplied. Run:

```sh
gradle --no-daemon :engine:verifyGame :engine:verifyBots :app:lintDebug :app:assembleDebug
```

The GitHub Actions workflow runs on pushes to main and build/** branches, or manual dispatch. It pins action commits, executes JVM simulations, Android unit-test task, lint and debug assembly; it checks APK ZIP integrity, package, permissions, signature and SHA-256 before uploading a debug artifact. Build logs upload separately even on failure. The workflow is prepared but has not yet executed on GitHub. Do not publish to an app store without creator approval. Debug APK only, not a signed release.

## Engine-only test (no Android SDK)
```sh
mkdir -p /tmp/sh-verify
kotlinc engine/src/main/kotlin/org/jmc/secrethitler/*.kt engine/src/test/kotlin/org/jmc/secrethitler/*.kt -include-runtime -d /tmp/sh-verify/checks.jar
java -cp /tmp/sh-verify/checks.jar org.jmc.secrethitler.GameChecksKt
java -cp /tmp/sh-verify/checks.jar org.jmc.secrethitler.BotChecksKt
```

See evidence/engine-tests.txt for the actual test run. Simulated random legal actions are coverage, not proof of all rule edge cases or bot intelligence. See evidence/bot-tests.txt for AI match simulations; simulated human turns are controlled by a test harness, not real Android users.

## Playing the draft
Choose 5–10 total seats and zero to N−1 AI players (default: four bots and one human). Select difficulty, enter distinct human names, deal roles, and pass the device to the named human at each private handoff. AI turns progress automatically except nomination, which pauses for table discussion. Human players discuss in person; bots present short scripted public comments before nominations. No communication during legislative sessions. Human-to-bot conversational input, persistent saves, and LAN are not implemented. The public history records votes and visible actions only. The engine decides wins and required executive powers. The match lives in RAM; process death loses it. Seat handoff depends on honest participants and is not authentication. The host device contains every secret.

## Credits and licensing
Secret Hitler was created by Mike Boxleiter, Tommy Maranges and Mac Schubert. Original game and rules: https://www.secrethitler.com/ . The original game is CC BY-NC-SA 4.0: https://creativecommons.org/licenses/by-nc-sa/4.0/ . This adaptation changes the physical components and manual administration into digital screens and a Kotlin state machine. No official affiliation. Original PDF artwork is used as design reference, not bundled. The adaptation is offered under the same terms, subject to rights holder approval where required. This is source-available, not OSI-defined open source. No commercial distribution. See LICENSE.md. A separately extracted generic engine may be considered for an OSI-approved license only after rights/scope review.
