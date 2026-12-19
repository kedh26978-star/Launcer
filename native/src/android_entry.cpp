#include <jni.h>
#include <android/log.h>

#include "modloader/loader.h"

#define TAG "ModLoader"

extern "C" JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM*, void*) {
    __android_log_print(ANDROID_LOG_INFO, TAG, "libmodloader.so ter-load (JNI_OnLoad)");
    return JNI_VERSION_1_6;
}

extern "C" JNIEXPORT jint JNICALL
Java_dev_modloader_launcher_NativeBridge_loadMods(JNIEnv* env, jclass, jstring jdir) {
    const char* dir = env->GetStringUTFChars(jdir, nullptr);
    int n = modloader_load_dir(dir);
    __android_log_print(ANDROID_LOG_INFO, TAG, "%d mod dimuat dari %s", n, dir);
    env->ReleaseStringUTFChars(jdir, dir);
    return n;
}

extern "C" JNIEXPORT void JNICALL
Java_dev_modloader_launcher_NativeBridge_unloadMods(JNIEnv*, jclass) {
    modloader_unload_all();
}
