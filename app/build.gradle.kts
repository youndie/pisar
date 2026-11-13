plugins {
    alias(wip.plugins.kotlinJvm)
    alias(wip.plugins.composeMultiplatform)
    alias(wip.plugins.composeCompiler)
    alias(wip.plugins.kotlinSerialization)
    id("io.github.youndie.sborka.jvm")
    id("io.github.youndie.sborka.lint")
}

kotlin {
    // An application, not a library: explicit API guards a published surface it does not have.
    explicitApi = org.jetbrains.kotlin.gradle.dsl.ExplicitApiMode.Disabled
}

dependencies {
    implementation(projects.pipeline)
    implementation(projects.store)
    implementation(projects.mcp)
    implementation(compose.desktop.currentOs)
    // The companion protocol's control messages (endpoint-companion-protocol).
    implementation(wip.kotlinx.serialization.json)
    // StateFlow for the screens' state holders.
    implementation(wip.kotlinx.coroutines.core)
    // The kit and the shell (research D6). toon-core has no release; the build is pinned.
    implementation("io.github.youndie:toon-core-desktop:0.1.0.13")
    implementation("io.github.youndie:appframe-desktop:0.3.0")
    testImplementation(kotlin("test"))
    // The Recording screen's states, clicked through on the real content (B-16).
    testImplementation(wip.compose.ui.test)
}

compose.desktop {
    application {
        mainClass = "io.github.youndie.pisar.app.MainKt"
    }
}
