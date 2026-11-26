plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.toolbox.utilities"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.toolbox.utilities"
        minSdk = 26
        targetSdk = 36
        versionCode = 13
        versionName = "1.1.3"
        vectorDrawables { useSupportLibrary = true }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        debug {
            isMinifyEnabled = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    // Play delivers per-ABI / per-density / per-language splits from the AAB
    bundle {
        abi { enableSplit = true }
        density { enableSplit = true }
        language { enableSplit = true }
    }
    packaging {
        resources {
            excludes += setOf(
                "META-INF/AL2.0", "META-INF/LGPL2.1", "META-INF/DEPENDENCIES",
                "META-INF/LICENSE*", "META-INF/NOTICE*", "META-INF/INDEX.LIST", "META-INF/*.kotlin_module"
            )
        }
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
    implementation(libs.androidx.animation)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)
    // Only used to migrate notes saved by <=1.2.0 (EncryptedSharedPreferences is deprecated);
    // remove once old installs have updated.
    implementation(libs.androidx.security.crypto)
    implementation("androidx.biometric:biometric:1.1.0")
    implementation(libs.androidx.palette)
    implementation(libs.androidx.documentfile)
    implementation(libs.androidx.exifinterface)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.coil.compose)
    implementation(libs.accompanist.permissions)

    // Media (audio/video) - on-device
    implementation(libs.media3.transformer)
    implementation(libs.media3.effect)
    implementation(libs.media3.common)

    // Camera
    implementation(libs.camerax.core)
    implementation(libs.camerax.camera2)
    implementation(libs.camerax.lifecycle)
    implementation(libs.camerax.view)

    // Billing (monthly + yearly subscriptions, lifetime one-time purchase)
    implementation(libs.billing)

    // PDF
    implementation(libs.pdfbox.android)

    // QR / Barcode generation
    implementation(libs.zxing.core)

    // Archives
    implementation(libs.commons.compress)
    implementation(libs.xz)
    implementation(libs.junrar)

    // Google ML Kit - all on-device (only the models the app actually uses)
    implementation(libs.mlkit.barcode)
    implementation(libs.mlkit.text.latin)
    implementation(libs.mlkit.face)
    implementation(libs.mlkit.image.labeling)
    implementation(libs.mlkit.`object`.detection)
    implementation(libs.mlkit.selfie.segmentation)
    implementation(libs.mlkit.language.id)
    implementation(libs.mlkit.translate)
    implementation(libs.mlkit.smart.reply)
    implementation(libs.mlkit.entity.extraction)
    implementation(libs.mlkit.document.scanner)

    debugImplementation(libs.androidx.ui.tooling)
}
