import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("jvm") version "2.4.20"
    application
}

dependencies {
    // The owner's guarded mount over the official SDK: the token is checked on the transport's own
    // route (research §1.3, consequence 2). It brings kotlin-sdk-server 0.15.0 and Ktor 3.6.0.
    implementation("io.github.youndie:kore-mcp-jvm:0.1.17")
    implementation("io.ktor:ktor-server-cio:3.6.0")
    // To log what each client sends — the protocol revision — without consuming the body.
    implementation("io.ktor:ktor-server-double-receive:3.6.0")
    implementation("org.slf4j:slf4j-simple:2.0.17")
}

java {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_21) }
}

application {
    mainClass.set("pisar.rq5.MainKt")
}
