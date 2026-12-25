# Pagade

An offline Android game of the traditional Indian cross-board race game. No ads, no accounts, no permissions, no internet access.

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

    python3 build.py

Needs a JDK and the Android SDK (platform 35, build-tools 35.0.0). It runs the tests and writes `Pagade.apk`.
The signing key is created in `~/.android/pagade-signing`. Keep it: updates must be signed with the same key. Never share it.

## Code

- `Rules`, `Engine`, `Bot`: the games, without Android code, tested by `test/EngineTest.java`
- `BoardView`, `ThrowView`, `GameScreen`: board, dice tray and turns
- `MainActivity`: all other screens
- `assets/lang`: one line per text, in the order of `keys.txt`, checked by `test/check_lang.py`
- `assets/fonts`: Baloo 2 family, SIL Open Font License (`OFL.txt`)

## Credits

Developed by [Sqube Groups](https://github.com/Sqube-Groups).

Contributor: Shreenidhi H D ([@ShreenidhiHD](https://github.com/ShreenidhiHD))
