plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.herorush.game"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.herorush.game"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // TODO: Replace with a real release signing config before publishing.
            signingConfig = signingConfigs.getByName("debug")
        }
        // Release-like (R8, not debuggable) build for performance measurements. Debug Compose builds
        // are several times slower, so never judge frame times on a debug build.
        create("benchmark") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }

    // The language can be changed inside the app, so every locale must ship in every install
    // (a Play language split would leave out Turkish on an English phone and vice versa).
    bundle {
        language {
            enableSplit = false
        }
    }
}

// Benchmarks (*Benchmark*) only run with -Pperf so the normal test run stays fast and stable.
tasks.withType<Test>().configureEach {
    if (!project.hasProperty("perf")) {
        exclude("**/*Benchmark*")
    }
    testLogging {
        events("failed")
        showStandardStreams = project.hasProperty("perf") || project.hasProperty("balance")
    }
    systemProperty("balance.report", project.hasProperty("balance").toString())
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
    testImplementation(libs.truth)
}
