plugins {
    id("metronavlab.android.library.compose")
}

android {
    namespace = "com.evartem.metronavlab.core.design"
}

dependencies {
    implementation(platform(libs.compose.bom))
    api(libs.compose.material3)
    api(libs.compose.ui)
    debugImplementation(libs.compose.ui.tooling)
}
