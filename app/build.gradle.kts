import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.androidx.baselineprofile)
}

android {
    namespace = "io.github.omeg4dev.fmhy"
    compileSdk = 36
    defaultConfig {
        applicationId = "io.github.omeg4dev.fmhy"
        minSdk = 26
        targetSdk = 36
        versionCode = 23
        versionName = "1.4.0"

        val releaseRepo = "omeg4-dev/fmhy-android"
        buildConfigField("String", "RELEASE_REPO", "\"$releaseRepo\"")
    }

    flavorDimensions += "store"
    productFlavors {
        create("github") {
            dimension = "store"
            buildConfigField("boolean", "UPDATER_ENABLED", "true")
            buildConfigField("boolean", "NSFW_LINK_ENABLED", "true")
            buildConfigField("boolean", "FMHYX_ENABLED", "true")
            buildConfigField("boolean", "SEMANTIC_SEARCH_ENABLED", "true")
        }
        create("fdroid") {
            dimension = "store"
            buildConfigField("boolean", "UPDATER_ENABLED", "false")
            // F-Droid's inclusion policy requires apps to be suitable for all ages.
            buildConfigField("boolean", "NSFW_LINK_ENABLED", "false")
            buildConfigField("boolean", "FMHYX_ENABLED", "false")
            // ONNX Runtime ships as a prebuilt native library, which F-Droid does not accept.
            buildConfigField("boolean", "SEMANTIC_SEARCH_ENABLED", "false")
        }
    }


    // Release key lives outside the repo; without it (e.g. on F-Droid's build server) release builds are unsigned.
    val keystoreProps = file(
        System.getenv("FMHY_KEYSTORE_PROPERTIES")
            ?: "${System.getProperty("user.home")}/.local/share/fmhy-android/keystore.properties"
    ).takeIf { it.isFile }?.let { f -> Properties().apply { f.inputStream().use { load(it) } } }

    signingConfigs {
        if (keystoreProps != null) {
            create("release") {
                storeFile = file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = if (keystoreProps != null) signingConfigs.getByName("release") else null
        }
    }
    // No Google-encrypted dependency metadata blob in the APK (F-Droid requirement).
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
      compose = true
      aidl = false
      buildConfig = true
      shaders = false
    }

    androidResources {
      noCompress += "gzbin"
    }

    packaging {
      resources {
        excludes += "/META-INF/{AL2.0,LGPL2.1}"
      }
    }

    // Existing findings live in lint-baseline.xml; only new ones fail (tools/static-check).
    lint {
      baseline = file("lint-baseline.xml")
      checkDependencies = false
      abortOnError = true
      warningsAsErrors = false
      disable += setOf(
        "GradleDependency", // newer library versions: changes with time, not code; updates are planned work
        "NewerVersionAvailable", // same, and needs network (builds are offline)
        "AndroidGradlePluginVersion", // same for AGP
        "OldTargetApi", // targetSdk bumps are planned work; flips with each lint update
        "UseTomlInstead", // build-script style only
        "UseKtx", // suggests KTX extension calls; style only, finds no bugs
      )
    }
}

// Baseline profile is generated on a device (./gw :app:generateBaselineProfile) and
// checked in under src/main/generated, so release builds (incl. F-Droid) need no device.
baselineProfile {
  automaticGenerationDuringBuild = false
  saveInSrc = true
  mergeIntoMain = true
}

dependencies {
  baselineProfile(project(":baselineprofile"))
  val composeBom = platform(libs.androidx.compose.bom)
  implementation(composeBom)
  androidTestImplementation(composeBom)

  // Core Android dependencies
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.activity.compose)

  // Arch Components
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)

  // Compose
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.material3)
  implementation(libs.reorderable)
  // Tooling
  debugImplementation(libs.androidx.compose.ui.tooling)
  // Instrumented tests
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  debugImplementation(libs.androidx.compose.ui.test.manifest)

  // Local tests: jUnit, coroutines, Android runner
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.okhttp.mockwebserver)
  testImplementation("androidx.sqlite:sqlite-bundled-jvm:2.7.1")

  // Instrumented tests: jUnit rules and runners
  androidTestImplementation(libs.androidx.test.core)
  androidTestImplementation(libs.androidx.test.ext.junit)
  androidTestImplementation(libs.androidx.test.runner)
  androidTestImplementation(libs.androidx.test.espresso.core)

  implementation(project(":core:data"))
  "githubImplementation"(libs.onnxruntime.android)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.lifecycle.process)
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.browser)
  implementation(libs.androidx.webkit)
  implementation(libs.androidx.work.runtime)
  implementation(libs.androidx.profileinstaller)
  implementation(libs.kotlinx.collections.immutable)
  implementation(libs.kotlinx.serialization.json)
  implementation(libs.material.color.utilities)
  implementation(libs.androidx.core.splashscreen)

  // Navigation
  implementation(libs.androidx.navigation3.ui)
  implementation(libs.androidx.navigation3.runtime)
  implementation(libs.androidx.lifecycle.viewmodel.navigation3)
}

// bge-small-en-v1.5 for semantic search, fetched by :core:data:fetchEmbedModel into assets/embed/.
androidComponents {
  onVariants(selector().withFlavor("store" to "github")) { variant ->
    variant.sources.assets?.addStaticSourceDirectory(rootProject.file(".cache/embed-assets").path)
  }
}

tasks.matching { it.name.startsWith("preGithub") && it.name.endsWith("Build") }.configureEach {
  dependsOn(":core:data:fetchEmbedModel")
}
