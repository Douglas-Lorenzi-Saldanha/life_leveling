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
            // R8: tira código não usado das bibliotecas (APK menor e mais rápido).
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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
    testOptions {
        unitTests.isReturnDefaultValues = true
        unitTests.isIncludeAndroidResources = true
    }
    lint {
        abortOnError = false
        textReport = true
        checkDependencies = false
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
    implementation("com.google.android.gms:play-services-code-scanner:16.1.0")
    // Gerar QR codes para levar o progresso ao computador
    implementation("com.google.zxing:core:3.5.3")

    testImplementation("junit:junit:4.13.2")
    // Monta os widgets como a tela inicial faz (pega componente proibido e erro de desenho)
    testImplementation("org.robolectric:robolectric:4.14.1")
}
