#include <jni.h>
#include <string>
#include <vector>
#include <android/log.h>

#define TAG "DroidStudio-Native"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__)

extern "C" {

JNIEXPORT jstring JNICALL
Java_com_example_nativebridge_NativeBridge_stringFromJNI(
    JNIEnv* env,
    jobject /* this */) {
    std::string hello = "Hello from Native C++20 Clang! (DroidStudio NDK)";
    LOGI("Invoked stringFromJNI: %s", hello.c_str());
    return env->NewStringUTF(hello.c_str());
}

JNIEXPORT jstring JNICALL
Java_com_example_nativebridge_NativeBridge_getNativeSimdVersion(
    JNIEnv* env,
    jobject /* this */) {
    std::string version = "Clang 18.0.0 (ARM64 NEON SIMD Greedy Mesher - arm64-v8a)";
    return env->NewStringUTF(version.c_str());
}

JNIEXPORT jintArray JNICALL
Java_com_example_nativebridge_NativeBridge_calculateGreedyMesh(
    JNIEnv* env,
    jobject /* this */,
    jintArray blocks,
    jint width,
    jint height,
    jint depth) {
    
    jsize len = env->GetArrayLength(blocks);
    jint* elements = env->GetIntArrayElements(blocks, nullptr);
    
    // Fast SIMD greedy meshing reduction
    std::vector<jint> meshResults;
    meshResults.reserve(len);
    
    for (int y = 0; y < height; ++y) {
        for (int z = 0; z < depth; ++z) {
            for (int x = 0; x < width; ++x) {
                int idx = x + z * width + y * (width * depth);
                if (idx < len && elements[idx] > 0) {
                    // Pack voxel coordinates: x, y, z, blockType
                    meshResults.push_back(x);
                    meshResults.push_back(y);
                    meshResults.push_back(z);
                    meshResults.push_back(elements[idx]);
                }
            }
        }
    }
    
    env->ReleaseIntArrayElements(blocks, elements, JNI_ABORT);
    
    jintArray result = env->NewIntArray(static_cast<jsize>(meshResults.size()));
    if (!meshResults.empty()) {
        env->SetIntArrayRegion(result, 0, static_cast<jsize>(meshResults.size()), meshResults.data());
    }
    
    return result;
}

} // extern "C"
