// RQ8's spike (B-10): toon-ui and appframe on the desktop. Not product code.
pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
        google()
    }
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
        google()
        // toon-core has no release; its builds are published here only.
        maven("https://reposilite.kotlin.website/snapshots") {
            content { includeGroup("io.github.youndie") }
        }
    }
}

rootProject.name = "pisar-rq8"
