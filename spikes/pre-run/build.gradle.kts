import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("jvm") version "2.4.20"
    application
}

// sherpa-onnx publishes its JVM jars as release assets, not to Maven (research §1.2): they are read
// from the cache the downloads went to, at the version research pins.
val cache = providers.gradleProperty("cache").orElse("${System.getProperty("user.home")}/.cache/pisar-research").get()

dependencies {
    implementation(files("$cache/jars/sherpa-onnx-jvm-2.0.1.jar", "$cache/jars/sherpa-onnx-native-lib-osx-aarch64-2.0.1.jar"))
}

kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_25) } }
java { sourceCompatibility = JavaVersion.VERSION_25; targetCompatibility = JavaVersion.VERSION_25 }
application { mainClass.set("pisar.prerun.MainKt") }
