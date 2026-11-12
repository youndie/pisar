// RQ5's spike (B-07): an MCP server inside a JVM process, on 127.0.0.1. Not product code.
pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
        // kore-mcp, the owner's guarded MCP mount, is published here only.
        maven("https://reposilite.kotlin.website/snapshots") {
            content { includeGroup("io.github.youndie") }
        }
    }
}

rootProject.name = "pisar-rq5"
