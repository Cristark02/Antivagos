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

package org.nsh07.pomodoro

import androidx.compose.ui.window.application
import androidx.compose.ui.window.isTraySupported
import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.filesDir
import io.github.vinceglb.filekit.path
import org.koin.core.context.startKoin
import org.nsh07.pomodoro.data.StateRepository
import org.nsh07.pomodoro.di.arrancarFoco
import org.nsh07.pomodoro.di.dbModule
import org.nsh07.pomodoro.di.desktopModule
import org.nsh07.pomodoro.di.flavorModule
import org.nsh07.pomodoro.di.flavorUiModule
import org.nsh07.pomodoro.di.focoModule
import org.nsh07.pomodoro.di.servicesModule
import org.nsh07.pomodoro.di.viewModels
import org.nsh07.pomodoro.foco.UnaSola
import org.nsh07.pomodoro.foco.Ventana
import java.io.File

fun main(args: Array<String>) {
    FileKit.init(appId = "app.foco.pomodoro")
    val una = UnaSola(File(FileKit.filesDir.path))
    if (!una.abrir(Ventana::pedir)) return
    una.use { abrirAntivagos(oculto = "--oculto" in args && isTraySupported) }
}

/** @param oculto al iniciar sesión: solo en la bandeja */
private fun abrirAntivagos(oculto: Boolean) = application {
    val koin = startKoin {
        modules(
            dbModule,
            servicesModule,
            desktopModule,
            viewModels,
            flavorModule,
            flavorUiModule,
            focoModule
        )
    }.koin
    if (oculto) koin.get<StateRepository>().windowVisible.value = false
    koin.arrancarFoco()

    AppWindow()
}