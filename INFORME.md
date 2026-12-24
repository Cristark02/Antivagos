# Informe por bloques

## 00 Base (reconstruida)

Reconstruida desde `git log`, los cambios y `PLAN.md`; puede faltar algún detalle.

- **Hecho**: Tomato compila con identidad propia (`app.foco.pomodoro`, nombre «Foco») y puede convivir con el original. Módulo Go vacío en `foco/pc/`. `CREDITS.md` enlazado desde `README.md`. Cambios en `androidApp/build.gradle.kts` y en los textos `app_name`.
- **Comprobado**: los tests de Tomato pasan y el APK compila. NO demuestra que se instale ni que conviva con Tomato: no se ha probado en un móvil.
- **Pendiente que puede hacer Claude**: nada.
- **Pendiente que necesita al usuario**: instalar el APK en el móvil (`PRUEBAS.md`, 00), porque hace falta un dispositivo.
- **Revisar en el futuro**: el SDK se encuentra por `local.properties`, que no va en git; en otro equipo hay que crearlo. Los paquetes siguen llamándose como en Tomato, a propósito, para poder traer sus novedades.
- **Cambios respecto al plan**: nada.

## 01 PC: mensajes y reglas (reconstruida)

Reconstruida desde `git log`, los cambios y `PLAN.md`; puede faltar algún detalle.

- **Hecho**: mensajes firmados, reglas para decidir qué cambio gana y envío por UDP multicast, en `foco/pc/sincro/`. Casos comunes para Go y Kotlin en `foco/vectors/messages.json`.
- **Comprobado**: con una red en memoria, los cambios llegan con el mismo tiempo aunque los relojes no coincidan, los simultáneos acaban igual en los dos lados, no hay ecos y quien llega tarde se pone al día. Dos procesos reales se sincronizan por multicast dentro del mismo equipo. NO demuestra que funcione en una wifi real, donde el router puede filtrar el multicast.
- **Pendiente que puede hacer Claude**: nada propio de este bloque.
- **Pendiente que necesita al usuario**: probar en su wifi con el móvil, cuando esté el bloque 05.
- **Revisar en el futuro**: la firma evita cambios de quien no tenga el código, pero los mensajes no van cifrados.
- **Cambios respecto al plan**: el `device` de un mensaje es el del autor del cambio, no el de quien envía, y solo el autor repite cada 5 s. Así el desempate da lo mismo en todos y no se corrigen el uno al otro.

## 02 PC: conexión con Focus Timer (reconstruida)

Reconstruida desde `git log`, los cambios y `PLAN.md`; puede faltar algún detalle.

- **Hecho**: `foco` escucha y controla Focus Timer por D-Bus, sin modificarlo (`foco/pc/focustimer/`, `foco/pc/main.go`).
- **Comprobado**: con un Focus Timer falso, cada acción genera un solo cambio, los estados remotos se aplican sin rebotar y se recupera de un reinicio. El ajuste del tiempo se comprobó también con la versión 1.1.7 real, aislada. NO demuestra el uso diario con la aplicación del usuario.
- **Pendiente que puede hacer Claude**: nada.
- **Pendiente que necesita al usuario**: los pasos de `PRUEBAS.md`, 02, porque hay que manejar su sesión de escritorio.
- **Revisar en el futuro**: fijar el tiempo usa `Rewind` con un intervalo negativo, que no está documentado; una versión nueva de Focus Timer podría romperlo. Redondea a segundos.
- **Cambios respecto al plan**: nada importante.

## 03 PC: bloqueo e instalador (reconstruida)

Reconstruida desde `git log`, los cambios y `PLAN.md`; puede faltar algún detalle.

- **Hecho**: bloqueo por `/etc/hosts` y cierre de programas de la lista mediante un ayudante con permisos de root (`foco/pc/bloqueo/`, `helper.go`); instalador y desinstalador; el código y el `rev` se conservan entre reinicios.
- **Comprobado**: sobre ficheros temporales, el bloque se pone y se quita sin tocar el resto, se recupera de cortes y caduca a los 30 s sin señales. El ayudante solo atiende al usuario instalado. Los guiones tienen sintaxis correcta y `--dry-run` lista sus cambios. NO demuestra la instalación real ni que los navegadores respeten el bloqueo: `install.sh` no se ha ejecutado nunca.
- **Pendiente que puede hacer Claude**: enviar `hello` al cambiar de red o despertar el equipo (bloque 08, si las pruebas fallan ahí).
- **Pendiente que necesita al usuario**: instalar y seguir `PRUEBAS.md`, 03, porque requiere root.
- **Revisar en el futuro**: un navegador con DNS seguro puede saltarse `/etc/hosts`. Al reinstalar se conserva la lista de `/etc/foco/`, así que no recibe los servicios nuevos.
- **Cambios respecto al plan**: `foco` también guarda el `rev` y arranca sin red, para no ignorar cambios tras reiniciar.

## 04 Android: sincronización en el temporizador

- **Hecho**: la lógica de sincronización del móvil, **todavía sin conectar a la app ni a la red**; instalando hoy el APK no se sincroniza nada. En `shared/.../foco/`: `Mensaje.kt` (formato y firma), `Nodo.kt` (qué cambio gana) y `Sincronizador.kt` (une el nodo con el temporizador). `TimerManager.kt` sabe aplicar un estado remoto y avisar de lo que hace el usuario.
- **Comprobado**: 172 tests de Kotlin sin fallos ni saltados, los de Go en verde y el APK compila. Los mensajes dan lo mismo que en Go con los casos comunes; un estado remoto deja bien modo, tiempo, pausa y alarma; empezar, pausar, saltar y reiniciar generan un cambio cada uno; sincronizar no cuenta dos veces el mismo tiempo. No se ha modificado ningún test existente. NO demuestran nada en un móvil: la red es de memoria y el reloj, la alarma y el almacenamiento son falsos. Tampoco hay test del guardado real de `remote_duration` en Android (`SharedPreferencesTimerStateStore.kt`), solo compila.
- **Pendiente que puede hacer Claude** (todo en el bloque 05):
  - Crear `Sincronizador` en la app, con red, reloj y `rev` guardado.
  - Al llegar un estado remoto, actualizar servicio, notificación, widget, No molestar y alarma que esté sonando.
  - Corregir dos choques previstos en `TimerService`, vistos leyendo el código y sin reproducir: al parar la alarma con avance automático podría pausar la fase que el PC ya ha empezado, y la notificación calcula el progreso con la duración del tema, no con la remota.
- **Pendiente que necesita al usuario**: comprobar en el móvil que el temporizador sigue igual que antes (`PRUEBAS.md`, 04).
- **Revisar en el futuro**:
  - `SettingsViewModelTest`, de Tomato, falló una vez por esperar más de 5 s con el equipo cargado; después no ha vuelto a fallar. Parece inestable, sin causa confirmada.
  - El compilador de Kotlin se quedó sin memoria una vez, tras 40 min de compilaciones, con el límite de 2 GB de `gradle.properties`. La verificación final se hizo con 3 GB (`GRADLE_OPTS=-Dorg.gradle.jvmargs=-Xmx3g`); el proyecto no se ha cambiado.
  - Las estadísticas prefieren contar de menos: el tiempo que el móvil no ha medido no aparece, y si se encadenan dos fases del mismo modo sin que se entere, puede faltar parte de la segunda.
  - `TimerManager.kt` es donde más probable es un conflicto al traer novedades de Tomato.
- **Cambios respecto al plan**: el cambio en `TimerManager.kt` (141 líneas añadidas y 25 quitadas) es mayor de lo deseable, pero está en un solo fichero; el resto de Tomato apenas cambia. Se añade kotlinx.serialization para leer JSON y un tope de 1024 bytes por mensaje, porque uno muy anidado, enviado por cualquiera en la red, podía cerrar la app.
