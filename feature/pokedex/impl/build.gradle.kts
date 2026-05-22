plugins {
    id("metronavlab.android.library.compose")
    alias(libs.plugins.metro)
}

android {
    namespace = "com.evartem.metronavlab.feature.pokedex.impl"
}

dependencies {
    implementation(project(":feature:pokedex:api"))
    implementation(project(":feature:moves:api"))
    implementation(project(":feature:types:api"))
    implementation(project(":feature:evolution:api"))
    implementation(project(":core:navigation"))
    implementation(project(":core:network"))
    implementation(project(":core:design"))
    implementation(project(":core:ui"))

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.coroutines)

    debugImplementation(libs.compose.ui.tooling)
}
