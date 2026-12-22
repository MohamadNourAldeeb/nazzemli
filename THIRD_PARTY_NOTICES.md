# Third-party notices / رخص الأطراف الثالثة

The source code of Nazzemli is under the MIT License (see `LICENSE`). These files are not:

| What | Where | License |
|---|---|---|
| Cairo font | `android/app/src/main/res/font/cairo.ttf`, `desktop/src/main/resources/font/cairo.ttf` | SIL Open Font License 1.1, see `licenses/Cairo-OFL.txt` |
| Recorded voice clips (Arabic phrases) | `android/app/src/main/res/raw/*.ogg` | Generated with ElevenLabs. Not covered by the MIT License. You may use them only inside builds of Nazzemli. For other uses, generate your own clips. |

Libraries pulled by Gradle (not stored in this repository), each under its own license:

- AndroidX, Jetpack Compose, Room, WorkManager, CameraX, Glance: Apache 2.0
- Kotlin, kotlinx.coroutines, kotlinx.serialization, Compose Multiplatform: Apache 2.0
- ZXing: Apache 2.0
- Coil: Apache 2.0
- sqlite-jdbc: Apache 2.0
- JNA: Apache 2.0 / LGPL 2.1 (dual)
- Google ML Kit Barcode Scanning and Google Play services Auth: Google APIs Terms of Service (closed source)
