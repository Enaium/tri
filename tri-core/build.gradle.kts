plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.vanniktech.maven.publish)
}

kotlin {
    jvmToolchain(21)
    jvm()
    android {
        namespace = "cn.enaium.tri.core"
        compileSdk = 36
        minSdk = 24
    }
    macosArm64()
    macosX64()
    linuxX64()
    linuxArm64()
    mingwX64()
    iosArm64()
    iosSimulatorArm64()
    iosX64()

    sourceSets {
        commonMain.dependencies {
            api(libs.kotlinx.serialization.json)
            api(libs.kotlinx.coroutines.core)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}

mavenPublishing {
    publishToMavenCentral(automaticRelease = true)
    signAllPublications()

    coordinates(
        groupId = group.toString(),
        artifactId = "tri-core",
        version = project.version.toString(),
    )

    pom {
        name.set("tri-core")
        description.set("Kotlin Multiplatform core runtime for Tri: resources, RPC, events, and web view contracts.")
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
