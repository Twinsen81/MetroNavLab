plugins {
    id("metronavlab.android.library.compose")
}

android {
    namespace = "com.evartem.metronavlab.core.ui"
}

dependencies {
    implementation(platform(libs.compose.bom))
    api(libs.compose.material3)
    api(libs.compose.ui)
    api(libs.coil.compose)
    api(libs.lifecycle.viewmodel)
    api(libs.lifecycle.vm.compose)
    implementation(libs.coil.network.okhttp)
}
