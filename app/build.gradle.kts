import com.android.build.api.artifact.SingleArtifact

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
    alias(libs.plugins.roborazzi)
}

android {
    namespace = "io.github.davidbouyssel.gratitude"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "io.github.davidbouyssel.gratitude"
        minSdk = 29
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // The signing key is the owner's and never enters the project: scripts/release.sh receives it
    // through the environment. Without it, the release variant still builds, unsigned.
    val keystore = providers.environmentVariable("SIGNING_KEYSTORE").orNull
    signingConfigs {
        if (keystore != null) {
            create("release") {
                storeFile = file(keystore)
                storePassword = providers.environmentVariable("SIGNING_PASSWORD").get()
                keyAlias = providers.environmentVariable("SIGNING_ALIAS").get()
                keyPassword = storePassword // The PKCS12 format has a single password.
            }
        }
    }

    dependenciesInfo {
        // An encrypted list only Google can read has no place in an app that hides nothing.
        includeInApk = false
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    androidResources {
        // Only the languages of the app: the libraries bring dozens of others.
        localeFilters += listOf("en", "fr", "it", "de", "es", "pt", "pt-rBR", "zh", "zh-rCN", "ja", "ko")
    }

    bundle {
        // The language is chosen in the app: a Play Store download must contain them all.
        language { enableSplit = false }
    }

    buildFeatures {
        compose = true
    }

    sourceSets {
        // Files read by both the local and the on-device tests.
        named("test") { resources.directories.add("src/sharedTest/resources") }
        named("androidTest") { resources.directories.add("src/sharedTest/resources") }
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            // Robolectric downloads Android itself: use the same mirror as settings.gradle.kts.
            it.systemProperty("robolectric.pixelCopyRenderMode", "hardware")
            it.maxHeapSize = "1536m"
            // Test classes are independent of each other: two processes share them.
            it.maxParallelForks = 2
            it.systemProperty(
                "robolectric.dependency.repo.url",
                "https://maven-central.storage-download.googleapis.com/maven2",
            )
        }
    }

    lint {
        warningsAsErrors = false
        abortOnError = true
    }
}

roborazzi {
    // Reference images are committed: a visual change shows up in the diff.
    outputDir = layout.projectDirectory.dir("src/test/screenshots")
}

room {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material.icons)
    implementation(libs.androidx.appcompat)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.navigation.compose)
    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)
    implementation(libs.coroutines.android)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.sqlite)
    implementation(libs.androidx.biometric)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.datastore.preferences)
    implementation(libs.sqlcipher)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.roborazzi.accessibility)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.coroutines.test)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.ext.junit)

    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.coroutines.test)
}

/**
 * Privacy gate: the merged manifest (ours plus every library's) may only contain these permissions.
 * Adding one is a deliberate decision, never a side effect of a dependency.
 */
val allowedPermissions = setOf(
    // Daily reminder, asked only when the user turns it on.
    "android.permission.POST_NOTIFICATIONS",
    // Plans the reminder again after a restart, which clears every alarm.
    "android.permission.RECEIVE_BOOT_COMPLETED",
    // Optional lock, off by default. Added by androidx.biometric; granted without asking the user.
    "android.permission.USE_BIOMETRIC",
    "android.permission.USE_FINGERPRINT",
    // Added by androidx.core, private to this app: protects its own broadcast receivers.
    "io.github.davidbouyssel.gratitude.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION",
)

abstract class VerifyPermissionsTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val manifest: RegularFileProperty

    @get:Input
    abstract val allowed: SetProperty<String>

    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun verify() {
        val declared = Regex("<uses-permission[^>]*android:name=\"([^\"]+)\"")
            .findAll(manifest.get().asFile.readText()).map { it.groupValues[1] }.toSortedSet()
        val unexpected = declared - allowed.get()
        if (unexpected.isNotEmpty()) throw GradleException("Unexpected permissions in the merged manifest: $unexpected")
        report.get().asFile.writeText(declared.joinToString("\n"))
    }
}

androidComponents.onVariants { variant ->
    val name = variant.name.replaceFirstChar { it.uppercase() }
    val verify = tasks.register<VerifyPermissionsTask>("verify${name}Permissions") {
        manifest = variant.artifacts.get(SingleArtifact.MERGED_MANIFEST)
        allowed = allowedPermissions
        report = layout.buildDirectory.file("reports/permissions-${variant.name}.txt")
    }
    tasks.named("check") { dependsOn(verify) }
}
