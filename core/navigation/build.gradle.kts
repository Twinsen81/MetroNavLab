plugins {
    id("metronavlab.android.library.compose")
}

android {
    namespace = "com.evartem.metronavlab.core.navigation"
}

dependencies {
    implementation(platform(libs.compose.bom))
    api(libs.compose.ui)
    api(libs.nav3.runtime)
    api(libs.nav3.ui)
    api(libs.lifecycle.viewmodel.nav3)
}
