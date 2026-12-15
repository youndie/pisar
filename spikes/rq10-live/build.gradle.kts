import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("jvm") version "2.4.20"
    application
}

// sherpa-onnx v2.0.1, the jars the product's pipeline build fetched and checked (pipeline/build.gradle.kts).
val sherpa = "${System.getProperty("user.home")}/.gradle/caches/pisar/sherpa-onnx-2.0.1"

dependencies {
    implementation(files("$sherpa/sherpa-onnx-jvm-2.0.1.jar", "$sherpa/sherpa-onnx-native-lib-osx-aarch64-2.0.1.jar"))
}

kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_25) } }
java { sourceCompatibility = JavaVersion.VERSION_25; targetCompatibility = JavaVersion.VERSION_25 }
application { mainClass.set("pisar.rq10.MainKt") }
