import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

val localProps = Properties().also { props ->
    val localFile = rootProject.file("local.properties")
    if (localFile.exists()) localFile.inputStream().use { props.load(it) }
}
val supabaseUrl = (localProps["SUPABASE_URL"] as? String)?.takeIf { it.isNotBlank() }
    ?: System.getenv("SUPABASE_URL")
    ?: "https://ovkafmwgxxsvbdzsycoa.supabase.co"
val supabaseAnonKey = (localProps["SUPABASE_ANON_KEY"] as? String)?.takeIf { it.isNotBlank() }
    ?: System.getenv("SUPABASE_ANON_KEY")
    ?: "sb_publishable_F5IGM3EqVz7cbHW1hLrrTA_ZcHBkzV_"

val versionPropsFile = file("version.properties")
val versionProps = Properties()

if (versionPropsFile.exists()) {
    versionPropsFile.inputStream().use { versionProps.load(it) }
} else {
    versionProps["VERSION_CODE"] = "1"
    versionProps["VERSION_NAME"] = "1.0.0"
    versionPropsFile.outputStream().use { versionProps.store(it, "Auto-generated version properties") }
}

val isReleaseBuildRequested = gradle.startParameter.taskNames.any {
    it.contains("assembleRelease", ignoreCase = true) ||
            it.contains("bundleRelease", ignoreCase = true) ||
            it.contains("publishGithubRelease", ignoreCase = true)
}

val releaseTagInput = (providers.gradleProperty("RELEASE_TAG").orNull
    ?: System.getenv("RELEASE_TAG"))
    ?.trim()
    ?.removePrefix("v")
    ?.removePrefix("V")
    ?.trim()
    ?.takeIf { it.isNotEmpty() }

var currentVersionCode = (versionProps["VERSION_CODE"] as? String)?.toIntOrNull() ?: 1
var currentVersionName = (versionProps["VERSION_NAME"] as? String) ?: "1.0.0"

fun computeSemanticVersionCode(versionName: String): Int {
    val parts = versionName.split(Regex("[^0-9]+"))
        .filter { it.isNotBlank() }
        .mapNotNull { it.toIntOrNull() }
    val major = parts.getOrElse(0) { 1 }
    val minor = parts.getOrElse(1) { 0 }
    val patch = parts.getOrElse(2) { 0 }
    return major * 10000 + minor * 100 + patch
}

if (releaseTagInput != null) {
    // CI / tagged build: strictly synchronize APK versionName and versionCode with the release tag
    currentVersionName = releaseTagInput
    currentVersionCode = maxOf(currentVersionCode, computeSemanticVersionCode(currentVersionName))
} else if (isReleaseBuildRequested) {
    // Local manual release build: auto-increment patch and keep versionCode monotonic
    val parts = currentVersionName.split(".").mapNotNull { it.toIntOrNull() }.toMutableList()
    while (parts.size < 3) { parts.add(0) }
    parts[2] += 1
    currentVersionName = parts.joinToString(".")
    currentVersionCode = maxOf(currentVersionCode + 1, computeSemanticVersionCode(currentVersionName))
    versionProps["VERSION_CODE"] = currentVersionCode.toString()
    versionProps["VERSION_NAME"] = currentVersionName
    versionPropsFile.outputStream().use { versionProps.store(it, "Auto-incremented build version") }
}

val releaseStoreFile = System.getenv("RELEASE_STORE_FILE")
val releaseStorePassword = System.getenv("RELEASE_STORE_PASSWORD")
val releaseKeyAlias = System.getenv("RELEASE_KEY_ALIAS")
val releaseKeyPassword = System.getenv("RELEASE_KEY_PASSWORD")

android {
    namespace = "com.bachtiyar.tunertone"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.bachtiyar.tunertone"
        minSdk = 24
        targetSdk = 37
        versionCode = currentVersionCode
        versionName = currentVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "SUPABASE_URL", "\"$supabaseUrl\"")
        buildConfigField("String", "SUPABASE_ANON_KEY", "\"$supabaseAnonKey\"")
    }

    signingConfigs {
        create("release") {
            if (!releaseStoreFile.isNullOrBlank()) {
                storeFile = file(releaseStoreFile)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            if (!releaseStoreFile.isNullOrBlank()) {
                signingConfig = signingConfigs.getByName("release")
            }
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.session)
    implementation(libs.androidx.core.ktx)
    implementation("org.nanohttpd:nanohttpd:2.3.1")
    implementation("com.google.zxing:core:3.5.3")
    implementation("androidx.camera:camera-camera2:1.4.1")
    implementation("androidx.camera:camera-lifecycle:1.4.1")
    implementation("androidx.camera:camera-view:1.4.1")
    implementation("com.google.mlkit:barcode-scanning:17.3.0")
    implementation("com.github.AdrienPoupa:jaudiotagger:2.2.3")
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}

