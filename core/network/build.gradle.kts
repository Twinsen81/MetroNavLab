plugins {
    id("metronavlab.android.library")
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.evartem.metronavlab.core.network"
}

dependencies {
    api(libs.retrofit)
    api(libs.kotlinx.serialization.json)
    implementation(libs.coroutines)
}
