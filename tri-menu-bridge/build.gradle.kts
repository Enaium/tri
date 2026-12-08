plugins {
    alias(libs.plugins.kotlin.multiplatform)
}

kotlin {
    macosArm64 {
        binaries {
            sharedLib {
                baseName = "tri_menu_bridge"
            }
        }
    }
    mingwX64 {
        binaries {
            sharedLib {
                baseName = "tri_menu_bridge"
            }
        }
    }
    macosX64 {
        binaries {
            sharedLib {
                baseName = "tri_menu_bridge"
            }
        }
    }
    linuxX64 {
        binaries {
            sharedLib {
                baseName = "tri_menu_bridge"
            }
        }
    }
    linuxArm64 {
        binaries {
            sharedLib {
                baseName = "tri_menu_bridge"
            }
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(libs.kotlinx.serialization.json)
        }
        val commonMain by getting {
            kotlin.srcDir("src/menuEngine/kotlin")
        }
        val mingwX64Main by getting {
            kotlin.srcDir("src/menuEngine/mingw")
            kotlin.srcDir("src/bridgeMingw/kotlin")
        }
        val linuxX64Main by getting {
            kotlin.srcDir("src/menuEngine/linux")
            kotlin.srcDir("src/bridgeLinux/kotlin")
        }
        val linuxArm64Main by getting {
            kotlin.srcDir("src/menuEngine/linux")
            kotlin.srcDir("src/bridgeLinux/kotlin")
        }
    }
}
