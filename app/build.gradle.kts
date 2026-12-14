plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    // Nombre provisional: se cambia cuando se decida el nombre de la app.
    namespace = "mx.tortilleria.app"
    compileSdk {
        version = release(37)
    }
    defaultConfig {
        applicationId = "mx.tortilleria.app"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "0.1-prototipo"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildTypes {
        // Versión aparte que entra con el servidor (emuladores de Firebase en esta computadora).
        create("emulador") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".emulador"
            matchingFallbacks += "debug"
        }
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.navigation.compose)
    implementation(libs.zxing.core)
    "emuladorImplementation"(platform(libs.firebase.bom))
    "emuladorImplementation"(libs.firebase.auth)
    "emuladorImplementation"(libs.firebase.firestore)
    "emuladorImplementation"(libs.firebase.functions)
    testImplementation(libs.junit)
}
