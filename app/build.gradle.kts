import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Datos del proyecto real de Firebase; el archivo no se sube al repositorio.
val firebase = Properties().apply {
    rootProject.file("firebase.properties").takeIf { it.exists() }?.reader()?.use { load(it) }
}

// La versión de la app. Se sube en cada entrega y se anota en CAMBIOS.md:
// arreglos cambian el último número (0.2.1), funciones nuevas el de en medio (0.3.0).
val versionApp = "0.2.0"
// Android exige que este número crezca en cada entrega para dejar actualizar.
val numeroDeEntrega = 2

android {
    namespace = "mx.tortilleria.app"
    compileSdk {
        version = release(37)
    }
    defaultConfig {
        applicationId = "mx.tlaxcalli.app"
        minSdk = 26
        targetSdk = 37
        versionCode = numeroDeEntrega
        versionName = versionApp
        listOf("FIREBASE_PROYECTO" to "proyecto", "FIREBASE_APP" to "app", "FIREBASE_LLAVE" to "llave")
            .forEach { (campo, clave) ->
                buildConfigField("String", campo, "\"${firebase.getProperty(clave, "")}\"")
            }
        buildConfigField("boolean", "EMULADOR", "false")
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
            buildConfigField("boolean", "EMULADOR", "true")
        }
        // La que se instala en la tortillería: proyecto real en internet.
        create("piloto") {
            initWith(getByName("debug"))
            isDebuggable = false
            matchingFallbacks += "debug"
        }
    }
    // El código del servidor es el mismo para probar y para el piloto.
    sourceSets.getByName("piloto").kotlin.directories.add("src/emulador/java")
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

// `gradlew entrega` deja en la carpeta entregas/ el APK con la versión en el nombre.
tasks.register<Copy>("entrega") {
    dependsOn("assemblePiloto")
    from(layout.buildDirectory.file("outputs/apk/piloto/app-piloto.apk"))
    into(rootProject.layout.projectDirectory.dir("entregas"))
    rename(".*", "Tlaxcalli-$versionApp.apk")
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.navigation.compose)
    implementation(libs.zxing.core)
    implementation(libs.camera.camera2)
    implementation(libs.camera.lifecycle)
    implementation(libs.camera.view)
    implementation(libs.mlkit.barcode)
    "emuladorImplementation"(platform(libs.firebase.bom))
    "emuladorImplementation"(libs.firebase.auth)
    "emuladorImplementation"(libs.firebase.firestore)
    "emuladorImplementation"(libs.firebase.functions)
    "emuladorImplementation"(libs.firebase.messaging)
    "pilotoImplementation"(platform(libs.firebase.bom))
    "pilotoImplementation"(libs.firebase.auth)
    "pilotoImplementation"(libs.firebase.firestore)
    "pilotoImplementation"(libs.firebase.functions)
    "pilotoImplementation"(libs.firebase.messaging)
    testImplementation(libs.junit)
}
