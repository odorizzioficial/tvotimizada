import java.io.File
import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

/*
 * Assinatura do release: keystore.properties na raiz (nao vai pro Git) ou, no
 * GitHub Actions, o mesmo arquivo criado a partir dos Secrets. Sem ele o
 * projeto continua compilando; so o release sai sem assinatura propria.
 * IMPORTANTE: use sempre a mesma chave, senao o Android recusa a atualizacao.
 */
val keystoreProperties = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
val hasSigningConfig = keystoreProperties.getProperty("storeFile")
    ?.let { rootProject.file(it).exists() } == true

// Arquivos gerados: TVOtimizada-debug.apk / TVOtimizada-release.apk
base {
    archivesName.set("TVOtimizada")
}

android {
    namespace = "com.odorizzioficial.tvotimizada"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.odorizzioficial.tvotimizada"
        minSdk = 26
        targetSdk = 35
        // Para lancar uma atualizacao: aumente os dois e crie a tag vX.Y.Z (veja o README).
        versionCode = 14
        versionName = "1.2.1"
        vectorDrawables.useSupportLibrary = true
    }

    signingConfigs {
        create("release") {
            if (hasSigningConfig) {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            if (hasSigningConfig) {
                signingConfig = signingConfigs.getByName("release")
            }
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += setOf("META-INF/versions/9/OSGI-INF/MANIFEST.MF", "META-INF/DEPENDENCIES")
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    debugImplementation(libs.androidx.ui.tooling)

    implementation(libs.okhttp)
    implementation(libs.kotlinx.serialization.json)

    // Cliente ADB em Kotlin puro: conecta na TV pela rede, sem Termux nem binario adb.
    implementation(libs.dadb)

    // Depuracao sem fio (Android 11+ na TV): pareamento com codigo e conexao TLS.
    // So e usada nesse caminho; a conexao pela porta 5555 continua pelo dadb.
    implementation(libs.libadb)
    implementation(libs.bcpkix)      // cria o certificado do app para o pareamento
    implementation(libs.conscrypt)   // TLS 1.3 em qualquer celular (Android 8+)
}
