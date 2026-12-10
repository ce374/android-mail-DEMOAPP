import org.jetbrains.kotlin.gradle.dsl.JvmTarget
/*
 * Copyright (c) 2026 Proton Technologies AG
 */

plugins {
    id("com.android.library")
    alias(libs.plugins.kotlin.serialization)
    kotlin("android")
    id("app-config-plugin")
}

android {
    namespace = "ch.protonmail.android.maildisplay.data"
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
    implementation(libs.bundles.module.data)
    implementation(libs.kotlin.serialization.json)

    implementation(project(":mail-display:domain"))
    implementation(project(":mail-attachments:domain"))
    implementation(project(":mail-conversation:domain"))
    implementation(project(":mail-label:domain"))
    implementation(project(":mail-snooze:domain"))
    implementation(project(":mail-message:domain"))
    implementation(libs.proton.core.user.domain)
    implementation(project(":mail-common:domain"))
    implementation(project(":mail-common:data"))
    implementation(project(":mail-session:domain"))
}
