plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.google.devtools.ksp)
}

android {
  namespace = "com.pocketshul.gabbai"
  compileSdk { version = release(37) { minorApiLevel = 0 } }

  defaultConfig {
    // Unchanged from the first release, so existing installs update in place and keep their data.
    applicationId = "com.aistudio.pocketshulgabbai.kqrxwv"
    minSdk = 24
    targetSdk = 37
    versionCode = System.getenv("VERSION_CODE")?.toIntOrNull() ?: 2
    versionName = System.getenv("VERSION_NAME")?.takeIf { it.isNotBlank() } ?: "2.0.0"
  }
  androidResources { localeFilters += listOf("en", "iw") }

  // AI Studio supplies both keystores by these names. Elsewhere they are optional: a debug build then uses
  // Gradle's own debug key, and a release build is left unsigned.
  val releaseKeystore = file(System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks")
  val debugKeystore = file("${rootDir}/debug.keystore")
  signingConfigs {
    create("release") {
      storeFile = releaseKeystore
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = System.getenv("KEY_ALIAS") ?: "upload"
      keyPassword = System.getenv("KEY_PASSWORD")
    }
    create("debugConfig") {
      storeFile = debugKeystore
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    release {
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      if (releaseKeystore.exists()) signingConfig = signingConfigs.getByName("release")
    }
    debug {
      if (debugKeystore.exists()) signingConfig = signingConfigs.getByName("debugConfig")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
    isCoreLibraryDesugaringEnabled = true
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  testOptions {
    unitTests {
      isIncludeAndroidResources = true
      all {
        it.maxParallelForks = (Runtime.getRuntime().availableProcessors() / 2).coerceIn(1, 3)
        it.maxHeapSize = "2g"
      }
    }
  }
  lint {
    abortOnError = true
    checkReleaseBuilds = false
    // Version bumps are a deliberate decision, not a build failure.
    disable += listOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion", "OldTargetApi")
  }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

ksp { arg("room.schemaLocation", "$projectDir/schemas") }

dependencies {
  coreLibraryDesugaring(libs.desugar.jdk.libs)
  implementation(platform(libs.androidx.compose.bom))
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.core.splashscreen)
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.serialization.json)
  ksp(libs.androidx.room.compiler)

  testImplementation(platform(libs.androidx.compose.bom))
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.androidx.test.core)
  testImplementation(libs.junit)
  testImplementation(libs.kosherjava.zmanim)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
}
