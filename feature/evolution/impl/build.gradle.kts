plugins {
    id("metronavlab.android.library.compose")
    alias(libs.plugins.metro)
}

android {
    namespace = "com.evartem.metronavlab.feature.evolution.impl"
}

dependencies {
    implementation(project(":feature:evolution:api"))
    implementation(project(":core:navigation"))
    implementation(project(":core:design"))
    implementation(project(":core:ui"))

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
}
