import org.gradle.api.tasks.Copy

plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "cn.enaium.tri.examples.basic.android"
    compileSdk = 37
    compileSdkMinor = 2

    defaultConfig {
        applicationId = "cn.enaium.tri.examples.basic"
        // GeckoView 162 requires API 26+.
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }
}

val frontendProject = project(":basic:app")
val geckoAssets = tasks.register<Copy>("copyGeckoAssets") {
    dependsOn(frontendProject.tasks.named("triBuildFrontend"))
    from(frontendProject.layout.projectDirectory.dir("src/commonMain/resources"))
    into(layout.buildDirectory.dir("generated/triGeckoAssets/tri-gecko"))
}
android.sourceSets["main"].assets.srcDir(layout.buildDirectory.dir("generated/triGeckoAssets").get().asFile)
tasks.named("preBuild") { dependsOn(geckoAssets) }

dependencies {
    implementation(projects.basic.app)
    implementation(libs.geckoview)
}
