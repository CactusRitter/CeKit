// Plugins sin versión: vienen del build raíz (de la app o de CeKit).
plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.ce.kit"
    compileSdk {
        version = release(37)
    }
    defaultConfig {
        minSdk = 26
        consumerProguardFiles("consumer-rules.pro")
    }
    buildFeatures {
        compose = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    testOptions { unitTests.isReturnDefaultValues = true }
}

dependencies {
    api(platform(kitLibs.androidx.compose.bom))
    api(kitLibs.androidx.compose.ui)
    api(kitLibs.androidx.compose.ui.graphics)
    api(kitLibs.androidx.compose.foundation)
    api(kitLibs.androidx.compose.material3)
    api(kitLibs.androidx.material.icons.core)
    api(kitLibs.okhttp)
    api(kitLibs.kotlinx.coroutines.android)
    api(kitLibs.haze)
    api(kitLibs.haze.blur)
    implementation(kitLibs.androidx.core.ktx)
    api(kitLibs.androidx.activity.compose)
    api(kitLibs.glance.appwidget)
    implementation(kitLibs.work.runtime)
    implementation(kitLibs.androidx.compose.ui.tooling.preview)

    // Solo para compilar `places`: la app que lo use añade `kitLibs.play.services.location`; las demás no lo llevan.
    compileOnly(kitLibs.play.services.location)
    // Lo mismo con `security/Unlock` (huella o bloqueo del móvil): quien lo use añade `kitLibs.androidx.biometric`.
    compileOnly(kitLibs.androidx.biometric)

    testImplementation(kitLibs.junit)
}

kotlin {
    compilerOptions {
        optIn.addAll(
            "androidx.compose.material3.ExperimentalMaterial3Api",
            "androidx.compose.foundation.ExperimentalFoundationApi",
            "androidx.compose.foundation.layout.ExperimentalLayoutApi",
        )
    }
}
