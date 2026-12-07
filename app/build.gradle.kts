import java.security.MessageDigest
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val parts = rootProject.file("game/v11")
val fairPlay = rootProject.file("game/fair-play-v12.js")
val gameOutput = layout.buildDirectory.dir("generated/gameAssets")
val generateGameAssets by tasks.registering {
    inputs.dir(parts)
    inputs.file(fairPlay)
    outputs.dir(gameOutput)
    doLast {
        val ordered = parts.listFiles { f -> f.isFile && f.name.endsWith(".txt") }?.sortedBy { it.name }
            ?: error("Missing original game assets")
        check(ordered.size == 15) { "Expected all 15 original asset parts" }
        val target = gameOutput.get().file("index.html").asFile
        target.parentFile.mkdirs()
        target.outputStream().use { out ->
            ordered.forEach { f -> f.inputStream().use { it.copyTo(out) } }
        }
        val hash = MessageDigest.getInstance("SHA-256").digest(target.readBytes())
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }
        check(hash == "e875cd0d9a7087e6dadfc4f2e562fe9ba51e04dcf9d5d2d52230fe33e35b8b9e") {
            "Game checksum mismatch: $hash"
        }
        val original = target.readText(Charsets.UTF_8)
        check(original.endsWith("</body></html>"))
        target.writeText(original.removeSuffix("</body></html>") + "<script>\n" + fairPlay.readText(Charsets.UTF_8) + "\n</script></body></html>", Charsets.UTF_8)
    }
}

android {
    namespace = "com.foldatlas.game"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.foldatlas.game"
        minSdk = 26
        targetSdk = 36
        versionCode = 12
        versionName = "1.0.12"
    }
    sourceSets.getByName("main").assets.srcDir(gameOutput)
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildTypes {
        release { isMinifyEnabled = false }
    }
}
kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }
tasks.named("preBuild").configure { dependsOn(generateGameAssets) }
