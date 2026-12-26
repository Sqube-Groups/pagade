# Pagade: repository audit

26 December 2026

| Item | Before | Now |
|---|---|---|
| Application ID | app.pagade.offline | com.sqube.pagade (your decision) |
| Version | 1.1 (2) | 1.2.1 (4) |
| Minimum / target / compile SDK | 26 / 35 / 35 | 26 / 36 / 36 |
| Language | Java 17 | Java 17 |
| Build | own Python script | Android Gradle Plugin 8.13.2, Gradle 8.14.3 |
| Release signing | own key | same key, 3072-bit RSA |
| Shrinking (R8) | off | on |

- **Features:** Four games, computer players, 2 to 4 people on one phone, teams, 11 languages, saved game
- **Background work:** None
- **Storage:** App-private settings, player names and the saved game. Excluded from backup.
- **Sign-in, server of our own, ads, analytics:** none
- **Libraries:** none

## Permissions

| Permission | Why |
|---|---|
| None | the game asks for nothing |

## Online services

| Service | For | What it receives |
|---|---|---|
| None | - | the game has no internet permission |

## Problems found and fixed

| Problem | Severity | Fix |
|---|---|---|
| On Android 16 the Back button would have closed the game from every page | High | Back handling for Android 13 and later |
| Targeted Android 15 | High | Targets Android 16 (API 36) |
| Its own build script could not make an app bundle | High | Gradle build around the same source folders; the old script is replaced by release.py |
| Code was not shrunk or checked by lint | Low | R8 and lint are on |
| No privacy text in the app | High | In Settings |

## Left as it is

- People who have the old app keep it as a separate app, because the ID changed. Their saved data does not move over.
- The screen stays upright. Google allows this for games on large screens.
