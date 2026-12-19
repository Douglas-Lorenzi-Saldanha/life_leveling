plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "com.lorenziinfo.lifeleveling"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.lorenziinfo.lifeleveling"
        minSdk = 26
        targetSdk = 35
        val run = System.getenv("GITHUB_RUN_NUMBER") ?: "1"
        versionCode = run.toInt()
        versionName = "1.0.$run"
        // Só processadores de celular (ARM): deixa o APK bem menor com o ONNX Runtime
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
    }

    // Assinatura: usa a chave oficial se ela existir (GitHub com segredos cadastrados);
    // senão, assina com a chave de depuração (versão de teste).
    val keystore = rootProject.file("lifeleveling-release.jks")
    val ksPass = System.getenv("KS_PASS")
    val hasReleaseKey = keystore.exists() && !ksPass.isNullOrEmpty()

    signingConfigs {
        if (hasReleaseKey) {
            create("release") {
                storeFile = keystore
                storePassword = ksPass
                keyAlias = "lifeleveling"
                keyPassword = ksPass
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = if (hasReleaseKey) signingConfigs.getByName("release") else signingConfigs.getByName("debug")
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
    }
    packaging {
        // bibliotecas nativas compactadas no APK (download bem menor)
        jniLibs { useLegacyPackaging = true }
    }
    androidResources {
        // o modelo já é compacto; não recomprimir deixa o carregamento mais rápido
        noCompress += "onnx"
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("androidx.health.connect:connect-client:1.1.0")
    implementation("androidx.documentfile:documentfile:1.0.1")
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.20.0")

    testImplementation("junit:junit:4.13.2")
}
