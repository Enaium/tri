import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.ksp)
    alias(libs.plugins.tri)
    alias(libs.plugins.vanniktech.maven.publish)
}

version = libs.versions.deep.linking.plugin.get()

tri {
    npm {
        packageName.set("@enaium/tri-plugin-deep-linking")
        description.set("TypeScript client for the Tri deep-linking plugin")
        repositoryUrl.set("https://github.com/Enaium/tri.git")
        readmeFile.set(layout.projectDirectory.file("README.md"))
    }
}

kotlin {
    jvmToolchain(25)

    jvm {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_25)
        }
    }

    android {
        namespace = "cn.enaium.tri.plugin.deeplinking"
        compileSdk = 37
        minSdk = 24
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
            api(projects.triCore)
            api(projects.triAnnotations)
            implementation(libs.cmp.deep.link)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}

dependencies {
    add("kspJvm", projects.triKsp)
    add("kspAndroid", projects.triKsp)
    add("kspMacosArm64", projects.triKsp)
    add("kspMacosX64", projects.triKsp)
    add("kspLinuxX64", projects.triKsp)
    add("kspLinuxArm64", projects.triKsp)
    add("kspMingwX64", projects.triKsp)
    add("kspIosArm64", projects.triKsp)
    add("kspIosSimulatorArm64", projects.triKsp)
}

mavenPublishing {
    publishToMavenCentral(automaticRelease = true)
    signAllPublications()

    coordinates(
        groupId = group.toString(),
        artifactId = "tri-plugin-deep-linking",
        version = project.version.toString(),
    )

    pom {
        name.set("tri-plugin-deep-linking")
        description.set("Deep-link plugin for Tri, backed by cmp-deep-link.")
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
            developerConnection.set("scm:git:ssh://git@github.com:Enaium/tri.git")
        }

        issueManagement {
            system.set("GitHub")
            url.set("https://github.com/Enaium/tri/issues")
        }
    }
}
