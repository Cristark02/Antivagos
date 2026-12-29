# Arquitectura

```
Focus Timer <--D-Bus--> foco (usuario) <--UDP o QR--> Antivagos para Android
                          |                             |
                    foco-helper (root)             VpnService (DNS)
                      /etc/hosts
```

Cada app lleva su propia cuenta. Antivagos solo transmite los cambios.

## Mensaje
```json
{"type": "state", "rev": 7, "device": "pc-a1b2", "mode": "focus", "status": "running",
 "elapsed_ms": 754000, "duration_ms": 1500000, "mac": "..."}
```
- `mode`: `focus | short_break | long_break`; `status`: `stopped | running | paused`
- `type`: `state`, `hello` (pide el estado) o `ack` (confirma un `rev`)
- `mac`: HMAC-SHA256 en hexadecimal, con el código de emparejamiento, sobre los campos unidos con `|` en este orden: `type|rev|device|mode|status|elapsed_ms|duration_ms`. Campo ausente: cadena vacía
- La clave del HMAC son los bytes UTF-8 del código; el MAC va en minúsculas
- `state` lleva todos los campos; `ack`, solo `type`, `rev` y `device`; `hello`, solo `type` y `device`. Números enteros no negativos; `device` no vacío y sin `|`
- `device`: en `state`, quién hizo ese `rev` (no quién envía); en `ack` y `hello`, quién envía
- Con `stopped`, `mode`, `elapsed_ms` y `duration_ms` no significan nada: Focus Timer, parado, no los dice y el PC envía `focus`, 0 y 0
- Casos comunes a Go y Kotlin en `foco/vectors/messages.json`

### Buscar el ordenador
Antes de emparejar, el móvil no tiene el código y no puede firmar. Pregunta con `{"type":"find"}` y el PC contesta `{"type":"here"}`, tal cual y sin más campos: son los dos únicos mensajes sin `mac`. Solo dicen que hay un ordenador con Antivagos en la red, no cuál ni qué hace, y no cambian nada. El código nunca viaja: se copia a mano o va en el QR. Casos comunes en `foco/vectors/find.json`.

## Reglas
- Multicast `239.255.70.67:53570`, TTL 1
- Cambio hecho por el usuario: `rev + 1`, enviar 3 veces cada 100 ms. Mientras corre, repetir cada 5 s
- Cambio automático de fase: no sube `rev`; cada app lo hace sola. La repetición corrige diferencias de más de 2 s
- Gana el `rev` mayor; a igual `rev`, el `device` mayor. Repetidos y antiguos se ignoran
- Aplicar un cambio remoto NO genera otro envío (evita el eco)
- Contra el eco, un «cambio» con el mismo `mode`, `status`, duración y menos de 2 s de diferencia no cuenta
- Solo repite el autor. Con el mismo `rev` y `device`, la diferencia de 2 s se mide también a través del cambio de fase
- A un `hello` se responde si `rev > 0`; el `ack` se envía por cada `state` ajeno aceptado o repetido
- Al arrancar, encender la pantalla, despertar el PC o cambiar de red: `hello`. Si el último cambio propio sigue sin `ack`, antes se vuelve a enviar 3 veces
- El tiempo se mide con un reloj que cuenta la suspensión (`CLOCK_BOOTTIME`, `elapsedRealtime`)
- El multicast solo se oye en la interfaz que había al abrirlo: al cambiar de red se vuelve a abrir
- Se bloquea con `mode == focus` y `status` distinto de `stopped`

## QR
Si tras un cambio en el PC no llega un `ack` en 2 s, se ofrece un QR con el mismo `state` firmado, regenerado cada segundo. Solo de PC a móvil.
Es un enlace `foco://sync?m=<mensaje en base64url>` (o `foco://pair?c=<código>` para emparejar) que se abre con la cámara del móvil; la app no pide permiso de cámara.
La ventana de Linux pide la imagen por D-Bus al `foco` en marcha: `app.foco.Pomodoro`, método `QR(tipo)`. Caso común a Go y Kotlin en `foco/vectors/qr.json`.
Cualquier web puede abrir estos enlaces: `sync` exige un MAC válido y `pair` siempre pide confirmación.
Para que un escaneo cubra toda la sesión, las dos apps necesitan las mismas duraciones y el avance automático activado.

## Bloqueo
- Linux: `foco-helper` edita `/etc/hosts` y cierra procesos. Solo acepta `block`, `unblock`, `status` y `service ID on|off` por un socket Unix, y solo del usuario instalado; la lista la lee él de un fichero de root. `service` cambia un servicio de esa lista (nunca dominios ni procesos), no deja quitar ninguno durante un foco y se guarda en `/etc/foco/elegidos.json`, que manda sobre el `enabled` de la lista. Si `foco` desaparece 30 s, desbloquea
- Android: `VpnService` cuya única ruta es su DNS virtual; dominio bloqueado, NXDOMAIN
- Apps en Android, aparte de la VPN: `BloqueoApps` decide cuáles y cuándo; `TapaApps` lee cada 400 ms los avisos de uso, `Vigia` deduce qué está delante, y si es una elegida pone una ventana encima y va al inicio. Sin servicio propio: vive mientras viva `TimerService`
- Al encender el móvil o actualizar la app, `AlEncender` arranca `TimerService` solo si está emparejado o quedaba un foco a medias; el foco sigue con el tiempo apagado descontado y recupera el bloqueo, pero ese tiempo no suma en las estadísticas. Los focos infinitos o ya acabados no se recuperan

## Windows
- La app es la de escritorio de Tomato con el núcleo de Kotlin. `Escritorio` hace lo que en Android los servicios: mantiene la red (`RedEscritorio`), la vuelve a abrir si cambia la dirección de salida, y lleva la `Guardia`
- `antivagos-servicio.exe` (`foco/pc/windows/`) corre como SYSTEM, usa `bloqueo.Ayudante` y solo toca su bloque de `hosts`. Mismas órdenes que en Linux, por el socket Unix `C:\ProgramData\Antivagos\servicio.sock`; quién se conecta lo deciden los permisos de Windows
- Crea esa carpeta ya con sus permisos. Si existía y no es de Administradores, no se fía: la aparta con otro nombre, porque en `ProgramData` cualquiera puede crear carpetas. Un enlace no se sigue
- Con la lista dañada contesta con un error y no escribe nada: lo que hubiera bloqueado se quita al parar o a los 30 s
- Limpia al arrancar, al parar y a los 30 s sin señales. Si se cae, Windows lo reinicia a los 5 s. Su registro, `servicio.log`, está en la misma carpeta y solo lo lee un administrador
- El aspecto de Windows 11 está en `shared/src/jvmMain/.../foco/winui/`: colores en `Tema.kt`, piezas en `WinUi.kt`, pantallas propias en `AspectoWin.kt`, `TemporizadorWin.kt` y `GuiaWin.kt`. Las demás son las de Tomato con esos colores, letra y esquinas
- En la barra de tareas: `Vistazo.kt` saca tiempo y etapas del estado del temporizador, `IconoBarra.kt` llena el icono y pone sus botones (`ITaskbarList3`), y el relojito son `Relojito.kt` (cuándo), `Colocacion.kt` (dónde), `BarrasWindows.kt` (lee las barras) y `VentanaRelojito.kt`
- `scripts/instalador.ps1` crea `build/Antivagos-X.Y.Z-setup.exe` con Inno Setup (`foco/pc/windows/antivagos.iss`). Va todo a `Archivos de programa\Antivagos`, con su propio Java. El desinstalador limpia `hosts` también por su cuenta (`limpiar.iss`), y si no puede no desinstala
- Hay una sola copia de la app abierta por usuario (`UnaSola`): la segunda avisa a la primera y sale. `--oculto`, al iniciar sesión, la deja en la bandeja
- `instalar RUTA_DE_LA_APP`, `parar` y `quitar`, como administrador: los usa el instalador. `probar CARPETA` lo ejecuta sobre un `hosts` de prueba, sin permisos: lo usan los tests de Kotlin
- Los datos de la app van en `%APPDATA%\app.foco.pomodoro`

## Límites aceptados
- Sincroniza en la misma red o por QR
- Un DNS cifrado puesto a mano, un proxy u otra VPN pueden saltarse el bloqueo

## Paquete de Linux
`scripts/paquete.sh` crea `build/foco_VERSIÓN_ARQ.deb` sin root, con lo que hay en `foco/pc/paquete/`. Los tests lo instalan con el `dpkg` de verdad sobre una raíz temporal y órdenes falsas.

- El paquete no sabe a qué usuario atiende el ayudante, así que `foco-helper` no arranca hasta que exista `/etc/foco/usuario`. Lo crea «Activar», en la ventana: `pkexec foco activar` apunta el `PKEXEC_UID` y lo arranca. Vale el último que lo active.
- Abrir la ventana activa y arranca `foco.service` para ese usuario. En su primer arranque crea el código, con permisos 0600.
- `postinst` sustituye lo que dejó `install.sh`, y saca el usuario de su unidad. En la casa del usuario los guiones solo entran como él (`runuser`).
- `prerm` quita el bloqueo de `/etc/hosts` antes que nada. Solo si eso falla se detiene la desinstalación.
- La lista va en `/usr/share/foco/` y se copia a `/etc/foco/`. Al actualizar, se renueva solo si nadie la ha cambiado.

## Ventana de Linux
- `foco ventana`, `foco qr` y `foco emparejar` abren la misma aplicación (`app.foco.Ventana`): un programa de Python que va dentro del binario, en tres trozos de `foco/pc/respaldo/`: `ventana.py` (QR), `textos.py` (qué se dice de cada estado, sin GTK) y `principal.py`
- Dos pestañas: «Temporizador», para llevar el pomodoro sin abrir Focus Timer, y «Ajustes». Cerrarla no para nada: `foco.service` va aparte
- `Temporizador(accion)` acepta `empezar`, `pausar`, `seguir`, `saltar` y `parar`, y rechaza lo que no toca (`focustimer/ordenes.go`). `foco` se lo pide a Focus Timer, y el cambio vuelve por las señales de este como cualquier otro: así sale por la red una sola vez
- Solo una de esas acciones arranca Focus Timer si está cerrado, con `StartServiceByName`: queda en marcha sin ventana. Al acabar un descanso, Focus Timer espera confirmación: «seguir» llama entonces a `Session.Advance`, porque `Start` y `Resume` no hacen nada
- No decide nada: pregunta cada segundo a `foco` por D-Bus (`Estado`) y le pide los cambios: `Elegir(id, activo)`, `Avisar(activo)` y `Buscar()`, que saluda al móvil. Las claves de `Estado` están en `respaldo/estado.go`
- El código de emparejamiento solo sale por `QR("pair")`
- `foco/marca/capturar.py CARPETA` la retrata con datos inventados, sin tocar la sesión

## Guía rápida
- Los textos en español y los dibujos son los mismos en los dos: `foco/vectors/guia.json` los fija y lo miran los tests de Go y de Kotlin
- Los dibujos son una función del tiempo, `escena`, en `textos.py` y en `Guia.kt`: se cambian a la vez. `principal.py` y `DibujoGuia.kt` solo los pintan
- En Android son los pasos de `PrimerUso`; en Linux, la clase `Guia`, dentro de la misma ventana
