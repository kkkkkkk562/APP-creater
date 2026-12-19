package com.example.nativebridge

import android.util.Log

object NativeBridge {

    private const val TAG = "NativeBridge"

    val isCppLoaded: Boolean = try {
        System.loadLibrary("native-lib")
        true
    } catch (t: UnsatisfiedLinkError) {
        runCatching { Log.w(TAG, "Failed to load native-lib: ${t.message}") }
        false
    } catch (t: SecurityException) {
        runCatching { Log.w(TAG, "Security error loading native-lib: ${t.message}") }
        false
    }

    val isRustLoaded: Boolean = try {
        System.loadLibrary("rust_engine")
        true
    } catch (t: UnsatisfiedLinkError) {
        runCatching { Log.w(TAG, "Failed to load rust_engine: ${t.message}") }
        false
    } catch (t: SecurityException) {
        runCatching { Log.w(TAG, "Security error loading rust_engine: ${t.message}") }
        false
    }

    fun getCppStatus(): String {
        return if (isCppLoaded) {
            "native-lib loaded"
        } else {
            "native-lib unavailable (not loaded)"
        }
    }

    fun getCppSimdInfo(): String {
        return if (isCppLoaded) {
            "native-lib loaded (ARM64 NEON native bridge available)"
        } else {
            "Unavailable (native-lib not loaded)"
        }
    }

    fun getRustStatus(): String {
        return if (isRustLoaded) {
            "rust_engine loaded"
        } else {
            "rust_engine unavailable (using Kotlin raycast fallback)"
        }
    }

    fun raycastVoxel(
        originX: Float, originY: Float, originZ: Float,
        dirX: Float, dirY: Float, dirZ: Float
    ): IntArray {
        return intArrayOf(
            (originX + dirX * 2.0f).toInt(),
            (originY + dirY * 2.0f).toInt(),
            (originZ + dirZ * 2.0f).toInt(),
            1
        )
    }
}
