# Screenshot and configuration preview coverage

## Automated local previews

`app/src/test/java/com/pulsenews/reader/ui/ConfigurationPreviewTest.kt` runs the real activities
under Robolectric across:

- compact phone (`w320dp-h640dp`)
- default phone (`w412dp-h915dp`)
- tablet (`w800dp-h1280dp`)
- RTL locale (`ar-ldrtl`)
- night mode (`night`)
- pure-black OLED theme
- high text scale (`fontScale = 2.0`)

Run them with the normal unit-test command:

```sh
./gradlew :app:testDebugUnitTest
```

`AppThemeTest` additionally verifies night-mode mapping and OLED preference application.

## Device screenshot capture helper

`app/src/androidTest/java/com/pulsenews/reader/test/ScreenshotCaptureTest.kt` can capture PNGs
from a connected device/emulator when explicitly enabled. It is skipped on normal instrumentation
runs so CI never depends on a device or external storage:

```sh
adb shell pm grant com.pulsenews.reader.debug android.permission.WRITE_EXTERNAL_STORAGE 2>/dev/null || true
./gradlew :app:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.pulsenews.reader.test.ScreenshotCaptureTest \
  -Pandroid.testInstrumentationRunnerArguments.captureScreenshots=true
adb pull /sdcard/Android/data/com.pulsenews.reader.debug/files/screenshots ./captures
```

Captured files are named `01-main-feed.png`, `02-reader.png`, `03-sources.png`, and
`04-settings.png`. Review them on-device and choose the best 4–6 portrait shots for the Play
listing; screenshots are intentionally not committed because Play requires real-device captures.
