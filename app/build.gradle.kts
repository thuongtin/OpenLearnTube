plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}
// On-device captions run the CrispASR command line runner in its own process. It is built from a
// pinned source tree by tools/build-crispasr.sh; pass -Polt.crispasr=off to build without it (the
// app then hides on-device captions). Every build carries the arm64 runner; debug builds add
// x86_64 so the emulators in CI run the real runner. A release on an x86_64 device still installs
// (lib/x86_64 holds androidx's own library) and simply does not offer on-device captions.
val crispasrEnabled = providers.gradleProperty("olt.crispasr").orNull != "off"
val crispasrRunners = mapOf("main" to "arm64-v8a", "debug" to "x86_64")
fun crispasrJniLibs(abi: String) = layout.buildDirectory.dir("crispasr/$abi")

android {
    namespace = "org.openlearntube"; compileSdk = 36
    ndkVersion = "28.2.13676358"
    defaultConfig {
        applicationId = "org.openlearntube.android"; minSdk = 24; targetSdk = 35
        versionCode = 1; versionName = "0.1.0-alpha"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    sourceSets.getByName("androidTest").assets.srcDir("$projectDir/schemas")
    buildFeatures { compose = true }
    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    packaging {
        resources.excludes += setOf("META-INF/DEPENDENCIES", "META-INF/INDEX.LIST")
        // The runner is executed from nativeLibraryDir, so the installer must extract it.
        jniLibs.useLegacyPackaging = true
    }
    if (crispasrEnabled) crispasrRunners.forEach { (set, abi) -> sourceSets.getByName(set).jniLibs.srcDir(crispasrJniLibs(abi)) }
    // The app pins its own language (AppLanguage.kt), so a bundle must keep every language with it.
    bundle { language { enableSplit = false } }
}
ksp { arg("room.schemaLocation", "$projectDir/schemas") }

val crispasrTasks = crispasrRunners.mapValues { (_, abi) ->
    tasks.register<Exec>("buildCrispasr-$abi") {
        description = "Builds the pinned CrispASR runner for $abi."
        val script = rootProject.file("tools/build-crispasr.sh")
        val ndk = androidComponents.sdkComponents.ndkDirectory
        val out = crispasrJniLibs(abi)
        inputs.file(script)
        outputs.dir(out)
        executable = script.path
        argumentProviders.add(CommandLineArgumentProvider {
            listOf("--ndk", ndk.get().asFile.path, "--out", out.get().asFile.path, "--abi", abi)
        })
    }
}
if (crispasrEnabled) {
    tasks.named("preBuild") { dependsOn(crispasrTasks.getValue("main")) }
    tasks.matching { it.name == "preDebugBuild" }.configureEach { dependsOn(crispasrTasks.getValue("debug")) }
}
dependencies {
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.material:material:1.7.8")
    implementation("androidx.compose.material3:material3:1.3.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")
    listOf("media3-exoplayer", "media3-session", "media3-ui").forEach { implementation("androidx.media3:$it:1.8.0") }
    implementation("com.github.TeamNewPipe:NewPipeExtractor:v0.27.1")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    testImplementation("io.kotest:kotest-property:5.9.1")
    debugImplementation("androidx.compose.ui:ui-test-manifest:1.7.8")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4:1.7.8")
    androidTestImplementation("androidx.room:room-testing:2.6.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
}
