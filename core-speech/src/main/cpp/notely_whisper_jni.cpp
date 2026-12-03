#include <jni.h>
#include <string>
#include <vector>
#include <algorithm>
#include <thread>
#include <android/log.h>
#include "whisper.h"

#define LOG_TAG "NotelyWhisperJNI"
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace {
struct JniProgressBridge {
    JavaVM *jvm = nullptr;
    jobject callback = nullptr;
    jmethodID onProgressMethod = nullptr;
    int lastPercent = -1;
};

void onWhisperProgress(struct whisper_context * /* ctx */, struct whisper_state * /* state */, int progress, void *user_data) {
    auto *bridge = static_cast<JniProgressBridge *>(user_data);
    if (!bridge || !bridge->jvm || !bridge->callback || !bridge->onProgressMethod) return;
    int clamped = std::max(0, std::min(100, progress));
    if (clamped == bridge->lastPercent) return;
    bridge->lastPercent = clamped;

    JNIEnv *env = nullptr;
    bool attached = false;
    jint getRes = bridge->jvm->GetEnv(reinterpret_cast<void **>(&env), JNI_VERSION_1_6);
    if (getRes == JNI_EDETACHED) {
        if (bridge->jvm->AttachCurrentThread(&env, nullptr) != JNI_OK) {
            return;
        }
        attached = true;
    } else if (getRes != JNI_OK) {
        return;
    }

    env->CallVoidMethod(bridge->callback, bridge->onProgressMethod, static_cast<jint>(clamped));
    if (env->ExceptionCheck()) {
        env->ExceptionClear();
    }
    if (attached) {
        bridge->jvm->DetachCurrentThread();
    }
}
} // namespace

extern "C" {

JNIEXPORT jlong JNICALL
Java_com_notevora_notely_core_speech_WhisperNativeBridge_nativeInitContext(
        JNIEnv *env,
        jobject /* thiz */,
        jstring modelPath) {
    const char *pathChars = env->GetStringUTFChars(modelPath, nullptr);
    if (!pathChars) return 0L;

    struct whisper_context_params cparams = whisper_context_default_params();
    cparams.use_gpu = false;
    struct whisper_context *ctx = whisper_init_from_file_with_params(pathChars, cparams);
    env->ReleaseStringUTFChars(modelPath, pathChars);

    if (!ctx) {
        LOGE("Failed to initialize whisper context");
        return 0L;
    }
    return reinterpret_cast<jlong>(ctx);
}

JNIEXPORT void JNICALL
Java_com_notevora_notely_core_speech_WhisperNativeBridge_nativeFreeContext(
        JNIEnv * /* env */,
        jobject /* thiz */,
        jlong contextPtr) {
    auto *ctx = reinterpret_cast<struct whisper_context *>(contextPtr);
    if (ctx) {
        whisper_free(ctx);
    }
}

JNIEXPORT jobjectArray JNICALL
Java_com_notevora_notely_core_speech_WhisperNativeBridge_nativeTranscribeFloatPcm(
        JNIEnv *env,
        jobject /* thiz */,
        jlong contextPtr,
        jfloatArray pcmData,
        jstring languageCode,
        jint numThreads,
        jobject progressCallback) {
    auto *ctx = reinterpret_cast<struct whisper_context *>(contextPtr);
    if (!ctx || !pcmData) return nullptr;

    jsize pcmLen = env->GetArrayLength(pcmData);
    if (pcmLen <= 0) return nullptr;

    std::vector<float> samples(static_cast<size_t>(pcmLen));
    env->GetFloatArrayRegion(pcmData, 0, pcmLen, samples.data());

    const char *langChars = languageCode ? env->GetStringUTFChars(languageCode, nullptr) : nullptr;
    std::string langStr = langChars ? std::string(langChars) : "auto";
    if (langChars) env->ReleaseStringUTFChars(languageCode, langChars);

    struct whisper_full_params params = whisper_full_default_params(WHISPER_SAMPLING_GREEDY);
    unsigned int hwThreads = std::thread::hardware_concurrency();
    int targetThreads = numThreads > 0 ? numThreads : static_cast<int>(std::max(1u, std::min(6u, hwThreads)));
    params.n_threads = targetThreads;
    params.greedy.best_of = 1;
    params.no_context = true;
    params.print_realtime = false;
    params.print_progress = false;
    params.print_timestamps = false;
    params.print_special = false;
    params.translate = false;
    params.no_timestamps = false;
    params.single_segment = false;
    params.language = langStr.c_str();

    JniProgressBridge progressBridge;
    jobject globalCb = nullptr;
    if (progressCallback) {
        JavaVM *jvm = nullptr;
        if (env->GetJavaVM(&jvm) == JNI_OK && jvm) {
            jclass cbCls = env->GetObjectClass(progressCallback);
            jmethodID onProg = cbCls ? env->GetMethodID(cbCls, "onProgress", "(I)V") : nullptr;
            if (cbCls) env->DeleteLocalRef(cbCls);
            if (onProg) {
                globalCb = env->NewGlobalRef(progressCallback);
                progressBridge.jvm = jvm;
                progressBridge.callback = globalCb;
                progressBridge.onProgressMethod = onProg;
                params.progress_callback = onWhisperProgress;
                params.progress_callback_user_data = &progressBridge;
            }
        }
    }

    int rc = whisper_full(ctx, params, samples.data(), static_cast<int>(samples.size()));
    if (globalCb) {
        env->DeleteGlobalRef(globalCb);
    }
    if (rc != 0) {
        LOGE("whisper_full failed with code %d", rc);
        return nullptr;
    }

    const int nSegments = whisper_full_n_segments(ctx);
    jclass segClass = env->FindClass("com/notevora/notely/core/speech/NativeTranscriptSegment");
    if (!segClass) return nullptr;
    jmethodID ctor = env->GetMethodID(segClass, "<init>", "(JJLjava/lang/String;)V");
    if (!ctor) return nullptr;

    jobjectArray result = env->NewObjectArray(nSegments, segClass, nullptr);
    for (int i = 0; i < nSegments; ++i) {
        // whisper timestamps are in centiseconds (10 ms units)
        int64_t t0Ms = whisper_full_get_segment_t0(ctx, i) * 10LL;
        int64_t t1Ms = whisper_full_get_segment_t1(ctx, i) * 10LL;
        const char *segText = whisper_full_get_segment_text(ctx, i);
        jstring jText = env->NewStringUTF(segText ? segText : "");
        jobject segObj = env->NewObject(segClass, ctor, static_cast<jlong>(t0Ms), static_cast<jlong>(t1Ms), jText);
        env->SetObjectArrayElement(result, i, segObj);
        env->DeleteLocalRef(jText);
        env->DeleteLocalRef(segObj);
    }
    return result;
}

} // extern "C"
