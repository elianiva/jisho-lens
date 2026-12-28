/* The JNI side of the bindings. Every native method passes the bytes it got to an exported Blood
 * function, which answers through `jisho_host_reply`. The first byte of the answer tells Kotlin
 * how the call went. The library exports Blood's functions alone, so `jisho_host_load` registers
 * the methods instead of leaving Java to find them by name. */
#include <jni.h>
#include <stdint.h>
#include <string.h>

typedef struct { JNIEnv *env; jobject progress; jbyteArray answer; } Host;

#define HOST(env, progress) { env, progress, 0 }
#define CTX(host) ((uint64_t)(uintptr_t)&(host))

void jisho_open(uint64_t ctx, const uint8_t *path, size_t path_size, const uint8_t *model, size_t model_size);
void jisho_call(uint64_t ctx, uint64_t handle, const uint8_t *request, size_t size);
void jisho_close(uint64_t handle);
void jisho_reader_open(uint64_t ctx, const uint8_t *library, size_t library_size, const uint8_t *det, size_t det_size,
                       const uint8_t *rec, size_t rec_size, const uint8_t *line, size_t line_size,
                       const uint8_t *characters, size_t characters_size, int32_t threads);
void jisho_reader_detect(uint64_t ctx, uint64_t handle, const uint8_t *rgba, size_t size, uint64_t width, uint64_t height, float scale);
void jisho_reader_read(uint64_t ctx, uint64_t handle, const uint8_t *rgba, size_t size, uint64_t width, uint64_t height,
                       int64_t left, int64_t top, int64_t right, int64_t bottom);
void jisho_reader_close(uint64_t handle);

void jisho_host_reply(uint64_t ctx, int32_t status, const uint8_t *body, size_t size) {
    Host *host = (Host *)(uintptr_t)ctx;
    JNIEnv *env = host->env;
    jbyte first = (jbyte)status;
    host->answer = (*env)->NewByteArray(env, (jsize)size + 1);
    if (!host->answer) return;
    (*env)->SetByteArrayRegion(env, host->answer, 0, 1, &first);
    (*env)->SetByteArrayRegion(env, host->answer, 1, (jsize)size, (const jbyte *)body);
}

/* Reports a step of an import. Answers 0 to stop, also when the callback threw. */
int32_t jisho_host_step(uint64_t ctx, const uint8_t *message, size_t size) {
    Host *host = (Host *)(uintptr_t)ctx;
    JNIEnv *env = host->env;
    if (!host->progress) return 1;
    jclass type = (*env)->GetObjectClass(env, host->progress);
    jmethodID step = (*env)->GetMethodID(env, type, "step", "([B)Z");
    (*env)->DeleteLocalRef(env, type);
    if (!step) return 0;
    jbyteArray text = (*env)->NewByteArray(env, (jsize)size);
    if (!text) return 0;
    (*env)->SetByteArrayRegion(env, text, 0, (jsize)size, (const jbyte *)message);
    jboolean go = (*env)->CallBooleanMethod(env, host->progress, step, text);
    (*env)->DeleteLocalRef(env, text);
    return !(*env)->ExceptionCheck(env) && go;
}

/* The bytes of a Java array, until `give` returns them. */
typedef struct { jbyteArray array; jbyte *data; size_t size; } Bytes;

static Bytes take(JNIEnv *env, jbyteArray array) {
    Bytes b = { array, (*env)->GetByteArrayElements(env, array, 0), 0 };
    if (b.data) b.size = (size_t)(*env)->GetArrayLength(env, array);
    return b;
}

static void give(JNIEnv *env, Bytes b) { if (b.data) (*env)->ReleaseByteArrayElements(env, b.array, b.data, JNI_ABORT); }

/* The answer, or an exception when a trap ended the call before it answered. */
const char *blood_last_trap_msg(void);
static jbyteArray finish(Host *host) {
    JNIEnv *env = host->env;
    if (!host->answer && !(*env)->ExceptionCheck(env)) {
        jclass type = (*env)->FindClass(env, "java/lang/IllegalStateException");
        const char *why = blood_last_trap_msg();
        if (type) (*env)->ThrowNew(env, type, why ? why : "the core stopped");
    }
    return host->answer;
}

#define SPAN(b) (const uint8_t *)(b).data, (b).size

static jbyteArray JNICALL open_connection(JNIEnv *env, jclass type, jbyteArray path, jbyteArray model) {
    (void)type;
    Host host = HOST(env, 0);
    Bytes p = take(env, path), m = take(env, model);
    jisho_open(CTX(host), SPAN(p), SPAN(m));
    give(env, p);
    give(env, m);
    return finish(&host);
}

static jbyteArray JNICALL call(JNIEnv *env, jclass type, jlong handle, jbyteArray request, jobject progress) {
    (void)type;
    Host host = HOST(env, progress);
    Bytes r = take(env, request);
    jisho_call(CTX(host), (uint64_t)handle, SPAN(r));
    give(env, r);
    return finish(&host);
}

static void JNICALL close_connection(JNIEnv *env, jclass type, jlong handle) { (void)env; (void)type; jisho_close((uint64_t)handle); }

static jbyteArray JNICALL reader_open(JNIEnv *env, jclass type, jbyteArray library, jbyteArray det, jbyteArray rec, jbyteArray line, jbyteArray characters, jint threads) {
    (void)type;
    Host host = HOST(env, 0);
    Bytes b[5] = { take(env, library), take(env, det), take(env, rec), take(env, line), take(env, characters) };
    jisho_reader_open(CTX(host), SPAN(b[0]), SPAN(b[1]), SPAN(b[2]), SPAN(b[3]), SPAN(b[4]), threads);
    for (int i = 0; i < 5; i++) give(env, b[i]);
    return finish(&host);
}

static jbyteArray JNICALL reader_detect(JNIEnv *env, jclass type, jlong handle, jobject rgba, jint width, jint height, jfloat scale) {
    (void)type;
    Host host = HOST(env, 0);
    jisho_reader_detect(CTX(host), (uint64_t)handle, (*env)->GetDirectBufferAddress(env, rgba),
                        (size_t)(*env)->GetDirectBufferCapacity(env, rgba), (uint64_t)width, (uint64_t)height, scale);
    return finish(&host);
}

static jbyteArray JNICALL reader_read(JNIEnv *env, jclass type, jlong handle, jobject rgba, jint width, jint height, jint left, jint top, jint right, jint bottom) {
    (void)type;
    Host host = HOST(env, 0);
    jisho_reader_read(CTX(host), (uint64_t)handle, (*env)->GetDirectBufferAddress(env, rgba),
                      (size_t)(*env)->GetDirectBufferCapacity(env, rgba), (uint64_t)width, (uint64_t)height, left, top, right, bottom);
    return finish(&host);
}

static void JNICALL reader_close(JNIEnv *env, jclass type, jlong handle) { (void)env; (void)type; jisho_reader_close((uint64_t)handle); }

int32_t jisho_host_load(uint64_t vm) {
    static const JNINativeMethod methods[] = {
        { "open", "([B[B)[B", (void *)open_connection },
        { "call", "(J[BLcom/elianiva/jisholens/core/Progress;)[B", (void *)call },
        { "close", "(J)V", (void *)close_connection },
        { "readerOpen", "([B[B[B[B[BI)[B", (void *)reader_open },
        { "readerDetect", "(JLjava/nio/ByteBuffer;IIF)[B", (void *)reader_detect },
        { "readerRead", "(JLjava/nio/ByteBuffer;IIIIII)[B", (void *)reader_read },
        { "readerClose", "(J)V", (void *)reader_close },
    };
    JavaVM *java = (JavaVM *)(uintptr_t)vm;
    JNIEnv *env;
    if ((*java)->GetEnv(java, (void **)&env, JNI_VERSION_1_6) != JNI_OK) return JNI_ERR;
    jclass type = (*env)->FindClass(env, "com/elianiva/jisholens/core/Native");
    if (!type || (*env)->RegisterNatives(env, type, methods, sizeof methods / sizeof *methods) != JNI_OK) return JNI_ERR;
    return JNI_VERSION_1_6;
}
