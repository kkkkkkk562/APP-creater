# KotlinDroid

KotlinDroid is an offline Android and game IDE built with Kotlin and Jetpack Compose (`com.example`). It includes a multi-language code editor, project explorer, visual layout preview, 3D voxel studio, DEX/Smali inspector, local version control UI, manifest editor, offline library/module manager, and APK packaging tools.

## Requirements

- Android Studio / JDK 11+
- Android SDK (compileSdk 36, minSdk 24)

## Running Tests

Standard unit and Robolectric tests run with:

```bash
./gradlew :app:testDebugUnitTest
```

### Host SDK Requirement for `RealApkCompilerTest`

Every test in `RealApkCompilerTest` calls `RealApkBuilder.buildApk(context = null, ...)`, which requires a host Android SDK containing:

- `aapt2`
- `build-tools/*/lib/d8.jar`
- `platforms/*/android.jar`

When running locally, set `sdk.dir` in your project's `local.properties` file (or configure `ANDROID_SDK_ROOT` / `ANDROID_HOME` in your environment):

```properties
sdk.dir=/path/to/your/Android/Sdk
```

If no host Android SDK is detected, `RealApkCompilerTest` skips its tests via `Assume.assumeTrue(RealApkBuilder.resolveHostAndroidSdkRoot() != null)` instead of failing.

## Native Bridge

`NativeBridge` attempts to load the optional native libraries `native-lib` (C++) and `rust_engine` (Rust) via `System.loadLibrary(...)` and reports the real load status. When unavailable, `raycastVoxel` uses its Kotlin fallback implementation.
