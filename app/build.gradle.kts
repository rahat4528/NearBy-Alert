import java.util.Locale
import java.util.Properties
import javax.xml.parsers.DocumentBuilderFactory

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.hilt.android)
    alias(libs.plugins.ksp)
    alias(libs.plugins.ktlint)
    alias(libs.plugins.kover)
}

val localProps =
    Properties().apply {
        val file = rootProject.file("local.properties")
        if (file.exists()) {
            file.inputStream().use { load(it) }
        }
    }
val mapsApiKey: String = localProps.getProperty("MAPS_API_KEY", "").trim()
val supabaseUrl: String =
    localProps.getProperty("SUPABASE_URL", "")
        .ifBlank { System.getenv("SUPABASE_URL").orEmpty() }
        .trim()
val supabaseAnonKey: String =
    localProps.getProperty("SUPABASE_ANON_KEY", "")
        .ifBlank { System.getenv("SUPABASE_ANON_KEY").orEmpty() }
        .trim()
val enableGoogleMaps: Boolean =
    (project.findProperty("ENABLE_GOOGLE_MAPS") as? String)
        ?.trim()?.toBooleanStrictOrNull() ?: true
val appTitle: String =
    (project.findProperty("APP_TITLE") as? String)?.trim()
        ?.takeIf { it.isNotEmpty() } ?: "NearBy Alert"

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
        "Release signing is required (REQUIRE_RELEASE_SIGNING=true), but valid keystore.properties " +
            "and keystore file were not found.",
    )
}

android {
    namespace = "com.destinationalarm.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.destinationalarm.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "1.0.0-rc1"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        manifestPlaceholders["MAPS_API_KEY"] = mapsApiKey
        buildConfigField("String", "MAPS_API_KEY", "\"$mapsApiKey\"")
        buildConfigField("String", "SUPABASE_URL", "\"$supabaseUrl\"")
        buildConfigField("String", "SUPABASE_ANON_KEY", "\"$supabaseAnonKey\"")
        buildConfigField("boolean", "ENABLE_GOOGLE_MAPS", enableGoogleMaps.toString())
        buildConfigField("String", "APP_TITLE", "\"$appTitle\"")
        resValue("string", "app_name", appTitle)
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
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    bundle {
        language {
            // Keep both English and Bangla resources in all AAB splits for in-app switching
            enableSplit = false
        }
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

kover {
    reports {
        filters {
            excludes {
                classes(
                    "*_Factory*",
                    "*_HiltModules*",
                    "*Hilt_*",
                    "*_Impl*",
                    "*_Impl$*",
                    "*.BuildConfig",
                    "*.R",
                    "*.R$*",
                    "*ComposableSingletons*",
                )
            }
        }
    }
}

val coreLogicPackagePaths =
    listOf(
        "com/destinationalarm/app/domain/tracking",
        "com/destinationalarm/app/domain/util",
        "com/destinationalarm/app/domain/voice",
        "com/destinationalarm/app/domain/recorder",
    )

tasks.register("koverCoreLogicReport") {
    group = "verification"
    description =
        "Prints Overall :app Kover coverage alongside Core Logic Packages."
    dependsOn("koverXmlReport")

    val reportFile = layout.buildDirectory.file("reports/kover/report.xml")
    val outFile = layout.buildDirectory.file("reports/kover/core-logic-report.txt")

    doLast {
        val xmlFile = reportFile.get().asFile
        require(xmlFile.exists()) { "Kover XML report not found at ${xmlFile.absolutePath}" }
        val doc =
            DocumentBuilderFactory.newInstance().apply {
                setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false)
            }.newDocumentBuilder().parse(xmlFile)

        fun formatPct(
            covered: Int,
            total: Int,
        ): String = if (total == 0) "0.0%" else String.format(Locale.US, "%.1f%%", (covered * 100.0) / total)

        var overallLineCov = 0
        var overallLineTot = 0
        var overallBranchCov = 0
        var overallBranchTot = 0
        val rootChildren = doc.documentElement.childNodes
        for (i in 0 until rootChildren.length) {
            val node = rootChildren.item(i)
            if (node.nodeName == "counter") {
                val attrs = node.attributes
                val type = attrs.getNamedItem("type")?.nodeValue
                val cov = attrs.getNamedItem("covered")?.nodeValue?.toIntOrNull() ?: 0
                val mis = attrs.getNamedItem("missed")?.nodeValue?.toIntOrNull() ?: 0
                if (type == "LINE") {
                    overallLineCov = cov
                    overallLineTot = cov + mis
                } else if (type == "BRANCH") {
                    overallBranchCov = cov
                    overallBranchTot = cov + mis
                }
            }
        }

        var coreLineCov = 0
        var coreLineTot = 0
        var coreBranchCov = 0
        var coreBranchTot = 0
        val pkgLines = mutableListOf<String>()
        val packages = doc.getElementsByTagName("package")
        for (i in 0 until packages.length) {
            val pkg = packages.item(i)
            val pkgName = pkg.attributes.getNamedItem("name")?.nodeValue.orEmpty()
            if (pkgName !in coreLogicPackagePaths) continue
            var pLineCov = 0
            var pLineTot = 0
            var pBranchCov = 0
            var pBranchTot = 0
            val kids = pkg.childNodes
            for (j in 0 until kids.length) {
                val c = kids.item(j)
                if (c.nodeName == "counter") {
                    val cType = c.attributes.getNamedItem("type")?.nodeValue
                    val cov = c.attributes.getNamedItem("covered")?.nodeValue?.toIntOrNull() ?: 0
                    val mis = c.attributes.getNamedItem("missed")?.nodeValue?.toIntOrNull() ?: 0
                    if (cType == "LINE") {
                        pLineCov = cov
                        pLineTot = cov + mis
                    } else if (cType == "BRANCH") {
                        pBranchCov = cov
                        pBranchTot = cov + mis
                    }
                }
            }
            coreLineCov += pLineCov
            coreLineTot += pLineTot
            coreBranchCov += pBranchCov
            coreBranchTot += pBranchTot
            pkgLines +=
                "  - $pkgName: line $pLineCov/$pLineTot (${formatPct(pLineCov, pLineTot)}), " +
                "branch $pBranchCov/$pBranchTot (${formatPct(pBranchCov, pBranchTot)})"
        }

        val summary =
            buildString {
                appendLine("=== Kover Coverage Summary (:app) ===")
                appendLine(
                    "Overall :app (all non-generated classes): " +
                        "line $overallLineCov/$overallLineTot (${formatPct(overallLineCov, overallLineTot)}), " +
                        "branch $overallBranchCov/$overallBranchTot (${formatPct(overallBranchCov, overallBranchTot)})",
                )
                appendLine(
                    "Core logic packages (trigger, policy, distance, formatters): " +
                        "line $coreLineCov/$coreLineTot (${formatPct(coreLineCov, coreLineTot)}), " +
                        "branch $coreBranchCov/$coreBranchTot (${formatPct(coreBranchCov, coreBranchTot)})",
                )
                pkgLines.sorted().forEach { appendLine(it) }
            }
        println(summary)
        outFile.get().asFile.apply {
            parentFile.mkdirs()
            writeText(summary)
        }
    }
}

dependencies {
    implementation(project(":shared"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.material3)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.play.services)

    implementation(libs.play.services.location)
    implementation(libs.play.services.maps)
    implementation(libs.play.services.wearable)
    implementation(libs.maps.compose)
    implementation(libs.places)

    implementation(libs.osmdroid.android)
    implementation(libs.okhttp)

    testImplementation(libs.junit)
    testImplementation(libs.mockk)
    testImplementation(libs.turbine)
    testImplementation(libs.truth)
    testImplementation(libs.kotlinx.coroutines.test)

    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
