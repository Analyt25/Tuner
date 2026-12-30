import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val signingProperties = Properties().apply {
    val file = rootProject.file("signing.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

android {
    namespace = "com.example.guitartunerchords"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.example.guitartunerchords"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (signingProperties.isNotEmpty()) {
                signingConfig = signingConfigs.create("localRelease") {
                    storeFile = rootProject.file(signingProperties.getProperty("storeFile"))
                    storePassword = signingProperties.getProperty("storePassword")
                    keyAlias = signingProperties.getProperty("keyAlias")
                    keyPassword = signingProperties.getProperty("keyPassword")
                }
            }
        }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true; buildConfig = true }
    // The piano streams directly from memory-mapped WAV entries inside the APK.
    androidResources { noCompress += "wav" }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    androidTestImplementation(composeBom)
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("androidx.navigation:navigation-compose:2.8.5")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlin:kotlin-test:2.0.21")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:rules:1.6.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

// Keep the forked JVM classpath ASCII-only: Windows/JDK test workers otherwise cannot load
// Kotlin test classes from this workspace's Cyrillic path.
val asciiTestRuntime = file("C:/work/guitar-tuner-test-runtime")
val prepareAsciiUnitTestRuntime by tasks.registering(Copy::class) {
    dependsOn("compileDebugKotlin", "compileDebugUnitTestKotlin")
    from(layout.buildDirectory.dir("tmp/kotlin-classes/debug")) { into("main") }
    from(layout.buildDirectory.dir("tmp/kotlin-classes/debugUnitTest")) { into("test") }
    into(asciiTestRuntime)
}
tasks.withType<org.gradle.api.tasks.testing.Test>().configureEach {
    dependsOn(prepareAsciiUnitTestRuntime)
    testClassesDirs = files(file("$asciiTestRuntime/test"))
    val originalClasspath = classpath
    val buildPath = layout.buildDirectory.get().asFile.absolutePath
    classpath = files(file("$asciiTestRuntime/main"), file("$asciiTestRuntime/test")) + files(originalClasspath.filter { !it.absolutePath.startsWith(buildPath) })
}
afterEvaluate {
    tasks.withType<org.gradle.api.tasks.testing.Test>().configureEach {
        val resolvedClasspath = classpath
        val buildPath = layout.buildDirectory.get().asFile.absolutePath
        testClassesDirs = files(file("$asciiTestRuntime/test"))
        classpath = files(file("$asciiTestRuntime/main"), file("$asciiTestRuntime/test")) + files(resolvedClasspath.filter { !it.absolutePath.startsWith(buildPath) })
    }
}
