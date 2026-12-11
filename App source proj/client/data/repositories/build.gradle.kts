plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.gamaltankcalc.data.repositories"
    compileSdk = 36

    defaultConfig {
        minSdk = 26
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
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
    api(project(":core:common"))
    api(project(":core:units"))
    api(project(":core:geometry-model"))
    api(project(":core:validation"))
    api(project(":core:calculation-engine"))
    api(project(":core:reporting-model"))
    api(project(":core:database"))

    implementation(libs.androidx.core.ktx)
    api(libs.kotlinx.coroutines.android)
    implementation(libs.pdfbox.android)

    testImplementation(libs.junit)
    testImplementation(libs.androidx.test.core.ktx)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.kotlinx.coroutines.test)
}
