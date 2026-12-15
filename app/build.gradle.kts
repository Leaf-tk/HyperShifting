import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

val keystoreProperties = Properties()
val keystorePropertiesFile = rootProject.file("keystore.properties")
if (keystorePropertiesFile.isFile) {
    keystorePropertiesFile.inputStream().use { keystoreProperties.load(it) }
}

fun signingProperty(name: String): String? =
    keystoreProperties.getProperty(name)?.takeIf { it.isNotBlank() }

val hasLocalSigningConfig = listOf("storeFile", "storePassword", "keyAlias", "keyPassword")
    .all { signingProperty(it) != null }

android {
    namespace = "dev.island.iosanim"
    compileSdk = 37
    compileSdkMinor = 2
    ndkVersion = "30.0.16138531"

    buildFeatures {
        buildConfig = true
        prefab = true
        compose = true
    }

    defaultConfig {
        applicationId = "dev.island.iosanim"
        minSdk = 35
        targetSdk = 37
        versionCode = 17
        versionName = "0.3.14"
        ndk {
            abiFilters += "arm64-v8a"
        }
        externalNativeBuild {
            cmake {
                arguments += "-DANDROID_STL=c++_static"
            }
        }
    }

    signingConfigs {
        create("release") {
            if (hasLocalSigningConfig) {
                storeFile = rootProject.file(signingProperty("storeFile")!!)
                storePassword = signingProperty("storePassword")
                keyAlias = signingProperty("keyAlias")
                keyPassword = signingProperty("keyPassword")
            }
        }
    }

    buildTypes {
        getByName("debug") {
            if (hasLocalSigningConfig) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
        getByName("release") {
            isMinifyEnabled = false
            proguardFiles("proguard-rules.pro")
            if (hasLocalSigningConfig) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    kotlin {
        jvmToolchain(21)
        compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21) }
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "4.1.2"
        }
    }

    packaging {
        jniLibs.useLegacyPackaging = false
        resources.merges += "META-INF/xposed/*"
    }

    lint {
        abortOnError = false
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    compileOnly(libs.libxposed.api)
    implementation(libs.libxposed.service)
    implementation(files("libs/lsplt-standalone-2.1-16kb.aar"))
    implementation(libs.androidx.activity.compose)

    // Miuix settings frontend. Compose runtime/UI/foundation arrive transitively
    // from miuix-ui; do not pin another Compose or Material version here.
    implementation(libs.miuix.ui)
    implementation(libs.miuix.icons.symbol)
    implementation(libs.miuix.preference)
    implementation(libs.miuix.glass)
    implementation(libs.miuix.blur)
    implementation(libs.miuix.material)

    testImplementation("junit:junit:4.13.2")
}
