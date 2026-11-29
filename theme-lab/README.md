# Zero Theme Lab
Independent Android project on feature/zero-theme-lab. The production app remains unchanged and is not included in this Gradle build.

Build from repository root: `./gradlew -p theme-lab :app:assembleDebug` (JDK 17, Android SDK 35).
APK: theme-lab/app/build/outputs/apk/debug/app-debug.apk.
Application ID com.zero.themelab; can coexist with com.zerokeyboard.ime. Debug signed, no production signing keys. No native build, external runtime dependencies, dictionaries, microphone, IME, or network permission.

v0.1: six procedural themes; Arabic/English visual layouts; number row; configurable opacity/radius/gap/gleam/height; key popup, gesture trail, persisted settings. Preview is not a functional keyboard and uses approximate geometry. Glass is simulated with gradients, not actual behind-window refraction. No claim of Gboard parity or measured 120 Hz.

Integration: port immutable ThemeSpec tokens and replace prototype key geometry with production IME key bounds and states. Keep LabActivity out of production. Do not merge without owner approval. Next gates: exact tablet/phone geometry, landscape/split layouts, real renderer adapter, text contrast, theme file import/export, toolbar and voice/clipboard UI, animations and real-device frame-time validation.
