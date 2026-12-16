// The product build: four Kotlin/JVM modules. The fifth, companion-macos, is a Swift package built by
// SwiftPM (research D2); `make build` runs both. The spikes under spikes/ are separate builds.
enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

pluginManagement {
    repositories {
        // First, and filtered: an error from any repository in front of it (Central answers GitHub
        // runners 429) fails the plugin lookup as "was not found", with no status code, though the
        // plugin is right here. See sborka's docs/migration.md.
        // sborka is published here only; pluginManagement is read before any settings plugin applies.
        maven("https://reposilite.kotlin.website/snapshots") {
            content { includeGroupByRegex("io\\.github\\.youndie.*") }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

plugins {
    id("io.github.youndie.sborka.settings") version "0.5.0.142"
}

// appframe's builds after 0.3.0 are published here only, every push to its main (B-26 takes 0.3.1.47 for
// the background under the title bar); sborka's settings plugin adds the rest.
dependencyResolutionManagement {
    repositories {
        mavenLocal() // LOCAL-TMP B-51: toon-core with ToonLink until it is published
        maven("https://reposilite.kotlin.website/releases") {
            content { includeGroupByRegex("io\\.github\\.youndie.*") }
        }
    }
}

rootProject.name = "pisar"

include(":pipeline", ":store", ":mcp", ":app")
