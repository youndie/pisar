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

// appframe's builds after 0.3.0 are published here only, every push to its main (B-26 takes 0.3.1.47 for
// the background under the title bar); sborka's settings plugin adds the rest.
dependencyResolutionManagement {
    repositories {
        maven("https://reposilite.kotlin.website/releases") {
            content { includeGroupByRegex("io\\.github\\.youndie.*") }
        }
    }
}

rootProject.name = "pisar"

include(":pipeline", ":store", ":mcp", ":app")
