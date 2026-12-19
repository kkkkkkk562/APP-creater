package com.example.data.repository

import com.example.data.model.ModuleType
import com.example.data.model.ProjectModule

/**
 * 100% Offline Catalog of 120+ Kotlin, Java (.jar), Android (.aar), C++ NDK, and Rust Crate libraries.
 * Requires zero internet connectivity or paid APIs.
 */
object OfflineLibraryCatalog {

    private fun lib(
        id: String,
        name: String,
        type: ModuleType,
        version: String,
        format: String,
        sizeKb: Int,
        desc: String,
        enabledByDefault: Boolean = false
    ) = ProjectModule(
        id = id,
        name = name,
        type = type,
        version = version,
        description = desc,
        isPreinstalled = true,
        isEnabled = enabledByDefault,
        sourceFormat = format,
        sizeBytes = sizeKb.toLong() * 1024L
    )

    fun buildAllModules(): List<ProjectModule> = buildList {
        // =====================================================================
        // 1. ANDROID LIBRARIES (.aar) — 26 modules
        // =====================================================================
        add(lib("mod_androidx_core", "androidx.core:core-ktx:1.15.0", ModuleType.ANDROID_LIBRARY, "1.15.0", ".aar", 1420, "Android KTX extensions and backward-compatible APIs", true))
        add(lib("mod_compose_m3", "androidx.compose.material3:1.3.1", ModuleType.ANDROID_LIBRARY, "1.3.1", ".aar", 3850, "Material Design 3 components and design tokens for Jetpack Compose", true))
        add(lib("mod_navigation_compose", "androidx.navigation:navigation-compose:2.8.5", ModuleType.ANDROID_LIBRARY, "2.8.5", ".aar", 1920, "Type-safe navigation routes, backstack manager, and transitions", true))
        add(lib("mod_datastore_prefs", "androidx.datastore:datastore-preferences:1.1.2", ModuleType.ANDROID_LIBRARY, "1.1.2", ".aar", 850, "Jetpack DataStore reactive key-value storage with Flow", true))
        add(lib("mod_room_db", "androidx.room:room-runtime:2.7.0", ModuleType.ANDROID_LIBRARY, "2.7.0", ".aar", 2100, "SQLite object mapping library for offline persistence", true))
        add(lib("mod_voxel_engine", "voxel-engine-3d:1.2.0", ModuleType.VOXEL_3D_GAME, "1.2.0", ".aar", 4600, "3D Voxel game development engine with terrain & chunk mesher", true))
        add(lib("mod_game_engine_2d", "game-engine-2d:2.1.0", ModuleType.ANDROID_LIBRARY, "2.1.0", ".aar", 2450, "2D Sprite, physics & particle game engine with high-FPS loop", true))
        add(lib("mod_game_audio_synth", "game-audio-synth:1.0.4", ModuleType.ANDROID_LIBRARY, "1.0.4", ".aar", 720, "Low-latency SoundPool procedural audio & 8-bit chiptune synth", true))
        add(lib("mod_tilemap_engine", "tilemap-engine:1.4.0", ModuleType.ANDROID_LIBRARY, "1.4.0", ".aar", 1150, "Orthogonal & isometric 2D tilemap renderer with camera layers", true))
        add(lib("mod_virtual_joystick", "virtual-joystick:1.2.0", ModuleType.ANDROID_LIBRARY, "1.2.0", ".aar", 480, "Virtual touch analog joystick, D-Pad, and action gamepad controls", true))
        add(lib("mod_chart_engine_canvas", "chart-engine-canvas:1.5.0", ModuleType.ANDROID_LIBRARY, "1.5.0", ".aar", 1380, "Compose Canvas line, bar, pie, and sparkline chart visualizer", true))
        add(lib("mod_security_crypto", "security-crypto:1.1.0", ModuleType.ANDROID_LIBRARY, "1.1.0", ".aar", 640, "AES-256 GCM encrypted storage and offline security vault", true))
        add(lib("mod_image_filters", "image-filter-engine:1.3.0", ModuleType.ANDROID_LIBRARY, "1.3.0", ".aar", 890, "Offline bitmap pixel filter pipeline: blur, grayscale, contrast & crop", true))
        add(lib("mod_haptics_vibrator", "haptics-vibrator:1.0.2", ModuleType.ANDROID_LIBRARY, "1.0.2", ".aar", 290, "Custom haptic feedback vibration patterns and tactile clicks", true))
        add(lib("mod_pdf_builder", "pdf-document-builder:1.2.1", ModuleType.ANDROID_LIBRARY, "1.2.1", ".aar", 530, "Offline Android PdfDocument invoice, report & table generator", true))
        add(lib("mod_aar_lifecycle_vm", "androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.7", ModuleType.ANDROID_LIBRARY, "2.8.7", ".aar", 620, "Lifecycle-aware ViewModel scopes and StateFlow collectors"))
        add(lib("mod_aar_activity_compose", "androidx.activity:activity-compose:1.10.0", ModuleType.ANDROID_LIBRARY, "1.10.0", ".aar", 490, "Edge-to-edge ComponentActivity Compose host & BackHandler"))
        add(lib("mod_aar_workmanager", "androidx.work:work-runtime-ktx:2.10.0", ModuleType.ANDROID_LIBRARY, "2.10.0", ".aar", 1310, "Deferrable guaranteed offline background task scheduler"))
        add(lib("mod_aar_paging_compose", "androidx.paging:paging-compose:3.3.5", ModuleType.ANDROID_LIBRARY, "3.3.5", ".aar", 780, "Lazy incremental list pagination for large local datasets"))
        add(lib("mod_aar_camerax", "androidx.camera:camera-camera2:1.4.1", ModuleType.ANDROID_LIBRARY, "1.4.1", ".aar", 1980, "CameraX offline photo capture, preview & frame analyzer"))
        add(lib("mod_aar_media3", "androidx.media3:media3-exoplayer:1.5.1", ModuleType.ANDROID_LIBRARY, "1.5.1", ".aar", 3420, "Offline audio/video playback engine with custom codec pipeline"))
        add(lib("mod_aar_biometric", "androidx.biometric:biometric-ktx:1.2.0", ModuleType.ANDROID_LIBRARY, "1.2.0", ".aar", 410, "On-device fingerprint & face BiometricPrompt authenticator"))
        add(lib("mod_aar_sqlite", "androidx.sqlite:sqlite-ktx:2.4.0", ModuleType.ANDROID_LIBRARY, "2.4.0", ".aar", 360, "Low-level SupportSQLite database driver and transaction helpers"))
        add(lib("mod_aar_window", "androidx.window:window:1.3.0", ModuleType.ANDROID_LIBRARY, "1.3.0", ".aar", 590, "Foldable hinge posture detection and adaptive layout metrics"))
        add(lib("mod_aar_glance", "androidx.glance:glance-appwidget:1.1.1", ModuleType.ANDROID_LIBRARY, "1.1.1", ".aar", 1120, "Compose-style declarative Android home screen AppWidgets"))
        add(lib("mod_aar_dynamicanim", "androidx.dynamicanimation:ktx:1.0.0", ModuleType.ANDROID_LIBRARY, "1.0.0", ".aar", 260, "Physics-based spring and fling UI animations"))

        // =====================================================================
        // 2. KOTLIN LIBRARIES (.kt / .jar) — 30 modules
        // =====================================================================
        add(lib("mod_coroutines_jar", "kotlinx-coroutines-core:1.9.0", ModuleType.JAVA_KOTLIN_LIB, "1.9.0", ".jar", 1680, "Structured concurrency, Channels, and asynchronous Kotlin Flow", true))
        add(lib("mod_datetime_kit", "kotlinx-datetime:0.6.1", ModuleType.JAVA_KOTLIN_LIB, "0.6.1", ".jar", 460, "ISO-8601 formatting, duration calculation, and timezone operations", true))
        add(lib("mod_form_validator", "form-validation-kit:1.2.0", ModuleType.JAVA_KOTLIN_LIB, "1.2.0", ".jar", 210, "Email, phone, password entropy & Luhn credit card validation", true))
        add(lib("mod_markdown_parser", "markdown-parser:0.7.3", ModuleType.JAVA_KOTLIN_LIB, "0.7.3", ".jar", 410, "Pure Kotlin Markdown AST parser for rich text rendering", true))
        add(lib("mod_kt_coroutines_android", "kotlinx-coroutines-android:1.9.0", ModuleType.JAVA_KOTLIN_LIB, "1.9.0", ".jar", 310, "Android Main Looper dispatcher for Kotlin Coroutines"))
        add(lib("mod_kt_serialization_json", "kotlinx-serialization-json:1.7.3", ModuleType.JAVA_KOTLIN_LIB, "1.7.3", ".jar", 920, "Zero-reflection compile-time Kotlin JSON serializer"))
        add(lib("mod_kt_serialization_proto", "kotlinx-serialization-protobuf:1.7.3", ModuleType.JAVA_KOTLIN_LIB, "1.7.3", ".jar", 680, "Compact Protocol Buffers binary serializer for local files"))
        add(lib("mod_kt_collections_imm", "kotlinx-collections-immutable:0.3.8", ModuleType.JAVA_KOTLIN_LIB, "0.3.8", ".jar", 540, "Persistent immutable lists, sets & maps for Compose stability"))
        add(lib("mod_kt_atomicfu", "kotlinx-atomicfu:0.26.1", ModuleType.JAVA_KOTLIN_LIB, "0.26.1", ".jar", 280, "Lock-free atomic primitives and thread-safe counters"))
        add(lib("mod_kt_io_core", "kotlinx-io-core:0.6.0", ModuleType.JAVA_KOTLIN_LIB, "0.6.0", ".jar", 490, "Multiplatform Sink/Source buffered byte streams"))
        add(lib("mod_kt_result_monad", "kotlin-result-monad:2.0.1", ModuleType.JAVA_KOTLIN_LIB, "2.0.1", ".jar", 180, "Railway-oriented Result<V, E> error handling combinators"))
        add(lib("mod_kt_state_machine", "kotlin-fsm-engine:1.4.0", ModuleType.JAVA_KOTLIN_LIB, "1.4.0", ".jar", 220, "Deterministic finite state machine DSL for apps & games"))
        add(lib("mod_kt_dsl_builder", "kotlin-html-xml-dsl:0.11.0", ModuleType.JAVA_KOTLIN_LIB, "0.11.0", ".jar", 440, "Type-safe Kotlin markup & document template builder DSL"))
        add(lib("mod_kt_math_vectors", "kotlin-vec-math:1.3.2", ModuleType.JAVA_KOTLIN_LIB, "1.3.2", ".jar", 295, "Vec2/Vec3/Vec4, Quaternion, and 4x4 Matrix math in pure Kotlin"))
        add(lib("mod_kt_di_light", "kotlin-di-container:2.2.0", ModuleType.JAVA_KOTLIN_LIB, "2.2.0", ".jar", 240, "Lightweight reflection-free dependency injection registry"))
        add(lib("mod_kt_eventbus", "kotlin-flow-eventbus:1.1.5", ModuleType.JAVA_KOTLIN_LIB, "1.1.5", ".jar", 165, "Scoped SharedFlow pub-sub event bus for decoupled modules"))
        add(lib("mod_kt_undo_redo", "kotlin-command-history:1.0.3", ModuleType.JAVA_KOTLIN_LIB, "1.0.3", ".jar", 145, "Transactional undo/redo stack for editors & canvas apps"))
        add(lib("mod_kt_lru_cache", "kotlin-lru-cache:1.2.1", ModuleType.JAVA_KOTLIN_LIB, "1.2.1", ".jar", 190, "Thread-safe TTL memory cache with eviction callbacks"))
        add(lib("mod_kt_retry_policy", "kotlin-retry-backoff:1.5.0", ModuleType.JAVA_KOTLIN_LIB, "1.5.0", ".jar", 155, "Exponential backoff, jitter & timeout coroutine wrappers"))
        add(lib("mod_kt_csv_stream", "kotlin-csv-parser:1.10.0", ModuleType.JAVA_KOTLIN_LIB, "1.10.0", ".jar", 275, "Streaming RFC-4180 CSV/TSV reader and writer"))
        add(lib("mod_kt_regex_kit", "kotlin-regex-matcher:1.0.8", ModuleType.JAVA_KOTLIN_LIB, "1.0.8", ".jar", 195, "Compiled pattern bank for validators, lexers & search"))
        add(lib("mod_kt_graph_algo", "kotlin-graph-solver:1.2.0", ModuleType.JAVA_KOTLIN_LIB, "1.2.0", ".jar", 310, "Dijkstra, topological sort, BFS/DFS & cycle detection"))
        add(lib("mod_kt_tree_diff", "kotlin-myers-diff:1.1.0", ModuleType.JAVA_KOTLIN_LIB, "1.1.0", ".jar", 185, "Myers diff & 3-way merge algorithm for local VCS"))
        add(lib("mod_kt_prefs_dsl", "kotlin-prefs-flow:1.3.0", ModuleType.JAVA_KOTLIN_LIB, "1.3.0", ".jar", 215, "Type-safe delegated SharedPreferences backed by StateFlow"))
        add(lib("mod_kt_crypto_hmac", "kotlin-crypto-hmac:1.4.0", ModuleType.JAVA_KOTLIN_LIB, "1.4.0", ".jar", 260, "SHA-256/512, HMAC, PBKDF2 & HKDF key derivation in Kotlin"))
        add(lib("mod_kt_base64_hex", "kotlin-codec-utils:1.2.4", ModuleType.JAVA_KOTLIN_LIB, "1.2.4", ".jar", 135, "Base64, Base32, Hex & VarInt binary codec utilities"))
        add(lib("mod_kt_semver", "kotlin-semver:2.0.0", ModuleType.JAVA_KOTLIN_LIB, "2.0.0", ".jar", 140, "Semantic version range parser and comparator"))
        add(lib("mod_kt_paginator", "kotlin-list-paginator:1.0.6", ModuleType.JAVA_KOTLIN_LIB, "1.0.6", ".jar", 150, "Cursor & offset pagination helpers for local queries"))
        add(lib("mod_kt_color_math", "kotlin-color-tokens:1.1.2", ModuleType.JAVA_KOTLIN_LIB, "1.1.2", ".jar", 175, "HCT/Oklab perceptual color blending and WCAG contrast audit"))
        add(lib("mod_kt_test_assert", "kotlin-assert-lite:1.0.1", ModuleType.JAVA_KOTLIN_LIB, "1.0.1", ".jar", 160, "Fluent offline unit assertion DSL for sandbox tests"))

        // =====================================================================
        // 3. JAVA LIBRARIES (.jar) — 25 modules
        // =====================================================================
        add(lib("mod_game_pathfinding_ai", "game-pathfinding-ai:1.1.0", ModuleType.JAVA_KOTLIN_LIB, "1.1.0", ".jar", 320, "Grid-based A* pathfinding navigation and enemy FSM AI", true))
        add(lib("mod_zip_toolkit", "archive-zip-toolkit:1.0.0", ModuleType.JAVA_KOTLIN_LIB, "1.0.0", ".jar", 340, "Pure Java ZIP/UNZIP compressor and CRC32 checksum utility", true))
        add(lib("mod_gson_jar", "com.google.code.gson:gson:2.10.1", ModuleType.JAVA_KOTLIN_LIB, "2.10.1", ".jar", 280, "Java serialization/deserialization library for JSON data", true))
        add(lib("mod_jar_fast_json", "simple-json-parser:2.4.0", ModuleType.JAVA_KOTLIN_LIB, "2.4.0", ".jar", 190, "Zero-dependency Java JSON tokenizer & DOM serializer"))
        add(lib("mod_jar_aes_crypto", "java-aes-vault:1.6.0", ModuleType.JAVA_KOTLIN_LIB, "1.6.0", ".jar", 230, "AES-256 GCM/CBC cipher suite & PKCS#5 padding"))
        add(lib("mod_jar_qr_matrix", "java-qr-encoder:1.3.0", ModuleType.JAVA_KOTLIN_LIB, "1.3.0", ".jar", 310, "Pure Java Reed-Solomon QR code matrix generator"))
        add(lib("mod_jar_xml_pull", "java-kxml-pullparser:2.3.0", ModuleType.JAVA_KOTLIN_LIB, "2.3.0", ".jar", 205, "Lightweight streaming XML pull parser & serializer"))
        add(lib("mod_jar_ini_toml", "java-config-ini:1.1.0", ModuleType.JAVA_KOTLIN_LIB, "1.1.0", ".jar", 145, "INI, TOML-lite & Java Properties reader/writer"))
        add(lib("mod_jar_expr_eval", "java-math-expr-eval:3.1.0", ModuleType.JAVA_KOTLIN_LIB, "3.1.0", ".jar", 265, "Shunting-yard arithmetic & scientific formula evaluator"))
        add(lib("mod_jar_cron_parser", "java-cron-scheduler:2.0.4", ModuleType.JAVA_KOTLIN_LIB, "2.0.4", ".jar", 215, "5-field & 6-field cron expression parser and next-fire calculator"))
        add(lib("mod_jar_bloom_filter", "java-bloom-bitset:1.2.0", ModuleType.JAVA_KOTLIN_LIB, "1.2.0", ".jar", 160, "Memory-compact Bloom filter & Roaring-style BitSet"))
        add(lib("mod_jar_trie_search", "java-radix-trie:1.5.0", ModuleType.JAVA_KOTLIN_LIB, "1.5.0", ".jar", 195, "Prefix Trie and fuzzy Levenshtein autocomplete engine"))
        add(lib("mod_jar_tar_gzip", "java-tar-gzip-stream:1.8.0", ModuleType.JAVA_KOTLIN_LIB, "1.8.0", ".jar", 330, "Pure Java TAR/GZIP archive reader and writer"))
        add(lib("mod_jar_uuid_v7", "java-uuid-v7-gen:1.1.0", ModuleType.JAVA_KOTLIN_LIB, "1.1.0", ".jar", 115, "Time-ordered UUIDv7 and ULID sortable ID generator"))
        add(lib("mod_jar_nanoid", "java-nanoid-tiny:2.0.0", ModuleType.JAVA_KOTLIN_LIB, "2.0.0", ".jar", 95, "URL-safe SecureRandom compact string ID generator"))
        add(lib("mod_jar_unit_conv", "java-units-metric:1.4.0", ModuleType.JAVA_KOTLIN_LIB, "1.4.0", ".jar", 175, "Length, weight, temperature, velocity & storage unit converter"))
        add(lib("mod_jar_bignum", "java-arbitrary-decimal:1.2.0", ModuleType.JAVA_KOTLIN_LIB, "1.2.0", ".jar", 240, "Fixed-point financial currency & BigDecimal formatter"))
        add(lib("mod_jar_rolling_log", "java-rolling-filelog:1.3.1", ModuleType.JAVA_KOTLIN_LIB, "1.3.1", ".jar", 180, "Rotating local diagnostic file logger with size caps"))
        add(lib("mod_jar_mime_types", "java-mime-sniffer:1.0.5", ModuleType.JAVA_KOTLIN_LIB, "1.0.5", ".jar", 130, "Magic-byte file signature & MIME type detector"))
        add(lib("mod_jar_diff_patch", "java-patch-engine:1.4.2", ModuleType.JAVA_KOTLIN_LIB, "1.4.2", ".jar", 220, "Unified diff generator and patch applier"))
        add(lib("mod_jar_disk_lru", "java-disk-lrucache:2.0.2", ModuleType.JAVA_KOTLIN_LIB, "2.0.2", ".jar", 205, "Journaled filesystem LRU blob cache"))
        add(lib("mod_jar_date_fmt", "java-iso-datekit:1.6.0", ModuleType.JAVA_KOTLIN_LIB, "1.6.0", ".jar", 170, "Calendar arithmetic, relative time & RFC-3339 formatters"))
        add(lib("mod_jar_svg_path", "java-svg-path-parser:1.2.0", ModuleType.JAVA_KOTLIN_LIB, "1.2.0", ".jar", 185, "SVG d-path tokenizer & Android Path command builder"))
        add(lib("mod_jar_wav_pcm", "java-wav-pcm-codec:1.1.0", ModuleType.JAVA_KOTLIN_LIB, "1.1.0", ".jar", 165, "RIFF WAV header encoder/decoder and PCM mixer"))
        add(lib("mod_jar_bitmap_quant", "java-color-quantizer:1.3.0", ModuleType.JAVA_KOTLIN_LIB, "1.3.0", ".jar", 210, "Median-cut dominant color extractor and palette builder"))

        // =====================================================================
        // 4. C++ & ANDROID NDK LIBRARIES (c++ / ndk) — 20 modules
        // =====================================================================
        add(lib("mod_box2d_physics", "box2d-physics:2.4.1", ModuleType.CPP_NDK, "2.4.1", "c++", 1850, "Box2D C++ rigid body 2D physics engine with JNI bindings", true))
        add(lib("mod_cpp_glm", "cxx-ndk-glm:0.9.9", ModuleType.CPP_NDK, "0.9.9", "c++", 980, "C++ OpenGL Mathematics library & SIMD native matrix math", true))
        add(lib("mod_ndk_vulkan", "ndk-vulkan-renderer:1.3.280", ModuleType.CPP_NDK, "1.3.280", "c++", 2640, "Android NDK Vulkan command buffer & SPIR-V swapchain bridge"))
        add(lib("mod_ndk_gles3", "ndk-gles3-pipeline:3.0.4", ModuleType.CPP_NDK, "3.0.4", "c++", 1120, "OpenGL ES 3.0 VAO/VBO instanced shader & EGL bridge"))
        add(lib("mod_ndk_oboe", "ndk-google-oboe:1.9.0", ModuleType.CPP_NDK, "1.9.0", "c++", 1480, "Ultra-low-latency C++ AAudio/OpenSL ES real-time audio engine"))
        add(lib("mod_ndk_bullet3", "ndk-bullet3-physics:3.25.0", ModuleType.CPP_NDK, "3.25.0", "c++", 3150, "3D rigid-body & raycast collision dynamics C++ NDK library"))
        add(lib("mod_ndk_eigen", "ndk-eigen-linalg:3.4.0", ModuleType.CPP_NDK, "3.4.0", "c++", 2240, "Header-only C++ template library for SVD, Eigenvalues & matrices"))
        add(lib("mod_ndk_imgui", "ndk-dear-imgui:1.91.5", ModuleType.CPP_NDK, "1.91.5", "c++", 1620, "Immediate-mode C++ debug HUD & profiler overlay for GLES3"))
        add(lib("mod_ndk_stb_image", "ndk-stb-image-codec:2.30.0", ModuleType.CPP_NDK, "2.30.0", "c++", 540, "Single-header C++ PNG/JPEG/TGA decoder and mipmap resizer"))
        add(lib("mod_ndk_zlib", "ndk-zlib-ng:2.2.2", ModuleType.CPP_NDK, "2.2.2", "c++", 680, "ARM64 NEON-accelerated zlib/gzip deflate compression"))
        add(lib("mod_ndk_sqlite", "ndk-sqlite3-native:3.47.0", ModuleType.CPP_NDK, "3.47.0", "c++", 1740, "Embedded C SQLite3 engine with FTS5 full-text search"))
        add(lib("mod_ndk_neon_simd", "ndk-arm64-neon-dsp:1.4.0", ModuleType.CPP_NDK, "1.4.0", "c++", 490, "ARMv8 NEON SIMD intrinsics vector & convolution kernels"))
        add(lib("mod_ndk_kissfft", "ndk-kissfft-audio:1.3.1", ModuleType.CPP_NDK, "1.3.1", "c++", 320, "Fast C/C++ mixed-radix FFT spectrum analyzer"))
        add(lib("mod_ndk_fastnoise", "ndk-fastnoise-lite:1.1.1", ModuleType.CPP_NDK, "1.1.1", "c++", 410, "C++ Perlin, Simplex, Cellular & Fractal terrain noise"))
        add(lib("mod_ndk_greedy_mesh", "ndk-voxel-greedy-mesher:1.2.0", ModuleType.CPP_NDK, "1.2.0", "c++", 620, "High-speed C++ chunk face culler and greedy quad mesher"))
        add(lib("mod_ndk_entt", "ndk-entt-ecs:3.14.0", ModuleType.CPP_NDK, "3.14.0", "c++", 1090, "Sparse-set C++17 Entity-Component-System game architecture"))
        add(lib("mod_ndk_lua", "ndk-lua-embedded:5.4.7", ModuleType.CPP_NDK, "5.4.7", "c++", 890, "Sandboxed Lua 5.4 C scripting VM for in-app game mods"))
        add(lib("mod_ndk_miniaudio", "ndk-miniaudio:0.11.21", ModuleType.CPP_NDK, "0.11.21", "c++", 760, "Single-file C audio playback, capture & spatial mixing"))
        add(lib("mod_ndk_arena", "ndk-jni-arena-alloc:1.0.5", ModuleType.CPP_NDK, "1.0.5", "c++", 280, "Zero-fragmentation C++ bump/pool allocator for JNI buffers"))
        add(lib("mod_ndk_tinyobj", "ndk-tinyobjloader:2.0.0", ModuleType.CPP_NDK, "2.0.0", "c++", 390, "Fast C++ Wavefront .obj & .mtl 3D mesh loader"))

        // =====================================================================
        // 5. RUST CRATES & JNI LIBRARIES (rust) — 20 modules
        // =====================================================================
        add(lib("mod_rust_ffi", "rust-android-ffi:0.4.0", ModuleType.RUST_CRATE, "0.4.0", "rust", 1250, "High-performance Rust crate with zero-copy JNI FFI bindings", true))
        add(lib("mod_rust_simd_math", "rust-simd-math:0.8.2", ModuleType.RUST_CRATE, "0.8.2", "rust", 740, "Portable SIMD vector/matrix algebra crate for Android arm64", true))
        add(lib("mod_rust_fast_hasher", "rust-fast-hasher:1.2.0", ModuleType.RUST_CRATE, "1.2.0", "rust", 420, "64-bit FNV-1a & xxHash non-crypto hasher and UUID v4 gen", true))
        add(lib("mod_rust_img_comp", "rust-image-compressor:0.9.1", ModuleType.RUST_CRATE, "0.9.1", "rust", 980, "Safe Rust bilinear pixel downsampler and PNG filter"))
        add(lib("mod_rust_blake3", "rust-blake3-digest:1.5.5", ModuleType.RUST_CRATE, "1.5.5", "rust", 610, "NEON-accelerated BLAKE3 cryptographic hash crate"))
        add(lib("mod_rust_chacha20", "rust-chacha20-poly1305:0.10.1", ModuleType.RUST_CRATE, "0.10.1", "rust", 540, "Authenticated AEAD encryption crate in pure safe Rust"))
        add(lib("mod_rust_lz4", "rust-lz4-flex:0.11.3", ModuleType.RUST_CRATE, "0.11.3", "rust", 480, "Pure-Rust ultra-fast LZ4 block & frame compressor"))
        add(lib("mod_rust_zstd", "rust-ruzstd-offline:0.7.3", ModuleType.RUST_CRATE, "0.7.3", "rust", 790, "Pure-Rust Zstandard decompression engine for game assets"))
        add(lib("mod_rust_rapier2d", "rust-rapier2d-physics:0.22.0", ModuleType.RUST_CRATE, "0.22.0", "rust", 2350, "Deterministic 2D rigid-body & joint physics engine in Rust"))
        add(lib("mod_rust_noise", "rust-noise-procedural:0.9.0", ModuleType.RUST_CRATE, "0.9.0", "rust", 640, "Combinatorial Perlin, Worley & RidgedMultifractal biome generator"))
        add(lib("mod_rust_astar", "rust-pathfinding-grid:4.11.0", ModuleType.RUST_CRATE, "4.11.0", "rust", 520, "A*, IDA*, Dijkstra & FlowField navigation algorithms in Rust"))
        add(lib("mod_rust_bvh", "rust-raycast-bvh:0.10.0", ModuleType.RUST_CRATE, "0.10.0", "rust", 670, "Bounding Volume Hierarchy AABB raycaster for 3D voxels"))
        add(lib("mod_rust_hecs", "rust-ecs-hecs:0.10.5", ModuleType.RUST_CRATE, "0.10.5", "rust", 590, "Minimalist archetype-based Entity Component System in Rust"))
        add(lib("mod_rust_bincode", "rust-bincode-serde:1.3.3", ModuleType.RUST_CRATE, "1.3.3", "rust", 460, "Zero-overhead compact binary serializer for save files"))
        add(lib("mod_rust_regex", "rust-regex-automata:0.4.9", ModuleType.RUST_CRATE, "0.4.9", "rust", 1180, "Linear-time DFA regular expression engine for grep/IDE"))
        add(lib("mod_rust_toml", "rust-toml-parser:0.8.19", ModuleType.RUST_CRATE, "0.8.19", "rust", 510, "Cargo.toml & manifest parser in pure Rust"))
        add(lib("mod_rust_dsp", "rust-audio-synth-dsp:0.6.4", ModuleType.RUST_CRATE, "0.6.4", "rust", 630, "Biquad filters, wavetable oscillators & ADSR envelopes"))
        add(lib("mod_rust_rng", "rust-rand-chacha:0.8.5", ModuleType.RUST_CRATE, "0.8.5", "rust", 370, "Deterministic seeded ChaCha8/Xoshiro256 PRNG for procedural worlds"))
        add(lib("mod_rust_ringbuf", "rust-lockfree-ringbuf:0.4.7", ModuleType.RUST_CRATE, "0.4.7", "rust", 340, "Wait-free SPSC ring buffer for real-time audio/telemetry"))
        add(lib("mod_rust_rusqlite", "rust-sqlite-ffi:0.32.1", ModuleType.RUST_CRATE, "0.32.1", "rust", 1420, "Ergonomic safe Rust FFI wrapper for embedded SQLite3"))
    }
}
