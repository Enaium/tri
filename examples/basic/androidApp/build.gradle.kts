plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "cn.enaium.tri.examples.basic.android"
    compileSdk = 37

    defaultConfig {
        applicationId = "cn.enaium.tri.examples.basic"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }
}

dependencies {
    implementation(project(":basic:app"))
}
