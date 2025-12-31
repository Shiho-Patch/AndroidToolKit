#include <jni.h>
#include <string>

extern "C"
JNIEXPORT jstring JNICALL
Java_dev_xw_androidtoolkit_MainActivity_getCorrectSha256FromNative(JNIEnv *env, jclass clazz) {
    // 返回正确的 SHA256 签名（示例值，需替换为你的实际值）
    const char *sha256 = "11:F9:A7:23:3B:A8:D7:D9:D7:C5:12:55:F3:5F:37:7C:94:C7:B7:41:10:14:4D:46:DB:4D:13:53:B0:15:5A:E8";
    return env->NewStringUTF(sha256);
}

extern "C"
JNIEXPORT jboolean JNICALL
Java_dev_xw_androidtoolkit_MainActivity_checkPackageAndVersionNative(JNIEnv *env, jclass clazz, jstring packageName, jint versionCode) {
    // 校验包名
    const char *expectedPackage = "dev.xw.androidtoolkit";
    const char *inputPackage = env->GetStringUTFChars(packageName, nullptr);
    bool packageOk = strcmp(inputPackage, expectedPackage) == 0;
    env->ReleaseStringUTFChars(packageName, inputPackage);

    // 校验 versionCode 格式：8位数字
    int code = versionCode;
    bool versionOk = false;
    if (code >= 10000000 && code <= 99999999) {
        // 严格8位数字
        versionOk = true;
    }
    return packageOk && versionOk;
}

