import cn.enaium.resources.compressor.CompressionAlgorithm
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinNativeLink

// Optional Linux aarch64 sysroot used when cross-linking the native executable from macOS.
val linuxArm64Sysroot = providers.gradleProperty("tri.linuxArm64Sysroot").orNull

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.embedresource)
    alias(libs.plugins.tri)
}


kotlin {
    jvmToolchain(25)

    android {
        namespace = "cn.enaium.tri.examples.todo"
        compileSdk = 37
        minSdk = 24
    }

    jvm {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_25)
        }

        @OptIn(ExperimentalKotlinGradlePluginApi::class)
        mainRun {
            mainClass.set("cn.enaium.tri.examples.todo.DesktopKt")
        }
    }

    tasks.withType<JavaExec>().configureEach {
        jvmArgs("--enable-native-access=ALL-UNNAMED")
    }

    macosArm64 {
        binaries {
            executable {
                entryPoint = "cn.enaium.tri.examples.todo.main"
            }
        }
    }

    macosX64 {
        binaries {
            executable {
                entryPoint = "cn.enaium.tri.examples.todo.main"
            }
        }
    }

    linuxX64 {
        binaries {
            executable {
                entryPoint = "cn.enaium.tri.examples.todo.main"
            }
        }
    }

    linuxArm64 {
        binaries {
            executable {
                entryPoint = "cn.enaium.tri.examples.todo.main"
                linuxArm64Sysroot?.let {
                    linkerOpts("-L$it/usr/lib64", "-Bdynamic", "-lstdc++", "-lgcc_s")
                }
            }
        }
    }

    mingwX64()
    iosArm64 {
        binaries.framework {
            baseName = "TodoApp"
            isStatic = true
        }
    }

    iosSimulatorArm64 {
        binaries.framework {
            baseName = "TodoApp"
            isStatic = true
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(projects.todo.api)
            implementation(libs.tri.core)
        }
        androidMain.dependencies {
            api(libs.tri.android)
            implementation(libs.androidx.core)
        }
        iosMain.dependencies {
            implementation(libs.tri.ios)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
        }

        // Shared desktop sources are compiled into each desktop target. Using srcDir instead
        // of a synthetic source set keeps the default iOS/native hierarchy intact.
        for (target in listOf("jvmMain", "macosArm64Main", "macosX64Main", "linuxX64Main", "linuxArm64Main", "mingwX64Main")) {
            val sourceSet = getByName(target)
            sourceSet.kotlin.srcDir("src/desktopMain/kotlin")
            sourceSet.dependencies {
                implementation(libs.tri.desktop)
            }
        }
        for (target in listOf("linuxX64Main", "linuxArm64Main")) {
            getByName(target).kotlin.srcDir("src/linuxDesktopMain/kotlin")
        }
    }
}

embedres {
    packageName.set("cn.enaium.tri.examples.todo.assets")
    sourceDirectory.set(layout.projectDirectory.dir("src/commonMain/resources"))
    compression {
        algorithm.set(CompressionAlgorithm.ZLIB)
    }
}

tri {
    generateTypesFrom(":todo:api")
    frontend {
        packageManager.set("npm")
    }
    packaging {
        appName.set("Tri Todo")
        appId.set("cn.enaium.tri.examples.todo")
        version.set("1.0.0")
        mainClass.set("cn.enaium.tri.examples.todo.DesktopKt")
        icon.set(layout.projectDirectory.file("../logo.svg"))
    }
}

// The Linux arm64 native dependency is built with a newer libstdc++/glibc than
// Kotlin/Native's bundled GCC 8.3 sysroot. Cross-linking therefore needs the target
// sysroot's modern C++ runtime after K/N's own linker flags.
tasks.withType<KotlinNativeLink>().configureEach {
    if (target == "linux_arm64") {
        linuxArm64Sysroot?.let { sysroot ->
            toolOptions.freeCompilerArgs.add(
                "-Xoverride-konan-properties=linkerKonanFlags.linux_arm64=" +
                    "-Bstatic -lstdc++ -Bdynamic -ldl -lm -lpthread " +
                    "--defsym __cxa_demangle=Konan_cxa_demangle " +
                    "-L$sysroot/usr/lib64 --no-as-needed " +
                    "$sysroot/usr/lib64/libstdc++.a " +
                    "$sysroot/usr/lib64/libstdc++.so " +
                    "$sysroot/usr/lib64/libgcc_s.so.1 " +
                    "$sysroot/usr/lib64/libc.so.6 " +
                    "$sysroot/usr/lib64/libgcc.a",
            )
        }
    }
}

tasks.withType<JavaExec>().configureEach {
    if (name == "jvmRun" && System.getProperty("os.name").startsWith("Mac")) {
        jvmArgs("-XstartOnFirstThread")
    }
}
