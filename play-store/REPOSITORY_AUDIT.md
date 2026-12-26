# Pagade: repository audit

26 December 2026

| Item | Before | Now |
|---|---|---|
| Application ID | app.pagade.offline | com.sqube.pagade (your decision) |
| Version | 1.1 (2) | 1.2 (3) |
| Minimum / target / compile SDK | 26 / 35 / 35 | 26 / 36 / 36 |
| Language | Java 17 | Java 17 |
| Build | own Python script | Android Gradle Plugin 8.13.2, Gradle 8.14.3 |
| Release signing | own key | same key, 3072-bit RSA |
| Shrinking (R8) | off | on |

- **Features:** Four games, computer players, 2 to 4 people on one phone, teams, 11 languages, saved game
- **Background work:** None of its own. The Billing Library brings a small job for its technical logs.
- **Storage:** App-private settings, player names and the saved game. Excluded from backup.
- **Sign-in, server of our own, ads, analytics:** none
- **Libraries:** Google Billing 9.2.1. No other libraries.

## Permissions

| Permission | Why |
|---|---|
| BILLING | optional support page |
| INTERNET, ACCESS_NETWORK_STATE | added by Google's Billing Library; the game itself never uses them |

## Online services

| Service | For | What it receives |
|---|---|---|
| Google Play Billing | optional support page | payment, handled by Google; its technical logs go to Google |

## Problems found and fixed

| Problem | Severity | Fix |
|---|---|---|
| On Android 16 the Back button would have closed the game from every page | High | Back handling for Android 13 and later |
| Targeted Android 15 | High | Targets Android 16 (API 36) |
| Its own build script could not make an app bundle or include Google Billing | High | Gradle build around the same source folders; the old script is replaced by release.py |
| Code was not shrunk or checked by lint | Low | R8 and lint are on |
| No privacy text in the app | High | In Settings |
| README said "no permissions" and "no purchases" | Medium | Corrected |

## Left as it is

- People who have the old app keep it as a separate app, because the ID changed. Their saved data does not move over.
- The screen stays upright. Google allows this for games on large screens.
