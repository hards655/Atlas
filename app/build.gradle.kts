import java.security.MessageDigest
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
val nativeAssets = layout.buildDirectory.dir("generated/nativeAssets")
val integrityFile = nativeAssets.get().file("integrity.json").asFile
val assetHash = if (integrityFile.isFile) MessageDigest.getInstance("SHA-256").digest(integrityFile.readBytes()).joinToString("") { "%02x".format(it.toInt() and 255) } else ""
android {
    namespace = "com.foldatlas.game"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.foldatlas.game"
        minSdk = 26
        targetSdk = 36
        versionCode = 19
        versionName = "1.0.19-native"
        buildConfigField("String", "ASSET_MANIFEST_SHA", "\"$assetHash\"")
    }
    buildFeatures { buildConfig = true }
    sourceSets.getByName("main").assets.srcDir(nativeAssets)
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildTypes {
        release {
            isDebuggable = false
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    testOptions {
        unitTests.all { it.testLogging { events("passed", "failed", "standardOut"); showStandardStreams = true } }
    }
}
kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }
dependencies { testImplementation("junit:junit:4.13.2") }
tasks.named("preBuild").configure {
    doFirst { check(integrityFile.isFile && assetHash.isNotEmpty()) { "Run node game/export-native-assets.cjs before Gradle" } }
}
