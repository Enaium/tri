import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.embedresource)
    alias(libs.plugins.tri)
}

kotlin {
    jvmToolchain(25)

    android {
        namespace = "cn.enaium.tri.examples.tiny"
        compileSdk = 37
        minSdk = 24
    }

    jvm {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_25)
        }

        @OptIn(ExperimentalKotlinGradlePluginApi::class)
        mainRun {
            mainClass.set("cn.enaium.tri.examples.tiny.MainKt")
        }
    }

    listOf(macosArm64(), macosX64(), linuxX64(), linuxArm64(), mingwX64()).forEach { target ->
        target.binaries.executable {
            entryPoint = "cn.enaium.tri.examples.tiny.main"
        }
    }

    iosArm64 {
        binaries.framework {
            baseName = "Tiny"
            isStatic = true
        }
    }

    iosSimulatorArm64 {
        binaries.framework {
            baseName = "Tiny"
            isStatic = true
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(libs.tri.core)
        }
        androidMain.dependencies {
            api(libs.tri.android)
        }
        iosMain.dependencies {
            implementation(libs.tri.ios)
        }

        for (target in listOf(
            "jvmMain",
            "macosArm64Main",
            "macosX64Main",
            "linuxX64Main",
            "linuxArm64Main",
            "mingwX64Main",
        )) {
            getByName(target).apply {
                kotlin.srcDir("src/desktopMain/kotlin")
                dependencies { implementation(libs.tri.desktop) }
            }
        }
    }
}

embedres {
    packageName.set("cn.enaium.tri.examples.tiny.assets")
    sourceDirectory.set(layout.projectDirectory.dir("src/commonMain/resources"))
}

tasks.withType<JavaExec>().configureEach {
    jvmArgs("--enable-native-access=ALL-UNNAMED")
    if (System.getProperty("os.name").startsWith("Mac")) jvmArgs("-XstartOnFirstThread")
}

tri {
    packaging {
        appName.set("Tri Tiny")
        appId.set("cn.enaium.tri.examples.tiny")
        version.set("1.0.0")
        mainClass.set("cn.enaium.tri.examples.tiny.MainKt")
        icon.set(layout.projectDirectory.file("../logo.svg"))
    }
}
