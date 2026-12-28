package org.nsh07.pomodoro.foco

import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

/** Como `stringResource`, para lo que no es una pantalla. Está en composeResources/values/foco.xml */
internal fun texto(recurso: StringResource, vararg datos: Any): String =
    runBlocking { getString(recurso, *datos) }
