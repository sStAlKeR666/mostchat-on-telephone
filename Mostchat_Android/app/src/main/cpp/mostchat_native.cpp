#include <jni.h>
#include <string>
#include "json.hpp"

extern "C" JNIEXPORT jstring JNICALL
Java_com_mostchat_app_MainActivity_nativeGetVersion(JNIEnv* env, jobject /* this */) {
    mc::Json info = mc::Json::object();
    info["app"] = "Mostchat Android C++";
    info["engine"] = "C++17 NDK + WebView";
    return env->NewStringUTF(info.dump().c_str());
}
