/*
 * Copyright (c) 2026 Proton Technologies AG
 *
 * This file is part of Proton Mail and is licensed under GPL-3.0-or-later.
 */

plugins {
    `java-library`
    kotlin("jvm")
    id("dagger.hilt.android.plugin")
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
