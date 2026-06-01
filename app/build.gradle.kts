plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.metro)
}

android {
    namespace = "com.evartem.metronavlab"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.evartem.metronavlab"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
    }

    buildTypes {
        debug { applicationIdSuffix = ".debug" }
        release { isMinifyEnabled = false }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlin { jvmToolchain(17) }

    buildFeatures { compose = true }
}

dependencies {
    implementation(project(":core:design"))
    implementation(project(":core:navigation"))
    implementation(project(":core:network"))
    implementation(project(":core:ui"))
    implementation(project(":feature:pokedex:api"))
    implementation(project(":feature:pokedex:impl"))
    implementation(project(":feature:moves:api"))
    implementation(project(":feature:moves:impl"))
    implementation(project(":feature:types:api"))
    implementation(project(":feature:types:impl"))
    implementation(project(":feature:evolution:api"))
    implementation(project(":feature:evolution:impl"))
    implementation(project(":feature:search:api"))
    implementation(project(":feature:search:impl"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.vm.compose)
    implementation(libs.coroutines)
    implementation(libs.okhttp.logging)
    implementation(libs.retrofit.converter.serialization)
    debugImplementation(libs.compose.ui.tooling)
}

