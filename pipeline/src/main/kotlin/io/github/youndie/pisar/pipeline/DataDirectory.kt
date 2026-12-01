package io.github.youndie.pisar.pipeline

import java.io.File

/**
 * Where pisar keeps its data when nothing says otherwise (B-67): the platform's per-user application data.
 * On macOS `~/Library/Application Support/pisar`. On Windows `%LOCALAPPDATA%\pisar-data`: local and not
 * roaming, because the models and the audio are gigabytes that must not follow a domain profile around; and
 * beside `%LOCALAPPDATA%\pisar`, never in it, because that is where the per-user MSI installs the app, and
 * its upgrade and its uninstall delete everything under that folder (WixRemoveFoldersEx, B-70).
 */
public fun defaultDataDirectory(
    os: String = System.getProperty("os.name"),
    env: Map<String, String> = System.getenv(),
    home: File = File(System.getProperty("user.home")),
): File =
    if (os.startsWith("Windows")) {
        (env["LOCALAPPDATA"]?.let(::File) ?: home.resolve("AppData/Local")).resolve("pisar-data")
    } else {
        home.resolve("Library/Application Support/pisar")
    }
