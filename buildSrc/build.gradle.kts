plugins {
    kotlin("jvm") version "2.4.21"
    kotlin("plugin.serialization") version "2.4.21"
    `java-gradle-plugin`
}

repositories {
    mavenCentral()
    gradlePluginPortal()
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(25))
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_25)
    }
    sourceSets.main {
        // The source of truth lives in the published tri Gradle plugin. This bridge makes the
        // plugin available to the root build's plugin projects without a Maven bootstrap step.
        kotlin.srcDir("../tri-gradle-plugin/src/main/kotlin")
        kotlin.srcDir("../tri-codegen/src/main/kotlin")
    }
}

dependencies {
    compileOnly(gradleApi())
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")
    implementation("org.apache.xmlgraphics:batik-transcoder:1.19")
    implementation("org.apache.xmlgraphics:batik-codec:1.19")
}

gradlePlugin {
    plugins {
        create("tri") {
            id = "cn.enaium.tri"
            implementationClass = "cn.enaium.tri.gradle.TriPlugin"
            displayName = "Tri Gradle Plugin"
            description = "Builds the Tri frontend, generates TypeScript bindings and embeds web resources."
        }
    }
}

tasks.processResources {
    // Packaging templates are loaded as classpath resources by the plugin tasks. buildSrc compiles
    // the plugin sources directly, so copy the same resources into its runtime classpath.
    from("../tri-gradle-plugin/src/main/resources")
    from("../logo.svg") {
        into("cn/enaium/tri/gradle")
    }
}
