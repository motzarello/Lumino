import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Outside the repository: scripts/create-signing-key.ps1 creates it.
val signingFile = File(providers.environmentVariable("LUMINO_SIGNING").getOrElse("${System.getProperty("user.home")}/.lumino/signing.properties"))
val signingProperties = providers.fileContents(layout.file(provider { signingFile })).asText.orNull
    ?.let { text -> Properties().apply { load(text.reader()) } }

android {
    namespace = "io.github.motzarello.lumino"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "io.github.motzarello.lumino"
        // Only supported device: REDMAGIC Astra 2, which ships with Android 16.
        minSdk = 36
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
    }

    signingConfigs {
        if (signingProperties != null) {
            create("release") {
                storeFile = signingFile.resolveSibling(signingProperties.getProperty("storeFile"))
                storePassword = signingProperties.getProperty("password")
                keyAlias = signingProperties.getProperty("keyAlias")
                keyPassword = storePassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Without the key of the releases, the one for debugging is enough to try the app at full speed.
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
            if (signingProperties == null && gradle.startParameter.taskNames.any { it.contains("Release") }) {
                logger.warn("Signed with the debug key: not to be distributed.")
            }
        }
        // The screens with made-up data, installed next to the app: "Lumino anteprima".
        create("prototype") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".prototype"
            matchingFallbacks += "debug"
            // As fast as a release: a debug build is several times slower, and its animations stutter.
            // With -Pdraft it builds much sooner, to check only how the screens look.
            val draft = providers.gradleProperty("draft").isPresent
            isDebuggable = draft
            isMinifyEnabled = !draft
            isShrinkResources = !draft
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }

    // Lists the languages of the app in the system settings, from the values-* folders.
    androidResources {
        generateLocaleConfig = true
    }

    buildFeatures {
        compose = true
        aidl = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        optIn.addAll(
            "androidx.compose.material3.ExperimentalMaterial3Api",
            "androidx.compose.material3.ExperimentalMaterial3ExpressiveApi",
            "androidx.compose.animation.core.ExperimentalTransitionApi",
            "androidx.compose.animation.ExperimentalAnimationApi",
        )
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.icons)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.datastore)
    implementation(libs.shizuku.api)
    implementation(libs.shizuku.provider)

    testImplementation(libs.junit)
    // In local tests on Windows, the default DataStore storage cannot replace an existing file.
    testImplementation(libs.androidx.datastore.okio)
    // Android's org.json classes are stubs in local tests, so the real implementation is needed.
    testImplementation(libs.json)
}
