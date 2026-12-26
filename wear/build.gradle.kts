import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ktlint)
}

val keystorePropsFile = rootProject.file("keystore.properties")
val keystoreProps =
    Properties().apply {
        if (keystorePropsFile.exists()) {
            keystorePropsFile.inputStream().use { load(it) }
        }
    }
val signingStorePath = keystoreProps.getProperty("storeFile")?.trim().orEmpty()
val signingStorePassword = keystoreProps.getProperty("storePassword")?.trim().orEmpty()
val signingKeyAlias = keystoreProps.getProperty("keyAlias")?.trim().orEmpty()
val signingKeyPassword = keystoreProps.getProperty("keyPassword")?.trim().orEmpty()
val signingStoreFile = if (signingStorePath.isNotEmpty()) rootProject.file(signingStorePath) else null
val hasReleaseSigning =
    keystorePropsFile.exists() &&
        signingStorePath.isNotEmpty() &&
        signingStorePassword.isNotEmpty() &&
        signingKeyAlias.isNotEmpty() &&
        signingKeyPassword.isNotEmpty() &&
        (signingStoreFile?.exists() == true)
val requireReleaseSigning: Boolean =
    (
        (project.findProperty("REQUIRE_RELEASE_SIGNING") as? String)
            ?: System.getenv("REQUIRE_RELEASE_SIGNING")
    )?.trim()?.toBooleanStrictOrNull() == true

if (requireReleaseSigning && !hasReleaseSigning) {
    throw GradleException(
        "Wear release signing is required (REQUIRE_RELEASE_SIGNING=true), but valid keystore.properties " +
            "and keystore file were not found.",
    )
}

android {
    namespace = "com.destinationalarm.wear"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.destinationalarm.app"
        minSdk = 30
        targetSdk = 35
        versionCode = 2
        versionName = "1.0.0-rc1"
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = signingStoreFile
                storePassword = signingStorePassword
                keyAlias = signingKeyAlias
                keyPassword = signingKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

ktlint {
    android.set(true)
    ignoreFailures.set(false)
    filter {
        exclude("**/generated/**")
    }
}

dependencies {
    implementation(project(":shared"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.wear.compose.material)
    implementation(libs.wear.compose.foundation)
    implementation(libs.wear.ongoing)

    implementation(libs.play.services.wearable)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.play.services)

    testImplementation(libs.junit)
    testImplementation(libs.truth)
}
