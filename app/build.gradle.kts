plugins {
    alias(libs.plugins.google.services)
    alias(libs.plugins.ksp)
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

val remoteBaseUrl = providers.gradleProperty("recordatoriosRemoteBaseUrl").orElse("").get()
require(remoteBaseUrl.isEmpty() || (
    (remoteBaseUrl.startsWith("https://") || remoteBaseUrl == "http://10.0.2.2:8080/") && remoteBaseUrl.endsWith("/") &&
    remoteBaseUrl.none { it.isWhitespace() || it == '"' || it == '\\' }
)) { "recordatoriosRemoteBaseUrl debe ser HTTPS terminada en / o http://10.0.2.2:8080/" }

android {
    namespace = "com.example.recordatoriocontextuales"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.recordatoriocontextuales"
        minSdk = 28
        targetSdk = 37
        versionCode = 4
        versionName = "1.4.0"
        buildConfigField("String", "REMOTE_BASE_URL", "\"\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Keep instrumented test installs separate from the regular app.
    testBuildType = "qa"

    buildTypes {
        create("qa") {
            initWith(getByName("debug"))
            applicationIdSuffix = if (remoteBaseUrl.isEmpty()) ".qa" else ".qa.http"
            buildConfigField("String", "REMOTE_BASE_URL", "\"$remoteBaseUrl\"")
            matchingFallbacks += listOf("debug")
        }
        release {
            optimization {
                // Temporarily disable optimization to isolate the Release startup crash.
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

// QA retains the existing simulated/HTTP backend until its Firebase app is registered.
tasks.matching { it.name == "processQaGoogleServices" }.configureEach {
    enabled = false
}

dependencies {
    // Actividad 4 - Firebase
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.kotlinx.coroutines.play.services)

    // Actividad 3 - Servicio remoto
    implementation(libs.retrofit.core)
    implementation(libs.retrofit.gson)
    implementation(libs.okhttp.core)
    testImplementation(libs.okhttp.mockwebserver)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)

    // Dependencias Actividad 2
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
    add("qaImplementation", libs.androidx.compose.ui.test.manifest)
    add("qaImplementation", libs.androidx.compose.ui.tooling)
}