import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// Release signing credentials are supplied out-of-band via keystore.properties
// (git-ignored). When absent, assembleRelease produces an unsigned APK.
val keystorePropsFile = rootProject.file("keystore.properties")
val keystoreProps = Properties().apply {
    if (keystorePropsFile.exists()) keystorePropsFile.inputStream().use { load(it) }
}

android {
    namespace = "com.gamaltankcalc.android"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.gamaltankcalc.android"
        minSdk = 26
        targetSdk = 36
        versionCode = 40100
        versionName = "4.1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Auth endpoint is injected at build time. It must be supplied explicitly
        // (gradle.properties / -PauthEndpointUrl / GTC_AUTH_ENDPOINT_URL) and must be an
        // HTTPS Apps Script deployment URL. Left blank by default so that a build which
        // was not deliberately configured cannot authenticate against anything.
        val authEndpoint = (project.findProperty("authEndpointUrl") as String?)
            ?: System.getenv("GTC_AUTH_ENDPOINT_URL")
            ?: ""
        buildConfigField("String", "AUTH_ENDPOINT_URL", "\"$authEndpoint\"")
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        if (keystorePropsFile.exists()) {
            create("release") {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ""
            versionNameSuffix = "-debug"
            isMinifyEnabled = false
        }
        release {
            if (keystorePropsFile.exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            // Note: Intentionally not signed with debug key in release; produces unsigned release APK
            // unless owner supplies secure signing config via environment / external properties.
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "/META-INF/DEPENDENCIES"
        }
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            it.maxHeapSize = "1200m"
            // Overridable so CI caching paths never become hard requirements for local builds.
            it.systemProperty("java.io.tmpdir", System.getenv("GAMAL_TEST_TMPDIR") ?: "/opt/gradle-cache/tmp")
            it.systemProperty("maven.repo.local", System.getenv("GAMAL_TEST_M2") ?: "/opt/gradle-cache/m2")
        }
    }
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:units"))
    implementation(project(":core:geometry-model"))
    implementation(project(":core:validation"))
    implementation(project(":core:calculation-engine"))
    implementation(project(":core:reporting-model"))
    implementation(project(":core:database"))
    implementation(project(":core:auth"))
    implementation(project(":core:design-system"))
    implementation(project(":data:repositories"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)

    testImplementation(libs.junit)
    testImplementation(libs.androidx.test.core.ktx)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    // Robolectric UI tests also run against the release variant (gradle `test`),
    // so the empty-activity manifest must be present there too.
    releaseImplementation(libs.androidx.compose.ui.test.manifest)
}
