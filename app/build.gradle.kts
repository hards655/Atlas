import java.security.MessageDigest
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
val protectedGame = rootProject.file("dist/atlas-protected.html")
check(protectedGame.isFile) { "Run npm install --ignore-scripts and node game/build-v14.cjs before Gradle" }
val gameHash = MessageDigest.getInstance("SHA-256").digest(protectedGame.readBytes())
    .joinToString("") { "%02x".format(it.toInt() and 0xff) }
val gameOutput = layout.buildDirectory.dir("generated/gameAssets")
val generateGameAssets by tasks.registering {
    inputs.file(protectedGame)
    outputs.dir(gameOutput)
    doLast {
        val target = gameOutput.get().file("index.html").asFile
        target.parentFile.mkdirs()
        protectedGame.copyTo(target, overwrite = true)
    }
}
android {
    namespace = "com.foldatlas.game"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.foldatlas.game"
        minSdk = 26
        targetSdk = 36
        versionCode = 14
        versionName = "1.0.14"
        buildConfigField("String", "GAME_SHA256", "\"$gameHash\"")
    }
    buildFeatures { buildConfig = true }
    sourceSets.getByName("main").assets.srcDir(gameOutput)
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
}
kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }
tasks.named("preBuild").configure { dependsOn(generateGameAssets) }
