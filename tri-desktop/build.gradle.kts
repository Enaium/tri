import org.gradle.language.jvm.tasks.ProcessResources
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.vanniktech.maven.publish)
}

kotlin {
    jvmToolchain(25)

    jvm {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_25)
        }
    }

    macosArm64()
    macosX64()
    linuxX64()
    linuxArm64()
    mingwX64()

    sourceSets {
        commonMain.dependencies {
            api(projects.triCore)
            implementation(libs.saucer.kmp)
        }
        val mingwX64Main by getting {
            kotlin.srcDir("../tri-menu-bridge/src/menuEngine/kotlin")
            kotlin.srcDir("../tri-menu-bridge/src/menuEngine/mingw")
        }
        sourceSets.matching { it.name == "linuxMain" }.configureEach {
            kotlin.srcDir("../tri-menu-bridge/src/menuEngine/kotlin")
            kotlin.srcDir("../tri-menu-bridge/src/menuEngine/linux")
        }
    }
}

val macosBridgeOutput = layout.buildDirectory.dir("native/macos")

if (System.getProperty("os.name").startsWith("Mac")) {
    val bridgeProject = project(":tri-menu-bridge")
    val lipoMacosMenuBridge = tasks.register<Exec>("lipoMacosMenuBridge") {
        dependsOn(
            ":tri-menu-bridge:linkReleaseSharedMacosArm64",
            ":tri-menu-bridge:linkReleaseSharedMacosX64",
        )
        val arm64 = bridgeProject.layout.buildDirectory.file("bin/macosArm64/releaseShared/libtri_menu_bridge.dylib")
        val x64 = bridgeProject.layout.buildDirectory.file("bin/macosX64/releaseShared/libtri_menu_bridge.dylib")
        val output = macosBridgeOutput.get().file("tri-menu-bridge.dylib").asFile
        inputs.files(arm64, x64)
        outputs.file(output)
        doFirst { output.parentFile.mkdirs() }
        commandLine(
            "lipo",
            "-create",
            arm64.get().asFile.absolutePath,
            x64.get().asFile.absolutePath,
            "-output",
            output.absolutePath,
        )
    }

    tasks.named<ProcessResources>("jvmProcessResources") {
        dependsOn(
            lipoMacosMenuBridge,
            ":tri-menu-bridge:linkReleaseSharedMingwX64",
            ":tri-menu-bridge:linkReleaseSharedLinuxX64",
            ":tri-menu-bridge:linkReleaseSharedLinuxArm64",
        )
        from(macosBridgeOutput) { into("macos") }
        from(bridgeProject.layout.buildDirectory.dir("bin/mingwX64/releaseShared")) {
            include("tri_menu_bridge.dll")
            rename { "tri-menu-bridge.dll" }
            into("windows")
        }
        from(bridgeProject.layout.buildDirectory.dir("bin/linuxX64/releaseShared")) {
            include("libtri_menu_bridge.so")
            rename { "tri-menu-bridge.so" }
            into("linux-x64")
        }
        from(bridgeProject.layout.buildDirectory.dir("bin/linuxArm64/releaseShared")) {
            include("libtri_menu_bridge.so")
            rename { "tri-menu-bridge.so" }
            into("linux-arm64")
        }
    }
}

mavenPublishing {
    publishToMavenCentral(automaticRelease = true)
    signAllPublications()

    coordinates(
        groupId = group.toString(),
        artifactId = "tri-desktop",
        version = project.version.toString(),
    )

    pom {
        name.set("tri-desktop")
        description.set("Tri desktop runtime backed by saucer-kmp on the JVM and Kotlin/Native.")
        url.set("https://github.com/Enaium/tri")
        inceptionYear.set("2026")

        licenses {
            license {
                name.set("MIT")
                url.set("https://opensource.org/license/mit")
                distribution.set("repo")
            }
        }

        developers {
            developer {
                id.set("Enaium")
                name.set("Enaium")
                url.set("https://github.com/Enaium")
            }
        }

        scm {
            url.set("https://github.com/Enaium/tri")
            connection.set("scm:git:git@github.com:Enaium/tri.git")
            developerConnection.set("scm:git:git@github.com:Enaium/tri.git")
        }

        issueManagement {
            system.set("GitHub")
            url.set("https://github.com/Enaium/tri/issues")
        }
    }
}
