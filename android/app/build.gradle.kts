import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.serialization)
}

// Worker base URL: `-PscouterApiBaseUrl=...` wins over `scouterApiBaseUrl=...` in local.properties.
val localProperties = Properties().apply {
    rootProject.file("local.properties").takeIf { it.isFile }?.inputStream()?.use(::load)
}
val scouterApiBaseUrl: String = providers.gradleProperty("scouterApiBaseUrl").orNull
    ?: localProperties.getProperty("scouterApiBaseUrl")
    ?: "https://api.scouter.trade"

// Release signing: android/keystore.properties (git-ignored, see keystore.properties.example).
// Without it, release builds are signed with the debug key so others can still build them.
val keystoreProperties: Properties? = rootProject.file("keystore.properties").takeIf { it.isFile }
    ?.let { file -> Properties().apply { file.inputStream().use(::load) } }
if (keystoreProperties == null) {
    logger.warn("w: keystore.properties not found: release builds fall back to the DEBUG signing key. Not for distribution.")
}

val scouterInstall = providers.gradleProperty("scouterInstall").getOrElse("store")

android {
    namespace = "trade.scouter.app"
    compileSdk = 37

    defaultConfig {
        applicationId = "trade.scouter.app"
        minSdk = 26
        targetSdk = 37
        // Editions share a package and version code so switching never requires a downgrade.
        versionCode = 17
        versionName = "0.6.1"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "SCOUTER_API_BASE_URL", "\"${scouterApiBaseUrl.trimEnd('/')}\"")
    }

    // Standard uses Android share and selection actions. Only Full Scanner hosts an overlay.
    flavorDimensions += "distribution"
    productFlavors {
        create("store") {
            dimension = "distribution"
            buildConfigField("boolean", "HAS_SCANNER", "false")

            // Keep the published identity by default. A Seeker can also host a private
            // Standard install and a disposable instrumentation target beside Full Scanner.
            manifestPlaceholders["standardLabel"] = when (scouterInstall) {
                "store" -> "@string/app_name"
                "standard" -> {
                    applicationIdSuffix = ".standard"
                    "Scouter Standard"
                }
                "testbed" -> {
                    applicationIdSuffix = ".standard.testbed"
                    "Scouter Test"
                }
                else -> error("scouterInstall must be store, standard or testbed")
            }
        }
        create("scanner") {
            dimension = "distribution"
            isDefault = true
            versionNameSuffix = "-scanner"
            buildConfigField("boolean", "HAS_SCANNER", "true")
        }
    }

    if (scouterInstall != "store") {
        sourceSets.getByName("store").res.srcDir("src/standardInstall/res")
    }

    signingConfigs {
        if (keystoreProperties != null) {
            create("release") {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        release {
            isDebuggable = false
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
            // The Seeker is arm64. Only affects dependencies that ship native libs.
            ndk { abiFilters += "arm64-v8a" }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
                "proguard-mlkit.pro",
            )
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
}

dependencies {
    implementation(libs.mlkit.text)
    "storeImplementation"(libs.androidx.exifinterface)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.ktor.serialization.kotlinx.json)
    implementation(libs.multimult)
    implementation(libs.seeker.connect)
    implementation(libs.seeker.connect.compose)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
