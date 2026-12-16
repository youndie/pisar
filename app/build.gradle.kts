plugins {
    alias(wip.plugins.kotlinJvm)
    alias(wip.plugins.composeMultiplatform)
    alias(wip.plugins.composeCompiler)
    alias(wip.plugins.kotlinSerialization)
    alias(wip.plugins.ksp)
    id("io.github.youndie.viddik") version "0.8.1.67"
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
    implementation("io.github.youndie:toon-core-desktop:0.1.1") // LOCAL-TMP B-51
    implementation("io.github.youndie:appframe-desktop:0.3.1.47")
    testImplementation(kotlin("test"))
    // The Recording screen's states, clicked through on the real content (B-16).
    testImplementation(wip.compose.ui.test)
}

// The bundle (B-30): the companion built by SwiftPM and carried in the app's resources, where
// AppPaths finds it; the usage strings the permission prompts show; the entitlements the hardened
// runtime asks for. Signing and notarization are the owner's: they run only when their properties are set.
val signIdentity = providers.gradleProperty("pisar.sign.identity")
val companionPackage = rootProject.layout.projectDirectory.dir("companion-macos")

// The Swift companion builds against the macOS SDK and nowhere else (B-60): on another OS the app's
// resources carry no companion, and AppPaths reports it missing.
val onMac =
    providers
        .systemProperty("os.name")
        .get()
        .startsWith("Mac")

val buildCompanion =
    tasks.register<Exec>("buildCompanion") {
        description = "Builds the capture companion for the bundle"
        workingDir = companionPackage.asFile
        commandLine("swift", "build", "-c", "release", "--product", "pisar-companion")
        inputs.dir(companionPackage.dir("Sources"))
        inputs.file(companionPackage.file("Package.swift"))
        inputs.file(companionPackage.file("Info.plist"))
        outputs.file(companionPackage.file(".build/release/pisar-companion"))
    }

val companionResources =
    tasks.register<Copy>("companionResources") {
        description = "Puts the companion where the bundle's resources come from"
        dependsOn(buildCompanion)
        from(companionPackage.file(".build/release/pisar-companion"))
        into(layout.buildDirectory.dir("bundle-resources/macos-arm64"))
    }

// A notarized bundle needs every executable signed with the hardened runtime, the companion too.
val signCompanion =
    tasks.register<Exec>("signCompanion") {
        description = "Signs the bundled companion, when pisar.sign.identity is set"
        dependsOn(companionResources)
        val identity = signIdentity
        val entitlements =
            layout.projectDirectory
                .file("macos/companion-entitlements.plist")
                .asFile.path
        val target = layout.buildDirectory.file("bundle-resources/macos-arm64/pisar-companion")
        onlyIf { identity.isPresent }
        executable = "codesign"
        argumentProviders.add(
            CommandLineArgumentProvider {
                listOf(
                    "--force",
                    "--options",
                    "runtime",
                    "--timestamp",
                    "--entitlements",
                    entitlements,
                    "--sign",
                    identity.get(),
                ) +
                    target.get().asFile.path
            },
        )
    }

// The Windows companion (B-68): companion-windows, built by CMake and MSVC and carried in the bundle's
// resources as the Swift one is on macOS. The build directory sits under Gradle's home, on a short path:
// MSBuild's file tracker fails on paths near 260 characters, and it is built from clean every time it is
// built at all, because that tracker cannot be trusted with headers on long paths (companion-windows §8).
val onWindows =
    providers
        .systemProperty("os.name")
        .get()
        .startsWith("Windows")
val windowsCompanionSource = rootProject.layout.projectDirectory.dir("companion-windows")
val windowsCompanionBuild = gradle.gradleUserHomeDir.resolve("caches/pisar/companion-windows")
val windowsCompanionExe = windowsCompanionBuild.resolve("Release/pisar-companion.exe")

val configureCompanionWindows =
    tasks.register<Exec>("configureCompanionWindows") {
        description = "Configures the Windows companion's CMake build"
        inputs.file(windowsCompanionSource.file("CMakeLists.txt"))
        outputs.file(windowsCompanionBuild.resolve("CMakeCache.txt"))
        commandLine("cmake", "-S", windowsCompanionSource.asFile.path, "-B", windowsCompanionBuild.path, "-A", "x64")
    }

val buildCompanionWindows =
    tasks.register<Exec>("buildCompanionWindows") {
        description = "Builds the Windows capture companion and its tests"
        dependsOn(configureCompanionWindows)
        inputs.dir(windowsCompanionSource.dir("src"))
        inputs.dir(windowsCompanionSource.dir("tests"))
        inputs.file(windowsCompanionSource.file("CMakeLists.txt"))
        outputs.file(windowsCompanionExe)
        outputs.file(windowsCompanionBuild.resolve("Release/companion-tests.exe"))
        commandLine("cmake", "--build", windowsCompanionBuild.path, "--config", "Release", "--clean-first")
    }

val testCompanionWindows =
    tasks.register<Exec>("testCompanionWindows") {
        description = "Runs the Windows companion's tests: the fixtures, the session, the binary on real pipes"
        dependsOn(buildCompanionWindows)
        commandLine(windowsCompanionBuild.resolve("Release/companion-tests.exe").path)
    }

val companionWindowsResources =
    tasks.register<Copy>("companionWindowsResources") {
        description = "Puts the Windows companion where the bundle's resources come from"
        dependsOn(buildCompanionWindows)
        from(windowsCompanionExe)
        into(layout.buildDirectory.dir("bundle-resources/windows-x64"))
    }

compose.desktop {
    application {
        mainClass = "io.github.youndie.pisar.app.MainKt"
        nativeDistributions {
            targetFormats(
                org.jetbrains.compose.desktop.application.dsl.TargetFormat.Dmg,
                org.jetbrains.compose.desktop.application.dsl.TargetFormat.Msi,
            )
            packageName = "pisar"
            // jpackage on macOS refuses a first number of 0, so the installers carry the product's version
            // with its first number one higher: 0.1.0 is 1.1.0 (B-74). It only grows, which an MSI upgrade
            // needs (B-70). `pisar.packageVersion` builds another one.
            packageVersion =
                providers
                    .gradleProperty("pisar.packageVersion")
                    .orElse(
                        providers.gradleProperty("version").map { product ->
                            val (major, minor, patch) = product.split('.')
                            "${major.toInt() + 1}.$minor.$patch"
                        },
                    ).get()
            description = "Records calls on this computer, transcribes them here, and serves them to agents"
            vendor = "youndie"
            // The store, MCP's HTTP client and server, Lucene and the native libraries reach for modules
            // jlink would leave out; the whole runtime is carried until the list is measured.
            includeAllModules = true
            appResourcesRootDir.set(layout.buildDirectory.dir("bundle-resources"))
            // The MSI (B-70): per user, so no administrator is needed; a Start menu entry; one upgrade code
            // for every version, so the next MSI replaces this one in place. Not signed: there is no
            // certificate, and SmartScreen warns once.
            windows {
                menuGroup = "pisar"
                menu = true
                shortcut = false
                perUserInstall = true
                dirChooser = false
                upgradeUuid = "6f1d8a2e-5c3b-4e7a-9d41-2b8c0f7e6a53"
            }
            macOS {
                bundleID = "io.github.youndie.pisar"
                minimumSystemVersion = "26.0"
                dockName = "pisar"
                entitlementsFile.set(layout.projectDirectory.file("macos/entitlements.plist"))
                runtimeEntitlementsFile.set(layout.projectDirectory.file("macos/runtime-entitlements.plist"))
                infoPlist {
                    extraKeysRawXml =
                        """
                        <key>NSAudioCaptureUsageDescription</key>
                        <string>pisar records the audio of the call you start recording. Nothing leaves this Mac.</string>
                        <key>NSMicrophoneUsageDescription</key>
                        <string>pisar records your microphone as your side of the call. Nothing leaves this Mac.</string>
                        """.trimIndent()
                }
                signing {
                    sign.set(signIdentity.map { true }.orElse(false))
                    identity.set(signIdentity)
                }
                notarization {
                    appleID.set(providers.environmentVariable("PISAR_NOTARY_APPLE_ID"))
                    password.set(providers.environmentVariable("PISAR_NOTARY_PASSWORD"))
                    teamID.set(providers.environmentVariable("PISAR_NOTARY_TEAM_ID"))
                }
            }
        }
    }
}

if (onMac) {
    tasks.matching { it.name == "prepareAppResources" }.configureEach { dependsOn(companionResources, signCompanion) }
}

if (onWindows) {
    tasks.matching { it.name == "prepareAppResources" }.configureEach { dependsOn(companionWindowsResources) }
    // RealCompanionTest runs against the companion of the OS the tests run on.
    tasks.named<Test>("test") {
        dependsOn(buildCompanionWindows)
        systemProperty("pisar.companion", windowsCompanionExe.path)
    }
    tasks.named("check") { dependsOn(testCompanionWindows) }
}

// Screenshots of the designed states (B-27): a fixture per state a screen document ticks and names in its
// `design:` block, named as that state's reference; `check` verifies them against goldens recorded on
// this Mac. Parity with the frozen references is reported by `viddikDesignParity`, not gated, until
// stage 5 draws the screens to the design.
viddik {
    verifyOnCheck.set(true)
    designDir.set(
        rootProject.layout.projectDirectory
            .dir("reference/design/references")
            .asFile.path,
    )
    designStrict.set(false)
    // A golden is what one renderer draws, and Windows anti-aliases glyphs differently from macOS: each OS
    // family verifies against its own set (B-64). The Mac's stay in viddik's default, src/test/snapshots.
    if (providers.systemProperty("os.name").get().startsWith("Windows")) {
        snapshotsDir.set("src/test/snapshots-windows")
        // Two Windows machines draw InkGouache's paper texture a few levels apart: the CI runner and the
        // machine that recorded the set differed in 97 fixtures by a channel delta of 3 or 4 of 255, and in
        // nothing else (B-65). A pixel within 4 of its golden counts as the same; every real change seen so
        // far moved pixels by 48 to 220.
        channelTolerance.set(4)
    }
}

// `./gradlew :app:demoCall -Pcall=<wav> -Pmic=<wav> -Pout=<dir> [-Pport=<n>]`: B-81's demo call, a WAV pair
// replayed in real time through the live layer and served over MCP for agents to follow. Not in the app.
tasks.register<JavaExec>("demoCall") {
    group = "application"
    description = "Replays a WAV pair as a call being recorded, served over MCP"
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass.set("io.github.youndie.pisar.app.demo.DemoCallKt")
    val call = providers.gradleProperty("call")
    val mic = providers.gradleProperty("mic")
    val out = providers.gradleProperty("out")
    val port = providers.gradleProperty("port")
    argumentProviders.add(
        CommandLineArgumentProvider {
            listOf("--call", call.get(), "--mic", mic.get(), "--out", out.get()) +
                (port.orNull?.let { listOf("--port", it) } ?: emptyList())
        },
    )
    jvmArgs("--enable-native-access=ALL-UNNAMED")
}
