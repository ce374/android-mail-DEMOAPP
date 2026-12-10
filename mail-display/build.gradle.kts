/*
 * Copyright (c) 2026 Proton Technologies AG
 *
 * This file is part of Proton Mail and is licensed under GPL-3.0-or-later.
 */

plugins {
    id("com.android.library")
    kotlin("android")
    id("app-config-plugin")
}

android {
    namespace = "ch.protonmail.android.maildisplay"
    compileSdk = AppConfiguration.compileSdk.get()

    defaultConfig {
        minSdk = AppConfiguration.minSdk.get()
        lint.targetSdk = AppConfiguration.targetSdk.get()
    }
}

dependencies {
    api(project(":mail-display:dagger"))
    api(project(":mail-display:data"))
    api(project(":mail-display:domain"))
    api(project(":mail-display:presentation"))
}
