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
        languageVersion.set(JavaLanguageVersion.of(21))
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
    }
    sourceSets.main {
        // The source of truth lives in the published tri Gradle plugin. This bridge makes the
        // plugin available to the root build's plugin projects without a Maven bootstrap step.
        kotlin.srcDir("../tri-gradle-plugin/src/npmPlugin/kotlin")
        kotlin.srcDir("../tri-codegen/src/main/kotlin")
    }
}

dependencies {
    compileOnly(gradleApi())
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")
}

gradlePlugin {
    plugins {
        create("triPluginNpm") {
            id = "cn.enaium.tri.plugin"
            implementationClass = "cn.enaium.tri.gradle.TriPluginNpmPlugin"
            displayName = "Tri Plugin Packaging"
            description = "Copies Tri plugin KSP schemas and generates, builds and packs npm clients."
        }
    }
}
