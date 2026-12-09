plugins {
    alias(libs.plugins.kotlin.jvm)
    `java-gradle-plugin`
    alias(libs.plugins.vanniktech.maven.publish)
}

// The Gradle plugin ships independently of the framework runtime so packaging and build-plugin
// fixes can be released without changing the runtime version.
version = libs.versions.tri.gradle.plugin.get()

kotlin {
    jvmToolchain(25)
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_25)
    }
    sourceSets.main {
        kotlin.srcDir("src/npmPlugin/kotlin")
    }
}

dependencies {
    implementation(projects.triCodegen)
    implementation(libs.kotlinx.serialization.json)
    implementation("org.apache.xmlgraphics:batik-transcoder:1.19")
    implementation("org.apache.xmlgraphics:batik-codec:1.19")
}

tasks.processResources {
    from(rootProject.layout.projectDirectory.file("logo.svg")) {
        into("cn/enaium/tri/gradle")
    }
}

gradlePlugin {
    plugins {
        create("tri") {
            id = "cn.enaium.tri"
            implementationClass = "cn.enaium.tri.gradle.TriPlugin"
            displayName = "Tri Gradle Plugin"
            description = "Builds the Tri frontend, generates TypeScript bindings and embeds web resources."
        }
        create("triPluginNpm") {
            id = "cn.enaium.tri.plugin"
            implementationClass = "cn.enaium.tri.gradle.TriPluginNpmPlugin"
            displayName = "Tri Plugin Packaging"
            description = "Copies Tri plugin KSP schemas and generates, builds and packs npm clients."
        }
    }
}

mavenPublishing {
    publishToMavenCentral(automaticRelease = true)
    signAllPublications()

    coordinates(
        groupId = group.toString(),
        artifactId = "tri-gradle-plugin",
        version = project.version.toString(),
    )

    pom {
        name.set("tri-gradle-plugin")
        description.set("Gradle plugin that builds Tri frontends, generates TypeScript bindings, and embeds web resources.")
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
