# Pagade 1.2.1: test report

26 December 2026. Only what was really run is marked PASS or FAIL.

| Test | Result | Notes |
|---|---|---|
| Unit tests | PASS | all four games, computer players and saved game |
| Lint (code check) | PASS | release.py |
| Release bundle and APK build, signature, 16 KB alignment | PASS | release.py |
| Language check | PASS | 82 texts in 11 languages |
| Release APK opens and closes with Back | PASS | Android 16 emulator, 16 KB pages |
| Settings and privacy policy | PASS | Android 16 emulator, 16 KB pages |
| First start and language choice | PASS | Android 16 emulator, 16 KB pages |
| Start a game against the computer | PASS | Mysuru Pagade |
| Offline, 130% text, in Kannada, Malayalam and Tamil | PASS | settings |
| Translations read by native speakers | NOT RUN | recommended |
| Complete game by hand | NOT RUN | whole games are played in the unit tests |
| Real phone | NOT RUN | this version was not installed on a phone |
| Tablets, foldables, small phones | NOT RUN |  |
| Android 8 to 15 | NOT RUN | only Android 16 was used |
| Update from the older GitHub version | NOT APPLICABLE | the app ID and key are new, so both can be installed |

## Memory

43 MB (total PSS) on the home page, measured once with `dumpsys meminfo` on the emulator. Google measures its own figures on real phones, so treat this as a rough guide.

## Payments

Payments are left out of this version. The payment code is kept for later. With payments turned on, its 16 unit tests passed on 26 December 2026. No real payment was made.

## Still to do by people

- Play a full game against the computer at each level
- Play with 2, 3 and 4 people on one phone
- Leave in the middle, close the app and continue
- Press Back on every page
- Change every setting
- Take a phone call during a game
- Play in airplane mode
- Play each of the four games once
- Play 2 against 2
- Use the app in your own language and read every page

## Version 1.2.1

Only the credits line on the home screen changed. Unit tests, lint, the language check and the release checks were run again and passed. Updated from 1.2 to 1.2.1 on the emulator, then opened the home, new game and settings screens in English and the home screen in Kannada without errors.
