# Forge Charts for Android

This app is the mobile view of [Forge Charts](https://forgechart.ir/charts/), packaged as its own project so it stays separate from the web repository.

The phone opens `https://forgechart.ir/charts/` full screen. That page is the mobile web app: the symbol bar, the chart, the drawing rail, and the bottom tabs. Sign-in is the same account as the site.

## Download

https://github.com/radiarkazemi/forge-charts-android/raw/main/dist/Forge.apk

Allow installs from unknown sources, then open the file.

## Build

Java 17 and Android SDK 35.

```bash
echo "sdk.dir=$ANDROID_HOME" > local.properties
./gradlew :app:assembleDebug
```

The debug APK is `app/build/outputs/apk/debug/app-debug.apk`.
