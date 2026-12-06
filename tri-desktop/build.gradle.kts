import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.vanniktech.maven.publish)
}

kotlin {
    jvmToolchain(21)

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

    sourceSets {
        commonMain.dependencies {
            api(projects.triCore)
            implementation(libs.saucer.kmp)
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
