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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.MaterialTheme.shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.ApplicationScope
import androidx.compose.ui.window.Notification
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.isTraySupported
import androidx.compose.ui.window.rememberTrayState
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import kotlinx.coroutines.flow.update
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.nsh07.pomodoro.data.StateRepository
import org.nsh07.pomodoro.foco.AlmacenEscritorio
import org.nsh07.pomodoro.foco.IconoEnBarra
import org.nsh07.pomodoro.foco.PrimerUso
import org.nsh07.pomodoro.foco.Relojito
import org.nsh07.pomodoro.foco.Ventana
import org.nsh07.pomodoro.foco.winui.BarraWin
import org.nsh07.pomodoro.foco.winui.DialogoSalir
import org.nsh07.pomodoro.foco.winui.GuiaWin
import org.nsh07.pomodoro.foco.winui.LocalWin
import org.nsh07.pomodoro.ui.AppScreen
import org.nsh07.pomodoro.ui.LocalContentWindowInsets
import org.nsh07.pomodoro.ui.settingsScreen.viewModel.SettingsViewModel
import org.nsh07.pomodoro.ui.theme.TomatoTheme
import org.nsh07.pomodoro.utils.OS
import org.nsh07.pomodoro.utils.currentOS
import tomato.shared.generated.resources.Res
import tomato.shared.generated.resources.app_name
import tomato.shared.generated.resources.foco_pc_bandeja
import tomato.shared.generated.resources.foco_pc_bandeja_texto
import tomato.shared.generated.resources.logo

@Composable
fun ApplicationScope.AppWindow(
    settingsViewModel: SettingsViewModel = koinInject(),
    stateRepository: StateRepository = koinInject()
) {
    val isMacOS = currentOS == OS.MACOS
    val windowState: WindowState = koinInject()
    val windowVisible by stateRepository.windowVisible.collectAsState()

    val settingsState by settingsViewModel.settingsState.collectAsState()

    val pedida by Ventana.pedida.collectAsState()
    LaunchedEffect(pedida) { if (pedida > 0) stateRepository.windowVisible.value = true }

    val almacen = koinInject<AlmacenEscritorio>()
    val bandeja = rememberTrayState()
    val aviso = Notification(
        stringResource(Res.string.foco_pc_bandeja), stringResource(Res.string.foco_pc_bandeja_texto)
    )
    val cerrar = {
        stateRepository.windowVisible.value = false
        if (isTraySupported && !almacen.bandejaExplicada) {
            almacen.bandejaExplicada = true
            bandeja.sendNotification(aviso)
        }
    }

    if (currentOS == OS.WINDOWS) {
        val relojito = koinInject<Relojito>()
        LaunchedEffect(relojito) { relojito.servir() }
    }

    val windowViewModelStoreOwner = remember {
        object : ViewModelStoreOwner {
            override val viewModelStore = ViewModelStore()
        }
    }

    // En Windows, la barra de Windows: lleva el color del fondo (ver BarraTitulo.kt)
    val customWindowDecor = settingsState.customWindowDecor && currentOS != OS.WINDOWS
    val customWindowDecorsEnabled = customWindowDecor && !isMacOS

    CompositionLocalProvider(
        LocalViewModelStoreOwner provides windowViewModelStoreOwner,
        LocalContentWindowInsets provides {
            WindowInsets(
                top = if (customWindowDecor)
                    if (isMacOS) 28.dp else 32.dp
                else 0.dp
            )
        }
    ) {
        if (isTraySupported) {
            AppSystemTray(bandeja)
        }

        if (windowVisible) {
            key(customWindowDecor) {
                Window(
                    state = windowState,
                    onCloseRequest = cerrar,
                    title = stringResource(Res.string.app_name),
                    icon = painterResource(Res.drawable.logo),
                    undecorated = customWindowDecorsEnabled,
                    transparent = customWindowDecorsEnabled,
                    alwaysOnTop = BuildKonfig.DEBUG
                ) {
                    LaunchedEffect(pedida) {
                        if (pedida > 0) {
                            windowState.isMinimized = false
                            Ventana.traerDelante(window)
                        }
                    }

                    if (isMacOS && customWindowDecor) {
                        window.rootPane.apply {
                            putClientProperty("apple.awt.fullWindowContent", true)
                            putClientProperty("apple.awt.transparentTitleBar", true)
                            putClientProperty("apple.awt.windowTitleVisible", false)
                        }
                    }

                    val darkTheme = when (settingsState.theme) {
                        "dark" -> true
                        "light" -> false
                        else -> isSystemInDarkTheme()
                    }

                    val seed = settingsState.colorScheme

                    TomatoTheme(
                        darkTheme = darkTheme,
                        seedColor = seed,
                        blackTheme = settingsState.blackTheme
                    ) {
                        if (currentOS == OS.WINDOWS) {
                            BarraWin(window)
                            IconoEnBarra(window)
                        }
                        Box(
                            Modifier
                                .then(
                                    if (customWindowDecorsEnabled && windowState.placement == WindowPlacement.Floating)
                                        Modifier.clip(shapes.small)
                                    else Modifier
                                )
                                .background(if (currentOS == OS.WINDOWS) LocalWin.current.fondo else colorScheme.surface)
                        ) {
                            val primerUso = koinInject<PrimerUso>()
                            val paso by primerUso.paso.collectAsState()
                            paso?.let { GuiaWin(primerUso, it) }
                                ?: AppScreen(isAODEnabled = settingsState.aodEnabled)
                            val saliendo by Ventana.saliendo.collectAsState()
                            if (saliendo) DialogoSalir({ Ventana.preguntarSalir(false) }, ::exitApplication)

                            AnimatedVisibility(
                                windowState.placement != WindowPlacement.Fullscreen &&
                                        customWindowDecor,
                                enter = expandVertically(),
                                exit = shrinkVertically()
                            ) {
                                AppTitleBar(
                                    windowFloating = windowState.placement == WindowPlacement.Floating,
                                    onMinimize = { windowState.isMinimized = true },
                                    onMaximizeRestore = {
                                        if (windowState.placement == WindowPlacement.Floating)
                                            windowState.placement = WindowPlacement.Maximized
                                        else windowState.placement = WindowPlacement.Floating
                                    },
                                    onClose = cerrar
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}