plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

val releaseSigningValues = listOf(
    providers.environmentVariable("ANDROID_RELEASE_STORE_FILE").orNull,
    providers.environmentVariable("ANDROID_RELEASE_STORE_PASSWORD").orNull,
    providers.environmentVariable("ANDROID_RELEASE_KEY_ALIAS").orNull,
    providers.environmentVariable("ANDROID_RELEASE_KEY_PASSWORD").orNull,
)
val releaseSigningConfigured = releaseSigningValues.all { !it.isNullOrBlank() }
val releaseUseDebugKey = providers.environmentVariable("ANDROID_RELEASE_USE_DEBUG_KEY").orNull == "true"
if (releaseSigningValues.any { it != null } && !releaseSigningConfigured) {
    throw GradleException("Release signing requires all ANDROID_RELEASE_* environment variables.")
}
if (releaseSigningConfigured && releaseUseDebugKey) {
    throw GradleException("Choose either production release signing or the explicit debug-key release option.")
}

android {
    namespace = "com.bigrzz.xdadsp"
    compileSdk = 35

    signingConfigs {
        if (releaseSigningConfigured) {
            val (storeFilePath, storePassword, keyAlias, keyPassword) =
                releaseSigningValues.map { it.orEmpty() }
            create("release") {
                storeFile = file(storeFilePath)
                this.storePassword = storePassword
                this.keyAlias = keyAlias
                this.keyPassword = keyPassword
            }
        }
    }

    buildTypes {
        getByName("release") {
            if (releaseSigningConfigured) {
                signingConfig = signingConfigs.getByName("release")
            } else if (releaseUseDebugKey) {
                signingConfig = signingConfigs.getByName("debug")
            }
        }
    }

    defaultConfig {
        applicationId = "com.bigrzz.xdadsp"
        minSdk = 23
        targetSdk = 35
        versionCode = 7
        versionName = "0.6"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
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
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.datastore:datastore-preferences:1.1.3")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation(platform("androidx.compose:compose-bom:2025.02.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.foundation:foundation")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
}
