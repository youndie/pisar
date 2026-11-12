// The product build: four Kotlin/JVM modules. The fifth, companion-macos, is a Swift package built by
// SwiftPM (research D2); `make build` runs both. The spikes under spikes/ are separate builds.
enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

pluginManagement {
    repositories {
        mavenCentral()
        gradlePluginPortal()
        // sborka is published here only; pluginManagement is read before any settings plugin applies.
        maven("https://reposilite.kotlin.website/snapshots") {
            content { includeGroupByRegex("io\\.github\\.youndie.*") }
        }
    }
}

plugins {
    id("io.github.youndie.sborka.settings") version "0.5.0.135"
}

rootProject.name = "pisar"

include(":pipeline", ":store", ":mcp", ":app")
