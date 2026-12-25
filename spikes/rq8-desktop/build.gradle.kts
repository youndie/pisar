import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("jvm") version "2.4.20"
    kotlin("plugin.compose") version "2.4.20"
    id("org.jetbrains.compose") version "1.12.1"
}

dependencies {
    implementation(compose.desktop.currentOs)
    // The newest build on 2026-11-12. Its published metadata asks for JVM 25.
    implementation("io.github.youndie:toon-core-desktop:0.1.0.37")
    // The window shell candidate. It brings Material 3 as an API dependency.
    implementation("io.github.youndie:appframe-desktop:0.3.2.58")
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_25)
        optIn.add("io.github.youndie.toon.InternalToonApi")
    }
}

java {
    sourceCompatibility = JavaVersion.VERSION_25
    targetCompatibility = JavaVersion.VERSION_25
}

compose.desktop {
    application {
        mainClass = "pisar.rq8.MainKt"
        // Skiko's own frame counter, a second witness beside the harness's.
        jvmArgs += listOf("-Dskiko.fps.enabled=true", "-Dskiko.fps.periodSeconds=5", "-Dskiko.fps.longFrames.show=true")
    }
}
