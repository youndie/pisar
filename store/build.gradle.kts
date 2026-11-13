plugins {
    alias(wip.plugins.kotlinJvm)
    alias(wip.plugins.kotlinSerialization)
    id("io.github.youndie.sborka.jvm")
    id("io.github.youndie.sborka.lint")
}

dependencies {
    // One SQLite file holds everything but the audio (B-20); the driver bundles its own SQLite, FTS5 in it.
    implementation("org.xerial:sqlite-jdbc:3.54.1.0")
    // transcript.json and meta.json, read as the files they are — the pipeline's output is a file contract.
    implementation(wip.kotlinx.serialization.json)
    // Snowball's Russian and English stemmers for the search index's stemmed column (B-21, research §1.5).
    implementation("org.apache.lucene:lucene-analysis-common:10.6.0")
    testImplementation(kotlin("test"))
    // The contract test: a transcript the pipeline writes is one the store reads.
    testImplementation(projects.pipeline)
}
