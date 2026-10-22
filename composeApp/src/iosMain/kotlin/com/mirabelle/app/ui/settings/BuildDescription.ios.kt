package com.mirabelle.app.ui.settings

import platform.Foundation.NSBundle

internal actual fun platformBuildDescription(): String? {
    val bundle = NSBundle.mainBundle
    val version =
        bundle.objectForInfoDictionaryKey("CFBundleShortVersionString") as? String ?: return null
    val build = bundle.objectForInfoDictionaryKey("CFBundleVersion") as? String ?: return null
    val environment =
        bundle.objectForInfoDictionaryKey("MirabelleEnvironment") as? String ?: return null
    return "Mirabelle $version ($build) · $environment"
}
