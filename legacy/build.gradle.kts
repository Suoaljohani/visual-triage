// Visual Triage for Android 4.4 (API 19): framework Views only, no AndroidX, same :core logic as the main app.
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "lab.vtriage.legacy"
    compileSdk = 36

    defaultConfig {
        applicationId = "app.vtriage.triage.kitkat"
        minSdk = 19
        targetSdk = 36
        versionCode = 11
        versionName = "1.0.1-kitkat"
        // API < 21 has no VectorDrawable: AGP rasterises the logo/launcher vectors to PNG at build time.
        vectorDrawables { generatedDensities("mdpi", "hdpi", "xhdpi", "xxhdpi") }
    }
    signingConfigs {
        getByName("debug") { enableV1Signing = true; enableV2Signing = true }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
    // The owner-provided Janna LT files live (gitignored) in the main app's assets; reuse them, never commit them.
    sourceSets["main"].assets.srcDir("../app/src/main/assets")
    androidResources { localeFilters += listOf("ar", "en") }
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                it.maxHeapSize = "2g"
                it.systemProperty("robolectric.dependency.repo.url", "https://maven-central.storage-download.googleapis.com/maven2/")
                it.systemProperty("vtriage.shots", rootProject.file("design/captures/legacy").absolutePath)
            }
        }
    }
    lint {
        abortOnError = false
        xmlReport = true
    }
}

kotlin {
    jvmToolchain(21)
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_1_8) }
}

dependencies {
    implementation(project(":core"))
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
}
