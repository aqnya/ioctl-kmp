#include <errno.h>
#include <jni.h>
#include <stdint.h>
#include <stdlib.h>
#include <string.h>
#include <sys/ioctl.h>
#include <sys/types.h>
#include <unistd.h>

static __thread int ioctl_kmp_errno = 0;

static inline void *from_address(jlong address) {
    return (void *)(intptr_t)address;
}

JNIEXPORT jint JNICALL Java_dev_linux_JniNative_ioctlNoArg(
    JNIEnv *env, jobject thiz, jint fd, jint request) {
    (void)env;
    (void)thiz;
    int rc = ioctl((int)fd, (unsigned long)(uint32_t)request);
    ioctl_kmp_errno = rc < 0 ? errno : 0;
    return rc;
}

JNIEXPORT jint JNICALL Java_dev_linux_JniNative_ioctlInt(
    JNIEnv *env, jobject thiz, jint fd, jint request, jint arg) {
    (void)env;
    (void)thiz;
    int rc = ioctl((int)fd, (unsigned long)(uint32_t)request, (unsigned long)(uint32_t)arg);
    ioctl_kmp_errno = rc < 0 ? errno : 0;
    return rc;
}

JNIEXPORT jint JNICALL Java_dev_linux_JniNative_ioctlLong(
    JNIEnv *env, jobject thiz, jint fd, jint request, jlong arg) {
    (void)env;
    (void)thiz;
    int rc = ioctl((int)fd, (unsigned long)(uint32_t)request, (unsigned long)(uintptr_t)arg);
    ioctl_kmp_errno = rc < 0 ? errno : 0;
    return rc;
}

JNIEXPORT jint JNICALL Java_dev_linux_JniNative_ioctlPointer(
    JNIEnv *env, jobject thiz, jint fd, jint request, jlong pointer) {
    (void)env;
    (void)thiz;
    int rc = ioctl((int)fd, (unsigned long)(uint32_t)request, (void *)(uintptr_t)pointer);
    ioctl_kmp_errno = rc < 0 ? errno : 0;
    return rc;
}

JNIEXPORT jlong JNICALL Java_dev_linux_JniNative_syscall(
    JNIEnv *env, jobject thiz, jlong number, jlongArray args) {
    (void)thiz;
    jlong a[6] = {0, 0, 0, 0, 0, 0};
    if (args != NULL) {
        jsize len = (*env)->GetArrayLength(env, args);
        if (len > 6) {
            len = 6;
        }
        if (len > 0) {
            (*env)->GetLongArrayRegion(env, args, 0, len, a);
            if ((*env)->ExceptionCheck(env)) {
                return -1;
            }
        }
    }
    long rc = syscall(
        (long)number,
        (long)a[0],
        (long)a[1],
        (long)a[2],
        (long)a[3],
        (long)a[4],
        (long)a[5]);
    ioctl_kmp_errno = rc < 0 ? errno : 0;
    return (jlong)rc;
}

JNIEXPORT jint JNICALL Java_dev_linux_JniNative_lastErrno(
    JNIEnv *env, jobject thiz) {
    (void)env;
    (void)thiz;
    return (jint)ioctl_kmp_errno;
}

JNIEXPORT jlong JNICALL Java_dev_linux_JniNative_malloc(
    JNIEnv *env, jobject thiz, jlong size) {
    (void)env;
    (void)thiz;
    void *pointer = malloc(size > 0 ? (size_t)size : 1);
    return (jlong)(intptr_t)pointer;
}

JNIEXPORT void JNICALL Java_dev_linux_JniNative_free(
    JNIEnv *env, jobject thiz, jlong pointer) {
    (void)env;
    (void)thiz;
    free(from_address(pointer));
}

JNIEXPORT void JNICALL Java_dev_linux_JniNative_clear(
    JNIEnv *env, jobject thiz, jlong pointer, jlong size) {
    (void)env;
    (void)thiz;
    if (size > 0) {
        memset(from_address(pointer), 0, (size_t)size);
    }
}

JNIEXPORT void JNICALL Java_dev_linux_JniNative_readBytes(
    JNIEnv *env,
    jobject thiz,
    jlong pointer,
    jlong offset,
    jbyteArray destination,
    jint destinationOffset,
    jint length) {
    (void)thiz;
    if (length <= 0) {
        return;
    }
    const jbyte *source = (const jbyte *)((const char *)from_address(pointer) + offset);
    (*env)->SetByteArrayRegion(env, destination, destinationOffset, length, source);
}

JNIEXPORT void JNICALL Java_dev_linux_JniNative_writeBytes(
    JNIEnv *env,
    jobject thiz,
    jlong pointer,
    jlong offset,
    jbyteArray source,
    jint sourceOffset,
    jint length) {
    (void)thiz;
    if (length <= 0) {
        return;
    }
    jbyte *destination = (jbyte *)((char *)from_address(pointer) + offset);
    (*env)->GetByteArrayRegion(env, source, sourceOffset, length, destination);
}

#define DEFINE_GETTER(Name, JType, CType)                                          \
    JNIEXPORT JType JNICALL Java_dev_linux_JniNative_get##Name(                    \
        JNIEnv *env, jobject thiz, jlong pointer, jlong offset) {                  \
        (void)env;                                                                 \
        (void)thiz;                                                                \
        CType value;                                                               \
        memcpy(&value, (const char *)from_address(pointer) + offset, sizeof(value)); \
        return (JType)value;                                                       \
    }

#define DEFINE_SETTER(Name, JType, CType)                                          \
    JNIEXPORT void JNICALL Java_dev_linux_JniNative_set##Name(                     \
        JNIEnv *env, jobject thiz, jlong pointer, jlong offset, JType value) {     \
        (void)env;                                                                 \
        (void)thiz;                                                                \
        CType stored = (CType)value;                                               \
        memcpy((char *)from_address(pointer) + offset, &stored, sizeof(stored));   \
    }

DEFINE_GETTER(Byte, jbyte, int8_t)
DEFINE_SETTER(Byte, jbyte, int8_t)
DEFINE_GETTER(Short, jshort, int16_t)
DEFINE_SETTER(Short, jshort, int16_t)
DEFINE_GETTER(Int, jint, int32_t)
DEFINE_SETTER(Int, jint, int32_t)
DEFINE_GETTER(Long, jlong, int64_t)
DEFINE_SETTER(Long, jlong, int64_t)
DEFINE_GETTER(Float, jfloat, float)
DEFINE_SETTER(Float, jfloat, float)
DEFINE_GETTER(Double, jdouble, double)
DEFINE_SETTER(Double, jdouble, double)

JNIEXPORT jlong JNICALL Java_dev_linux_JniNative_getPointer(
    JNIEnv *env, jobject thiz, jlong pointer, jlong offset) {
    (void)env;
    (void)thiz;
    uintptr_t value;
    memcpy(&value, (const char *)from_address(pointer) + offset, sizeof(value));
    return (jlong)value;
}

JNIEXPORT void JNICALL Java_dev_linux_JniNative_setPointer(
    JNIEnv *env, jobject thiz, jlong pointer, jlong offset, jlong address) {
    (void)env;
    (void)thiz;
    uintptr_t value = (uintptr_t)address;
    memcpy((char *)from_address(pointer) + offset, &value, sizeof(value));
}

JNIEXPORT jint JNICALL Java_dev_linux_JniNative_pointerSize(
    JNIEnv *env, jobject thiz) {
    (void)env;
    (void)thiz;
    return (jint)sizeof(uintptr_t);
}
