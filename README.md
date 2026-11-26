# ODialer — Moto G85 independent V4

Independent Android dialer, package `com.motog85.odialer`, version 4.0. Based on the supplied Kotlin/Compose source, not the ColorOS APK.

Changes: T9 (Latin alphabet), number search, separate contacts tab, centered call control, long-press zero for +, Android Telecom placeCall, sequential permission prompts, ACTION_DIAL handling, actual in-call icons, call-end screen dismissal, basic multiple-call tracking, theme color scheme, safe drawing insets.

Build: GitHub Actions workflow `build-v4.yml` or JDK 17, Gradle 8.11.1 and Android SDK 36. No original ColorOS library or Google license client is included in this project.

Limitations: source changes have not been Android-built or tested on a device. SMS, two-way recording, full multi-call handling, incoming call background/lockscreen reliability and actual wallpaper rendering are not implemented or validated. The Record button shows an explanation only. Keep the stock phone app available and test on a non-emergency call. CI debug signing keys can change between runners; a previously installed independent debug build may need to be uninstalled after backing up its app data. The ColorOS package is separate.
