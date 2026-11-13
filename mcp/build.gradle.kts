plugins {
    alias(wip.plugins.kotlinJvm)
    alias(wip.plugins.kotlinSerialization)
    id("io.github.youndie.sborka.jvm")
    id("io.github.youndie.sborka.lint")
}

val ktor = wip.versions.ktor.get()

dependencies {
    implementation(projects.store)
    // The owner's guarded mount over the official SDK: the bearer token is checked on the transport's own
    // route (research §1.3, consequence 2). It brings kotlin-sdk-server 0.15.0 and Ktor 3.6.0.
    implementation("io.github.youndie:kore-mcp:0.1.17")
    implementation("io.ktor:ktor-server-cio:$ktor")
    implementation(wip.kotlinx.serialization.json)
    testImplementation(kotlin("test"))
    // A real MCP client, the SDK's own, over streamable HTTP: what B-23's acceptance calls the tools from.
    testImplementation("io.modelcontextprotocol:kotlin-sdk-client:0.15.0")
    testImplementation("io.ktor:ktor-client-cio:$ktor")
}

// `./gradlew :mcp:serve -Pstore=<pisar.db> -Pstate=<dir> [-Pimport=<recording>]`: the server on its own,
// for a real client pointed at it by hand.
tasks.register<JavaExec>("serve") {
    group = "application"
    description = "Serves a store over MCP on loopback"
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass.set("io.github.youndie.pisar.mcp.ServeKt")
    val store = providers.gradleProperty("store")
    val state = providers.gradleProperty("state")
    val import = providers.gradleProperty("import")
    argumentProviders.add(
        CommandLineArgumentProvider {
            listOf("--store", store.get(), "--state", state.get()) +
                (import.orNull?.let { listOf("--import", it) } ?: emptyList())
        },
    )
}
