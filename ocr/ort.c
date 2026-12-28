/* Runs the three OCR models through ONNX Runtime's C API. The library comes from the host at run
 * time: the Android app ships it, and a test names a file. */
#include <dlfcn.h>
#include <stdint.h>
#include <stdlib.h>
#include <string.h>

/* The API is a table of functions whose order never changes, so the few that this file calls need
 * their positions and not ONNX Runtime's 600 KB of headers. */
enum {
    GetErrorMessage = 2,
    CreateEnv = 3,
    DisableTelemetryEvents = 6,
    CreateSessionFromArray = 8,
    Run = 9,
    CreateSessionOptions = 10,
    SetSessionLogSeverityLevel = 22,
    SetSessionGraphOptimizationLevel = 23,
    SetIntraOpNumThreads = 24,
    CreateTensorWithDataAsOrtValue = 49,
    GetTensorMutableData = 51,
    GetTensorShapeElementCount = 64,
    GetTensorTypeAndShape = 65,
    CreateCpuMemoryInfo = 69,
    ReleaseEnv = 92,
    ReleaseStatus = 93,
    ReleaseMemoryInfo = 94,
    ReleaseSession = 95,
    ReleaseValue = 96,
    ReleaseTensorTypeAndShapeInfo = 99,
    ReleaseSessionOptions = 100,
};
enum { API_VERSION = 17, FLOAT = 1, UINT8 = 2, INT64 = 7, BOOL = 9, LOG_ERROR = 3, OPTIMIZE_ALL = 99 };

typedef struct { const void *(*api)(uint32_t); const char *(*version)(void); } ApiBase;
typedef struct { void *const *api; void *env, *memory, *det, *rec, *line; } Engine;
typedef struct { char *text; size_t size; } Message;

/* Every call answers NULL or a status that describes the failure. */
#define CALL(api, name, params, ...) ((void *(*) params)(api)[name])(__VA_ARGS__)
#define FREE(api, name, value) do { if (value) ((void (*)(void *))(api)[name])(value); } while (0)

static void say(Message m, const char *text) {
    if (!m.size) return;
    strncpy(m.text, text, m.size - 1);
    m.text[m.size - 1] = 0;
}

/* True after a failure, whose reason it puts in `m`. */
static int failed(void *const *api, void *status, Message m) {
    if (!status) return 0;
    say(m, ((const char *(*)(void *))api[GetErrorMessage])(status));
    FREE(api, ReleaseStatus, status);
    return 1;
}

static void *session(Engine *e, const uint8_t *model, size_t size, int threads, Message m) {
    void *options = 0, *made = 0;
    void *const *api = e->api;
    if (failed(api, CALL(api, CreateSessionOptions, (void **), &options), m)) return 0;
    if (!failed(api, CALL(api, SetIntraOpNumThreads, (void *, int), options, threads), m) &&
        !failed(api, CALL(api, SetSessionGraphOptimizationLevel, (void *, int), options, OPTIMIZE_ALL), m) &&
        /* The models make it warn about dozens of unused constants on every start. */
        !failed(api, CALL(api, SetSessionLogSeverityLevel, (void *, int), options, LOG_ERROR), m) &&
        failed(api, CALL(api, CreateSessionFromArray, (void *, const void *, size_t, void *, void **), e->env, model, size, options, &made), m))
        made = 0;
    FREE(api, ReleaseSessionOptions, options);
    return made;
}

void jisho_ocr_close(uint64_t engine) {
    Engine *e = (Engine *)(uintptr_t)engine;
    if (!e) return;
    FREE(e->api, ReleaseSession, e->det);
    FREE(e->api, ReleaseSession, e->rec);
    FREE(e->api, ReleaseSession, e->line);
    FREE(e->api, ReleaseMemoryInfo, e->memory);
    FREE(e->api, ReleaseEnv, e->env);
    free(e);
}

/* `library` ends in a NUL byte. Answers 0 after a failure. */
uint64_t jisho_ocr_open(const uint8_t *library, size_t library_size, const uint8_t *det, size_t det_size,
                        const uint8_t *rec, size_t rec_size, const uint8_t *line, size_t line_size,
                        int32_t threads, uint8_t *text, size_t text_size) {
    Message m = {(char *)text, text_size};
    (void)library_size;
    void *handle = dlopen((const char *)library, RTLD_NOW | RTLD_LOCAL);
    if (!handle) { const char *why = dlerror(); say(m, why ? why : "ONNX Runtime did not load"); return 0; }
    const ApiBase *(*base)(void) = (const ApiBase *(*)(void))dlsym(handle, "OrtGetApiBase");
    void *const *api = base ? base()->api(API_VERSION) : 0;
    if (!api) { say(m, "this ONNX Runtime has no C API"); return 0; }
    Engine *e = calloc(1, sizeof *e);
    if (!e) { say(m, "out of memory"); return 0; }
    e->api = api;
    if (failed(api, CALL(api, CreateEnv, (int, const char *, void **), LOG_ERROR, "jisho", &e->env), m) ||
        failed(api, CALL(api, DisableTelemetryEvents, (void *), e->env), m) ||
        failed(api, CALL(api, CreateCpuMemoryInfo, (int, int, void **), 0, 0, &e->memory), m) ||
        !(e->det = session(e, det, det_size, threads, m)) ||
        /* Several threads each read a line, so one line stays on the thread that asks for it. */
        !(e->rec = session(e, rec, rec_size, 1, m)) || !(e->line = session(e, line, line_size, 1, m))) {
        jisho_ocr_close((uint64_t)(uintptr_t)e);
        return 0;
    }
    return (uint64_t)(uintptr_t)e;
}

/* A tensor over memory that the caller keeps. */
static void *tensor(Engine *e, void *data, size_t size, int type, const int64_t *shape, size_t rank, Message m) {
    void *value = 0;
    void *status = CALL(e->api, CreateTensorWithDataAsOrtValue, (void *, void *, size_t, const int64_t *, size_t, int, void **),
                        e->memory, data, size, shape, rank, type, &value);
    return failed(e->api, status, m) ? 0 : value;
}

static int run(Engine *e, void *model, const char *const *names, void **inputs, size_t count, const char *output, void **result, Message m) {
    for (size_t i = 0; i < count; i++) if (!inputs[i]) return 0;
    return !failed(e->api, CALL(e->api, Run, (void *, void *, const char *const *, void *const *, size_t, const char *const *, size_t, void **),
                                model, 0, names, inputs, count, &output, 1, result), m);
}

/* Fills `map`, `th` rows of `tw`, with how likely each point belongs to a line. Answers 1, or 0 after a failure. */
int32_t jisho_ocr_detect(uint64_t engine, const uint8_t *rgba, size_t rgba_size, int64_t width, int64_t height,
                         int64_t tw, int64_t th, float *map, size_t map_size, uint8_t *text, size_t text_size) {
    Engine *e = (Engine *)(uintptr_t)engine;
    Message m = {(char *)text, text_size};
    int64_t size[] = {th, tw}, page[] = {1, height, width, 4}, two = 2, out[] = {1, 1, th, tw};
    const char *names[] = {"image", "size"};
    void *inputs[] = {tensor(e, (void *)rgba, rgba_size, UINT8, page, 4, m), tensor(e, size, sizeof size, INT64, &two, 1, m)};
    void *result = tensor(e, map, map_size * sizeof *map, FLOAT, out, 4, m);
    int ok = result && run(e, e->det, names, inputs, 2, "fetch_name_0", &result, m);
    for (int i = 0; i < 2; i++) FREE(e->api, ReleaseValue, inputs[i]);
    FREE(e->api, ReleaseValue, result);
    return ok;
}

/* Cuts the box out of the page into `strip`, `sw` columns wide, and puts the best class of each step
 * in `labels`. Answers how many steps there are, or -1 after a failure. */
int64_t jisho_ocr_read(uint64_t engine, const uint8_t *rgba, size_t rgba_size, int64_t width, int64_t height,
                       int64_t left, int64_t top, int64_t right, int64_t bottom, int32_t vertical, int64_t drawn,
                       float *strip, size_t strip_size, int64_t sw, int64_t sh, int64_t *labels, size_t labels_size,
                       uint8_t *text, size_t text_size) {
    Engine *e = (Engine *)(uintptr_t)engine;
    void *const *api = e->api;
    Message m = {(char *)text, text_size};
    int64_t page[] = {1, height, width, 4}, two = 2, eight = 8, shape[] = {1, 3, sh, sw};
    int64_t starts[] = {top, left}, ends[] = {bottom, right}, pads[] = {0, 0, 0, 0, 0, 0, 0, sw - drawn};
    int64_t size[] = {vertical ? drawn : sh, vertical ? sh : drawn};
    uint8_t turned = vertical != 0;
    const char *names[] = {"image", "starts", "ends", "size", "vertical", "pads"}, *x = "x";
    void *inputs[] = {
        tensor(e, (void *)rgba, rgba_size, UINT8, page, 4, m), tensor(e, starts, sizeof starts, INT64, &two, 1, m),
        tensor(e, ends, sizeof ends, INT64, &two, 1, m), tensor(e, size, sizeof size, INT64, &two, 1, m),
        tensor(e, &turned, 1, BOOL, 0, 0, m), tensor(e, pads, sizeof pads, INT64, &eight, 1, m),
    };
    void *line = tensor(e, strip, strip_size * sizeof *strip, FLOAT, shape, 4, m), *best = 0, *info = 0;
    int64_t steps = -1;
    size_t count = 0;
    int64_t *data = 0;
    if (line && run(e, e->line, names, inputs, 6, "line", &line, m) &&
        run(e, e->rec, &x, &line, 1, "fetch_name_0", &best, m) &&
        !failed(api, CALL(api, GetTensorTypeAndShape, (void *, void **), best, &info), m) &&
        !failed(api, CALL(api, GetTensorShapeElementCount, (void *, size_t *), info, &count), m) &&
        !failed(api, CALL(api, GetTensorMutableData, (void *, void **), best, (void **)&data), m)) {
        if (count <= labels_size) { memcpy(labels, data, count * sizeof *data); steps = (int64_t)count; }
        else say(m, "the recognizer answered more steps than a line has columns");
    }
    for (int i = 0; i < 6; i++) FREE(api, ReleaseValue, inputs[i]);
    FREE(api, ReleaseTensorTypeAndShapeInfo, info);
    FREE(api, ReleaseValue, best);
    FREE(api, ReleaseValue, line);
    return steps;
}
