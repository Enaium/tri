plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.vanniktech.maven.publish)
}

kotlin {
    jvmToolchain(21)
    android {
        namespace = "cn.enaium.tri.android"
        compileSdk = 37
        minSdk = 24
    }

    sourceSets {
        androidMain.dependencies {
            api(projects.triCore)
            api(libs.androidx.activity)
            implementation(libs.androidx.webkit)
        }
    }
}

mavenPublishing {
    publishToMavenCentral(automaticRelease = true)
    signAllPublications()

    coordinates(
        groupId = group.toString(),
        artifactId = "tri-android",
        version = project.version.toString(),
    )

    pom {
        name.set("tri-android")
        description.set("Tri Android runtime backed by AndroidX WebKit.")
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
