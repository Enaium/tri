plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "cn.enaium.tri.examples.tiny.android"
    compileSdk = 37

    defaultConfig {
        applicationId = "cn.enaium.tri.examples.tiny"
        minSdk = 24
        targetSdk = 36
    }
}

dependencies {
    implementation(projects.tiny.app)
}
