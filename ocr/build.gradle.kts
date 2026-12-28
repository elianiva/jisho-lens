plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin {
    jvmToolchain(17)
}

// Pure JVM module, like :dictionary, so the OCR pipeline runs in unit tests on the
// desktop ONNX Runtime. The app supplies the Android runtime, which has the same API.
dependencies {
    compileOnly(libs.onnxruntime.jvm)

    testImplementation(kotlin("test"))
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.onnxruntime.jvm)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.test {
    useJUnitPlatform()
    // The models live in the app's assets, where the APK picks them up.
    systemProperty("ocr.models", rootProject.file("apps/android/src/main/assets/ocr").absolutePath)
}
