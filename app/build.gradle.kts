buildscript { dependencies { classpath("com.squareup:javapoet:1.13.0") } }
plugins {
    id("com.android.application") version "8.9.1"
    id("org.jetbrains.kotlin.android") version "2.0.21"
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.21"
}
android {
    namespace = "app.kanavi.recovered"
    compileSdk = 36
    defaultConfig {
        applicationId = "app.kanavi.recovered"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "recovered"
    }
    buildFeatures { compose = true }
    androidResources { noCompress += listOf("wav", "mp3") }
}
dependencies {
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.material3:material3:1.3.1")
    testImplementation("junit:junit:4.13.2")
    implementation("com.google.guava:guava:33.0.0-android")
}

configurations.configureEach {
    resolutionStrategy.eachDependency {
        if (requested.name != "material-ripple" && requested.name != "material-ripple-android" && requested.group.startsWith("androidx.compose.") && requested.version == "1.7.0") useVersion("1.7.2")
        if (requested.group == "androidx.lifecycle" && requested.version == "2.8.3") useVersion("2.8.7")
        if (requested.group == "org.jetbrains.kotlinx" && requested.name.startsWith("kotlinx-coroutines") && requested.version == "1.7.3") useVersion("1.9.0")
        if (requested.group == "org.jetbrains.kotlin" && requested.name.startsWith("kotlin-stdlib-jdk") && requested.version == "1.8.20") useVersion("1.9.20")
        if (requested.name == "annotation-experimental" && requested.version == "1.4.0") useVersion("1.4.1")
    }
}


kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_1_8) } }
