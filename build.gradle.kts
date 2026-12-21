// Plugins are declared once here and applied in the modules, so every module resolves them from
// the same classloader. The sborka version is the one the settings plugin is pinned at.
plugins {
    alias(wip.plugins.kotlinJvm) apply false
    alias(wip.plugins.composeMultiplatform) apply false
    alias(wip.plugins.composeCompiler) apply false
    alias(wip.plugins.kotlinSerialization) apply false
    id("io.github.youndie.sborka.jvm") version "0.5.0.148" apply false
    id("io.github.youndie.sborka.lint") version "0.5.0.148" apply false
    id("io.github.youndie.sborka.mutation") version "0.5.0.148" apply false
}
