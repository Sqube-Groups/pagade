# Pagade

An offline Android game of the traditional Indian cross-board race game. No ads, no accounts, and it works offline. Optional support payments go through Google Play. They unlock nothing except a small star on the home page.

## Install

Download the APK from [Releases](https://github.com/Sqube-Groups/pagade/releases/latest), open it on an Android 8.0 or newer phone, and allow installing from that source when asked.

## Games

| Game | Board | Thrown with |
| --- | --- | --- |
| Mysuru Pagade | cloth cross | two stick dice (1, 3, 4, 6) |
| Saada Aata | cloth cross with crossed safe squares | two stick dice |
| Pachisi | cloth cross with crossed safe squares | six cowries |
| Chowka Bara | 5×5 squares | four cowries |

Each can be played by 2, 3 or 4 players or in teams of two, against the computer or by passing the phone.

Languages: Kannada, English, Hindi, Telugu, Tamil, Malayalam, Marathi, Gujarati, Bengali, Punjabi, Odia.
The translations have not been reviewed by native speakers.

## Rules chosen where traditions differ

- The crossed safe squares follow the Pachisi layout.
- A pawn that may not go home yet, because its player has not cut anyone, goes round again.
- A player must move when a move is possible.
- Chowka Bara pawns start on their home square.
- In Saada Aata, rivals may share a safe square.
- Two partner pawns on one square defend it like a pair.

## Build

    ./gradlew assembleDebug

Needs JDK 17, Python 3 and the Android SDK (platform 36, build-tools 36.0.0). `python3 release.py` runs the tests and checks, then writes the signed bundle for Google Play and an APK to `play-store/artifacts`. It never uploads anything.

The signing key and its password stay outside the project, in `~/.android/pagade-signing`. Back them up and never share them: updates need the same key.

## Code

- `Rules`, `Engine`, `Bot`: the games, without Android code, tested by `test/EngineTest.java`
- `BoardView`, `ThrowView`, `GameScreen`: board, dice tray and turns
- `Support`, `SupportScreen`: optional support payment through Google Play
- `MainActivity`: all other screens
- `assets/lang`: one line per text, in the order of `keys.txt`, checked by `test/check_lang.py`
- `assets/fonts`: Baloo 2 family, SIL Open Font License (`OFL.txt`)

## Credits

Developed by [Sqube Groups](https://github.com/Sqube-Groups).

Contributor: Shreenidhi H D ([@ShreenidhiHD](https://github.com/ShreenidhiHD))
