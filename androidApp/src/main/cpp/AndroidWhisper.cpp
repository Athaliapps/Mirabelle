#include <android/asset_manager_jni.h>
#include <jni.h>
#include <unistd.h>
#include <algorithm>
#include <cmath>
#include <cstring>
#include <memory>
#include <thread>
#include <vector>
#include "whisper.h"

namespace {
using Context = std::unique_ptr<whisper_context, decltype(&whisper_free)>;

Context loadModel(JNIEnv *env, jobject assets) {
    auto *manager = AAssetManager_fromJava(env, assets);
    if (!manager) return {nullptr, whisper_free};
    auto *asset = AAssetManager_open(manager, "ggml-base-q5_1.bin", AASSET_MODE_STREAMING);
    if (!asset) return {nullptr, whisper_free};
    whisper_model_loader loader{
        asset,
        [](void *source, void *target, size_t count) -> size_t {
            return std::max(0, AAsset_read(static_cast<AAsset *>(source), target, count));
        },
        [](void *source) { return AAsset_getRemainingLength64(static_cast<AAsset *>(source)) <= 0; },
        [](void *source) { AAsset_close(static_cast<AAsset *>(source)); }
    };
    auto options = whisper_context_default_params();
    options.use_gpu = false;
    return {whisper_init_with_params(&loader, options), whisper_free};
}

struct Listener {
    JNIEnv *env;
    jobject receiver;
    jmethodID isCancelled;
    jmethodID onProgress;
    jmethodID onSegment;
    std::thread::id caller = std::this_thread::get_id();

    bool cancelled() const {
        if (std::this_thread::get_id() != caller) return false;
        return env->ExceptionCheck() || env->CallBooleanMethod(receiver, isCancelled);
    }

    bool emit(int64_t startMs, const char *text) const {
        if (cancelled()) return false;
        auto length = static_cast<jsize>(std::strlen(text));
        auto bytes = env->NewByteArray(length);
        if (!bytes) return false;
        env->SetByteArrayRegion(bytes, 0, length, reinterpret_cast<const jbyte *>(text));
        env->CallVoidMethod(receiver, onSegment, static_cast<jlong>(startMs), bytes);
        env->DeleteLocalRef(bytes);
        return !env->ExceptionCheck();
    }
};

bool transcribe(whisper_context *model, int fd, int samples, Listener &listener) {
    auto options = whisper_full_default_params(WHISPER_SAMPLING_BEAM_SEARCH);
    options.beam_search.beam_size = 3;
    options.language = "auto";
    options.n_threads = std::clamp(options.n_threads, 1, 4);
    options.print_progress = false;
    options.print_realtime = false;
    options.print_timestamps = false;
    options.suppress_nst = true;
    options.no_context = true;
    options.abort_callback = [](void *data) { return static_cast<Listener *>(data)->cancelled(); };
    options.abort_callback_user_data = &listener;

    constexpr int window = 30 * WHISPER_SAMPLE_RATE;
    std::vector<float> audio(window);
    for (int start = 0; start < samples; start += window) {
        if (listener.cancelled()) return false;
        int count = std::min(window, samples - start);
        auto bytes = static_cast<ssize_t>(count * sizeof(float));
        if (pread(fd, audio.data(), bytes, start * sizeof(float)) != bytes) return false;
        const bool audible = std::any_of(audio.begin(), audio.begin() + count,
            [](float sample) { return std::abs(sample) > 0.001f; });
        if (audible) {
            if (whisper_full(model, options, audio.data(), count) != 0) return false;
            for (int i = 0; i < whisper_full_n_segments(model); ++i) {
                if (whisper_full_get_segment_no_speech_prob(model, i) > options.no_speech_thold) continue;
                auto time = 1000LL * start / WHISPER_SAMPLE_RATE + 10LL * whisper_full_get_segment_t0(model, i);
                if (!listener.emit(time, whisper_full_get_segment_text(model, i))) return false;
            }
        }
        if (listener.cancelled()) return false;
        listener.env->CallVoidMethod(listener.receiver, listener.onProgress,
            static_cast<float>(start + count) / samples);
    }
    return !listener.cancelled();
}
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_mirabelle_app_video_AndroidWhisper_transcribe(
        JNIEnv *env, jobject receiver, jobject assets, jint fd, jint samples) {
    auto klass = env->GetObjectClass(receiver);
    Listener listener{
        env, receiver,
        env->GetMethodID(klass, "isCancelled", "()Z"),
        env->GetMethodID(klass, "onProgress", "(F)V"),
        env->GetMethodID(klass, "onSegment", "(J[B)V"),
    };
    if (env->ExceptionCheck() || samples <= 0 || samples > 1200 * WHISPER_SAMPLE_RATE) return false;
    try {
        auto model = loadModel(env, assets);
        return model && transcribe(model.get(), fd, samples, listener);
    } catch (const std::exception &) {
        return false;
    }
}
