// Pasar los datos de una app entre los dispositivos de una persona: la clave guardada, el código QR y el escáner. El
// cifrado y el servidor están en :kit (net/Box.kt). Aparte porque arrastra el escáner de Google.
plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.ce.kit.share"
    compileSdk {
        version = release(37)
    }
    defaultConfig {
        minSdk = 26
    }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    api(project(":kit"))
    implementation(kitLibs.zxing.core)
    implementation(kitLibs.code.scanner)
}

kotlin {
    compilerOptions {
        optIn.addAll("androidx.compose.material3.ExperimentalMaterial3Api", "androidx.compose.foundation.layout.ExperimentalLayoutApi")
    }
}
