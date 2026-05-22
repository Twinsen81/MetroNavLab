plugins {
    id("metronavlab.kotlin.jvm.library")
}

dependencies {
    api(libs.nav3.runtime)
    api(libs.kotlinx.serialization.json)
}
