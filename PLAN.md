# Plan

Estados: `[ ]` pendiente, `[~]` a medias, `[x]` cerrado, `[!]` bloqueado (necesita al usuario). Detalle en `foco/docs/bloques/NN.md`.

- [x] 00 Base: compilar Tomato y darle identidad propia
- [x] 01 PC: mensajes y reglas de sincronización
- [x] 02 PC: conexión con Focus Timer
- [x] 03 PC: bloqueo e instalador
- [x] 04 Android: sincronización en el temporizador
- [x] 05 Android: red local y permisos
- [x] 06 Android: bloqueo por DNS
- [x] 07 QR de respaldo
- [x] 08 Cierre: revisión y lista de pruebas
- [x] 09 Identidad: logo propio en todas partes
- [x] 10 Aplicación de Linux: todo sin terminal
- [ ] 11 Paquete .deb con doble clic
- [ ] 12 Pulir el móvil
- [ ] 13 README y cierre

## Traspaso
Máximo 15 líneas. Se REESCRIBE al cerrar cada bloque. Solo lo que no se deduce del código.

- FASE 2 (bloques 09 a 13): convertirlo en un producto redondo. Ya funciona en un Pixel 7a y un PC reales: sincronización en los dos sentidos, bloqueo en ambos, búsqueda por wifi y QR. No lo rompas. Lee el primer apartado de `INFORME.md`.
- El usuario no está: decide tú. «PC» significa Linux. No uses su móvil, aunque esté conectado, ni su sesión de escritorio.
- Bloque 10 cerrado; sigue el 11. En el equipo del usuario está instalada la versión anterior: ni ventana, ni icono, ni orden `service` hasta que repita `install.sh`.
- Para el `.deb`: hay que llevar también `app.foco.Ventana.desktop`, los iconos y las dependencias de Python de la ventana (`python3-gi gir1.2-gtk-4.0 gir1.2-adw-1`), y conservar `/etc/foco/elegidos.json` al actualizar.
- La versión del PC es una constante de `main.go`; un test exige que sea la `app-versionName` del móvil.
- Lo nuevo de la fase 2 no se ha ejecutado en un móvil ni con root, y nada se ha subido ni enviado.
- El SDK está en `~/Android/Sdk` (por `local.properties`, que no va en git). Id instalado en depuración: `app.foco.pomodoro.debug`.
- Si algo falla en las pruebas, lo previsto: cámara sin `foco://` → `foco/docs/bloques/07.md`; apps que se saltan el DNS → ampliar `foco/blocklist.json` (la ya instalada en `/etc/foco/` no se actualiza sola).
- Las reglas del nodo están dos veces, `nodo.go` y `Nodo.kt`: se cambian a la vez. `Nodo.Oido()` solo es para la ventana.
- Los iconos no se editan (`foco/marca/generar.py`). Si cambia la ventana, repite `foco/marca/capturar.py foco/marca/capturas` y míralas.
- Un test revisa el código fuente de `ConsultaDns`, `FiltroDns` y `BloqueoVpnService`: si se renombran o se les añade un registro, falla. Otro, los enlaces de «Acerca de» y la ficha de `fastlane/`.
- Para probar con el Focus Timer real, o la ventana, sin tocar la sesión del usuario: bus sin servicios activables, `HOME` y `XDG_RUNTIME_DIR` temporales y `GDK_BACKEND=broadway`, las cuatro cosas. Con `unshare -rn` se puede además usar la red y el ayudante de verdad; ciérralo con KILL, que ignora TERM.
- Si Kotlin da `OutOfMemoryError`: `GRADLE_OPTS=-Dorg.gradle.jvmargs=-Xmx3g`. `SettingsViewModelTest` (de Tomato) falló una vez por tiempo con el equipo cargado.

## Decisiones tomadas
Una línea por decisión, con el motivo.

- Un solo fork (Tomato): ya trae interfaz, servicio, Live Updates, alarmas y botón de ajustes rápidos.
- Focus Timer no se modifica: se controla por D-Bus y se actualiza solo.
- El filtro DNS se escribe propio y pequeño; DNSNet se usa como referencia porque su motor en Rust es demasiado para una lista corta.
- Sin servidor: UDP multicast, y QR si los equipos no se ven.
- Se envía el tiempo transcurrido, no la hora: da igual que los relojes no coincidan.
- Permisos opcionales y explicados en `foco/docs/permisos.md`; sin cámara, porque el QR es un enlace.
- La pausa mantiene el bloqueo: si no, pausar sería la forma de saltárselo.
- Id `app.foco.pomodoro` (nombre visible Foco): neutro y distinto del de Tomato; `namespace` y paquetes no cambian. Se cambia `app_name`, así Ajustes y Acerca de también dicen Foco.
- El `device` de un `state` es el del autor del cambio, no el del que envía: así el desempate da lo mismo en todos.
- Solo el autor repite cada 5 s: con los dos repitiendo, se corregirían el uno al otro.
- El nodo no tiene reloj ni hilos propios (reloj inyectado y `Tick`): las pruebas de plazos no esperan de verdad.
- Focus Timer se adelanta con `Rewind` y un intervalo negativo: no está documentado, pero es la única forma de fijar el tiempo transcurrido. Comprobado con la 1.1.7 real. Redondea a segundos.
- Fin de fase automático: `FinishedTime` y la siguiente empieza a esa misma hora (o se queda esperando actividad). Lo demás cuenta como del usuario, incluida la pausa al bloquear la pantalla o al cerrar la app.
- Una fase sin empezar o acabada sin confirmar se cuenta como `paused`: su tiempo no avanza y mantiene el bloqueo.
- `foco` no arranca Focus Timer si está cerrado: abrir una app que el usuario ha cerrado molesta. Al abrirla, se pone como el estado compartido.
- El `device` del PC es un resumen de `/etc/machine-id`: estable y sin nada que guardar.
- El bloque de `hosts` va al final: así un corte al escribir no puede dañar lo del usuario.
- El ayudante cierra con SIGTERM los procesos de `linux_proc` del usuario instalado, también los que se abran durante el foco.
- `foco` repite `block` cada 10 s y solo pide `unblock` si antes bloqueó: al arrancar aún no sabe el estado, y los restos caducan a los 30 s. Al cerrarse no desbloquea.
- Con Focus Timer cerrado a media fase, el bloqueo sigue (como una pausa) hasta que se abra o el móvil cambie de fase.
- El `rev` se guarda en `~/.local/state/foco/rev`; tras reiniciar no se contesta a `hello` hasta tener un estado con autor.
- Una lista ya instalada en `/etc/foco/` no se sobrescribe al reinstalar: puede tener cambios del usuario.
- El JSON en Kotlin usa kotlinx.serialization: es la biblioteca oficial y vale en `commonMain`.
- El móvil descarta mensajes de más de 1024 bytes: uno muy anidado, sin firma válida, podía cerrar la app.
- La duración remota manda solo en esa fase y se guarda; los ajustes del tema no cambian.
- El foco infinito se envía como 24 h y se reconoce al volver: el protocolo no tiene otra forma de decirlo.
- Al llegar otro modo, el ciclo avanza hasta el siguiente que lo tenga: el PC no envía el número de ciclo.
- El primer ciclo sin empezar equivale a `stopped`.
- El móvil solo cuenta en estadísticas el tiempo que ha medido él, y ante la duda cuenta de menos: así nada se repite.
- El móvil escucha desde `TimerService`: ya en primer plano, lo remoto puede empezar el temporizador sin las restricciones de arranque en segundo plano, y hay una sola notificación.
- No arranca al encender el móvil: hay que abrir la app una vez. Evita otro permiso y receptor.
- Sin reintentos periódicos de red: se reintenta al cambiar de red, al encender la pantalla y al dar el permiso.
- Solo wifi, cable o el punto de acceso propio; nunca datos móviles.
- El código se guarda en `foco.xml`, fuera de las copias de seguridad.
- Los textos de Foco van en castellano dentro del código: así no se tocan las traducciones de Tomato.
- Por la VPN solo pasa el DNS (su única ruta es un DNS virtual IPv4); lo demás sigue por la red de siempre: menos batería y menos que romper.
- La VPN no permite saltársela (`allowBypass`): así Android debería cortar lo que las apps ya tengan abierto al empezar el foco.
- Foco queda fuera de su propia VPN: necesita ver la red de verdad para sincronizar y reenviar.
- Con otra VPN activa no se bloquea, solo se avisa: preguntar por el permiso podría desconectarla.
- Si quitan la VPN a medio foco, no se insiste hasta el siguiente: pelearse con el usuario o con otra VPN es peor.
- Durante el foco no se puede apagar el bloqueo ni cambiar los servicios; encenderlo, sí.
- Con DNS privado manual solo se avisa y se enciende igual: no está documentado qué hace Android en ese caso.
- El bloqueo viene apagado: hace falta un permiso y se pide solo a quien lo quiere.
- La regla sigue a `TimerManager.guardados`, un contador que sube al guardar el temporizador: `timerState` puede no avisar si se reinicia en el primer instante.
- La lista del APK es un enlace simbólico a `foco/blocklist.json`: una sola lista para PC y móvil.
- El QR se ofrece en una sola notificación que se sustituye, y se quita si el móvil contesta tarde.
- La ventana va dentro del binario y se ejecuta con `/usr/bin/python3`: nada más que instalar ni desinstalar.
- Se abre con `systemd-run --user`: `foco.service` puede haber arrancado antes que el escritorio y no tener su entorno.
- El QR se pide por D-Bus: ya se usa y da nombre único. Quien puede llamarlo también puede leer el fichero del código.
- Sin un cambio conocido no hay QR de sincronizar: sin autor, el mensaje no valdría.
- Por QR, un estado del mismo `rev` que retrase la fase en curso se da por antiguo: puede ser una foto. Por la red se sigue aceptando.
- Un QR no cuenta como haber visto al ordenador en la red.
- `MainActivity` es `singleTask`: si no, la cámara abriría una segunda copia de la app.
- El PC detecta el cambio de red preguntando cada 5 s desde qué dirección saldría el multicast: sin netlink ni NetworkManager, y es justo lo que decide dónde se escucha.
- Un cambio sin confirmar se repite con cada `hello`, no cada pocos segundos: basta y no gasta batería.
- «No volver a avisar» en el aviso del QR crea `~/.config/foco/sin-aviso`; se borra para recuperarlo. Desde el bloque 10 lo hace un interruptor de la ventana.
- El código y el id tampoco pasan al móvil nuevo al cambiar de teléfono: dos móviles con el mismo id se tomarían por uno. Hay que emparejar otra vez.
- «Acerca de» conserva a la autoría de Tomato y su botón de apoyo, pero quita el chat de Tomato: los problemas de Foco no son suyos. Los enlaces usan `HEAD`, que vale con cualquier rama principal.
- La ficha de Tomato se borra de `fastlane/` en vez de convivir: F-Droid publicaría sus traducciones. Al traer cambios del original, descartar los de esa carpeta.
- Etiquetas `foco-X.Y.Z`, no `v…`: las `v…` son de Tomato y lanzan sus paquetes en GitHub Actions.
- Para encontrar el PC antes de tener el código hay dos mensajes sin firma y sin datos (`find` y `here`). El código se sigue copiando a mano o por QR: por la red no viaja.
- Logo: una «F» que es también una lámpara (un foco) sobre un punto, el de atención. Un trazo y un círculo: se lee a 16 px y en un color.
- Los iconos los dibuja `generar.py` solo con la biblioteca estándar de Python: sin conversores, sale lo mismo en cualquier equipo.
- Los recursos `tomato_logo_*` conservan el nombre y cambian el dibujo: menos conflictos al traer cambios de Tomato.
- La versión de escritorio y la de Google Play de Tomato no se publican: cambian de icono, pero no de textos.
- «Ayuda a traducir Tomato» se quita de la versión `foss`; la donación sigue y dice que es para el autor de Tomato.
- `install.sh` exige Go 1.21 y no el 1.27 de `go.mod`: desde 1.21 se baja solo la versión que haga falta.
- La orden del ayudante es `service ID on|off`, un servicio cada vez: cabe en el límite de línea que ya había y no puede quedar a medias.
- Lo elegido va en `/etc/foco/elegidos.json`, aparte de la lista: una lista nueva no lo borra. Si está dañado, vale lo que diga la lista: mejor bloquear de más que nada.
- Durante un foco se puede añadir un servicio, y vale al momento, pero no quitarlo. Lo miran `foco` y el ayudante, por si uno aún no sabe que ha empezado.
- La ventana se identifica como `app.foco.Ventana`: `app.foco.Pomodoro` ya es en el bus el servicio `foco`. El icono sigue siendo `app.foco.Pomodoro`.
- «Conectado» es que el móvil ha hablado en los últimos 25 s; con la ventana abierta se le saluda cada 10 s. Es solo para enseñarlo, no una regla.
- `foco emparejar` también oculta el código hasta pulsar «Mostrar el código»: es la misma ventana.
- Reiniciar el ayudante desde la ventana usa `systemctl` y GNOME pide la contraseña: así no hace falta dar otro permiso.
- El botón del QR de sincronización va fijo abajo, fuera de lo que se desliza: es la única forma de que esté siempre a la vista.
