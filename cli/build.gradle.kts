plugins {
    alias(libs.plugins.kotlin.jvm)
    application
}

kotlin {
    jvmToolchain(17)
}

application {
    mainClass.set("com.elianiva.jisholens.dictionary.cli.MainKt")
    applicationName = "jisho-dict"
}

dependencies {
    implementation(project(":dictionary"))
    implementation(testFixtures(project(":dictionary")))
}
