/*
 * Copyright (c) 2026 Proton Technologies AG
 *
 * This file is part of Proton Mail and is licensed under GPL-3.0-or-later.
 */

import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.library")
    kotlin("android")
    kotlin("kapt")
    id("dagger.hilt.android.plugin")
    id("app-config-plugin")
}

android {
    namespace = "ch.protonmail.android.maildisplay.dagger"
    compileSdk = AppConfiguration.compileSdk.get()

    defaultConfig {
        minSdk = AppConfiguration.minSdk.get()
        lint.targetSdk = AppConfiguration.targetSdk.get()
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlin {
        compilerOptions {
            jvmTarget = JvmTarget.fromTarget("17")
        }
    }
}

dependencies {
    implementation(project(":mail-display:data"))
    implementation(project(":mail-display:domain"))
    implementation(project(":mail-display:presentation"))
    implementation(project(":mail-common:domain"))

    implementation(project(":mail-message:data"))
    implementation(project(":mail-conversation:data"))
    implementation(project(":mail-attachments:data"))

    kapt(libs.bundles.app.annotationProcessors)
    implementation(libs.dagger.hilt.android)
}
