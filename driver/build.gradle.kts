import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Same local.properties file as the passenger app (git-ignored).
val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

android {
    namespace = "com.example.fikaapp.driver"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.fikaapp.driver"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        // Mapbox public token (pk.*) from local.properties, same as the passenger app.
        resValue("string", "mapbox_access_token", localProps.getProperty("MAPBOX_ACCESS_TOKEN", ""))

        // Fika API base URL. 10.0.2.2 is the host machine as seen from the Android emulator.
        resValue(
            "string",
            "fika_api_base_url",
            localProps.getProperty("FIKA_API_BASE_URL", "http://10.0.2.2:8080/api/")
        )
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        resValues = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.google.play.services.location)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.mapbox.maps)
    implementation(libs.mapbox.maps.compose)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
