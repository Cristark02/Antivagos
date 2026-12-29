/*
 * Copyright (c) 2026 Nishant Mishra
 *
 * This file is part of Tomato - a minimalist pomodoro timer for Android.
 *
 * Tomato is free software: you can redistribute it and/or modify it under the terms of the GNU
 * General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 * Tomato is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without even
 * the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU General
 * Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with Tomato.
 * If not, see <https://www.gnu.org/licenses/>.
 */

import com.codingfeline.buildkonfig.compiler.FieldSpec.Type.BOOLEAN
import com.codingfeline.buildkonfig.compiler.FieldSpec.Type.INT
import com.codingfeline.buildkonfig.compiler.FieldSpec.Type.STRING
import org.gradle.api.tasks.testing.logging.TestExceptionFormat
import org.gradle.api.tasks.testing.logging.TestLogEvent
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.koin.compiler)

    alias(libs.plugins.buildKonfig)
}

tasks.withType(Test::class) {
    systemProperty("room.schemaDir", "$projectDir/schemas")
    inputs.dir("$rootDir/foco/vectors") // casos de Foco comunes con Go
    inputs.file("$rootDir/foco/docs/permisos.md") // los textos se comprueban contra él
    inputs.file("$rootDir/foco/blocklist.json")
    // Algunos tests revisan el código y el manifiesto
    inputs.dir("$rootDir/androidApp/src")
    inputs.dir("$projectDir/src/androidMain")
    // Uno revisa toda la carpeta temporal: en la común tropieza con lo que escriban otros programas
    systemProperty("java.io.tmpdir", temporaryDir.path)
    systemProperty("user.language", "es") // los tests de Foco esperan los textos en español
    systemProperty("user.country", "ES")
    testLogging {
        exceptionFormat = TestExceptionFormat.FULL
        events = setOf(TestLogEvent.PASSED, TestLogEvent.SKIPPED, TestLogEvent.FAILED)
        showStandardStreams = true
    }
}

koinCompiler {
    compileSafety.set(false)
}

compose.resources {
    publicResClass = true
}

kotlin {
    android {
        namespace = "org.nsh07.pomodoro.shared"
        compileSdk {
            version = release(libs.versions.app.targetSdk.get().toInt()) {
                minorApiLevel = libs.versions.app.minorApiLevel.get().toInt()
            }
        }
        minSdk = libs.versions.app.minSdk.get().toInt()

        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }

        androidResources {
            enable = true
        }

        withHostTest {}
    }

    jvm()

    sourceSets {
        commonMain.dependencies {
            implementation(libs.components.resources)
            implementation(libs.compose.ui)
            implementation(libs.compose.ui.graphics)
            implementation(libs.androidx.ui.tooling)
            implementation(libs.androidx.lifecycle.runtime)
            implementation(libs.androidx.lifecycle.viewmodel)
            implementation(libs.androidx.lifecycle.viewmodel.compose)
            implementation(libs.androidx.material3)
            implementation(libs.androidx.adaptive)

            implementation(libs.androidx.navigation3.ui)
            implementation(libs.androidx.compose.adaptive.navigation3)

            implementation(project.dependencies.platform(libs.koin.bom))
            implementation(libs.koin.core)
            implementation(libs.koin.compose)
            implementation(libs.koin.compose.viewmodel)

            implementation(libs.androidx.room.runtime)

            implementation(libs.vico.compose.m3)
            implementation(libs.material.kolor)

            implementation(libs.filekit.core) // file handling

            implementation(libs.kotlinx.serialization.json) // mensajes de Foco
        }

        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }

        androidMain.dependencies {
            implementation(libs.androidx.activity.compose)
            implementation(libs.androidx.core.ktx)

            implementation(libs.koin.android)
        }

        androidInstrumentedTest.dependencies {
            implementation(libs.androidx.junit)
            implementation(libs.androidx.espresso.core)
            implementation(libs.androidx.ui.test.junit4)
        }

        jvmMain.dependencies {
            implementation(libs.kotlinx.coroutines.swing)
            implementation(libs.androidx.sqlite.bundled)

            implementation(libs.filekit.dialogs.compose)

            implementation(libs.jlayer.player) // MP3 playback

            implementation(libs.qrcodegen) // QR de emparejar
            implementation(libs.jna.platform) // lo de Windows que Java no trae
        }

        jvmTest.dependencies {
            implementation(libs.androidx.room.testing)
            implementation(libs.androidx.sqlite.bundled)
            implementation(libs.zxing.core) // lee los QR con otra biblioteca
        }
    }
}

buildkonfig {
    packageName = "org.nsh07.pomodoro"
    defaultConfigs {
        buildConfigField(INT, "VERSION_CODE", libs.versions.app.versionCode.get())
        buildConfigField(STRING, "VERSION_NAME", libs.versions.app.versionName.get())
        buildConfigField(STRING, "DATABASE_NAME", "app_database")
    }

    targetConfigs {
        create("jvm") {
            buildConfigField(
                BOOLEAN,
                "DEBUG",
                if (
                    gradle.startParameter.taskNames.any {
                        it.contains("run", true)
                    }
                ) "true" else "false"
            )
        }
    }
}

dependencies {
    add("kspAndroid", libs.androidx.room.compiler)
    add("kspJvm", libs.androidx.room.compiler)
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}
