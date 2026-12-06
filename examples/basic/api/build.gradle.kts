import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.android.kmp.library)
}


kotlin {
    jvmToolchain(21)

    android {
        namespace = "cn.enaium.tri.examples.basic.api"
        compileSdk = 37
        minSdk = 24
    }

    jvm {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_21)
        }
    }

    macosArm64()
    macosX64()
    linuxX64()
    linuxArm64()
    mingwX64()
    iosArm64()
    iosSimulatorArm64()

    sourceSets {
        commonMain.dependencies {
            api(libs.tri.annotations)
            api(libs.tri.core)
            api(libs.kotlinx.serialization.json)
        }
    }
}

dependencies {
    add("kspJvm", libs.tri.ksp)
    add("kspAndroid", libs.tri.ksp)
    add("kspMacosArm64", libs.tri.ksp)
    add("kspMacosX64", libs.tri.ksp)
    add("kspLinuxX64", libs.tri.ksp)
    add("kspLinuxArm64", libs.tri.ksp)
    add("kspMingwX64", libs.tri.ksp)
    add("kspIosArm64", libs.tri.ksp)
    add("kspIosSimulatorArm64", libs.tri.ksp)
}
