plugins {
    alias(libs.plugins.kotlin.jvm)
    `java-test-fixtures`
}

kotlin {
    jvmToolchain(17)
    compilerOptions {
        freeCompilerArgs.add("-Xexplicit-backing-fields")
    }
}

dependencies {
    api(project(":common:domain"))
    api(project(":collection:entity"))
    implementation(libs.javax.inject)
    implementation(libs.kotlinx.coroutines.core)

    testImplementation(libs.junit)

    // 다른 feature 테스트가 함께 쓰는 가짜 저장소(RecordingCutsceneCollectionRepository)
    testFixturesImplementation(libs.kotlinx.coroutines.core)
}
