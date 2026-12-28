plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    jvmToolchain(17)
}

// Plain JVM module, so its tests run the core on this computer.
dependencies {
    api(libs.kotlinx.serialization.json)

    testImplementation(kotlin("test"))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
    // Carries ONNX Runtime for this computer.
    testRuntimeOnly(libs.onnxruntime.jvm)
}

/**
 * Builds the core for [platform]. The script knows whether a source changed. The task declares no
 * outputs, because Gradle would delete a library that the script built before Gradle ran.
 */
fun nativeLibrary(name: String, platform: String) = tasks.register<Exec>(name) {
    workingDir(rootProject.projectDir)
    commandLine("bindings/build.sh", platform)
}
val hostLibrary = nativeLibrary("hostLibrary", "host")
nativeLibrary("androidLibrary", "android")

val tokenizerModel = tasks.register<Exec>("tokenizerModel") {
    inputs.dir(rootProject.file("core/tools"))
    outputs.file(rootProject.file("core/build/ipadic.bin"))
    commandLine(rootProject.file("core/tools/model.sh").path)
}

tasks.test {
    useJUnitPlatform()
    dependsOn(tokenizerModel, hostLibrary)
    inputs.file(layout.buildDirectory.file("host/libjisho.so"))
    systemProperty("jisho.library", layout.buildDirectory.file("host/libjisho.so").get().asFile.path)
    systemProperty("jisho.model", rootProject.file("core/build/ipadic.bin").path)
    systemProperty("jisho.pictures", rootProject.file("ocr/testdata").path)
    systemProperty("jisho.ocr", rootProject.file("apps/android/src/main/assets/ocr").path)
}
