plugins {
    alias(wip.plugins.kotlinJvm)
    id("io.github.youndie.sborka.jvm")
    id("io.github.youndie.sborka.lint")
}

dependencies {
    testImplementation(kotlin("test"))
}
