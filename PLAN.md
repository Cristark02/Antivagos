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
- [x] 11 Paquete .deb con doble clic
- [x] 12 Pulir el móvil
- [x] 13 README y cierre
- [x] 14 Android: bloqueo por app
- [x] 15 Linux: una sola ventana
- [x] 16 Guía rápida animada en los dos
- [x] 18 Antivagos: nombre, logo y estética común
- [x] 17 Cierre de la versión 2.1
- [x] 19 Windows: un .exe que sincroniza con el Pixel y bloquea una web
- [x] 20 Windows: que nada quede bloqueado, e instalador
- [~] 21 Windows: emparejar con QR, y después aspecto de Windows
- [x] 22 Windows: aguantar el día a día
- [x] 24 Windows: el reloj y las etapas en la barra de tareas
- [!] 23 Windows: cierre
- [x] Unión de `linux-instalar`: instalar Focus Timer desde la ventana de Linux (sin bloque propio; `INFORME.md`, último apartado)

## Fase 4: Antivagos para Windows 10 y 11

```
Antivagos.exe (usuario, sin administrador)  <--UDP o QR-->  Antivagos para Android
  app de escritorio de Tomato + nodo en Kotlin
        |  socket local: block | unblock | status | service
antivagos-servicio.exe (Go, servicio de Windows)  -->  su bloque de hosts
```

**El núcleo.** Se sincroniza con el núcleo en Kotlin (`Nodo.kt`, `Control.kt`) y Go queda solo para el servicio. Decidido por el usuario el 29 de diciembre de 2026. El de Kotlin ya está en el código que comparte la app de escritorio, ya mueve su temporizador y pasa los mismos casos de `foco/vectors/`. Con Go harían falta un tercer programa y un protocolo entre él y la ventana, y además hoy no compila en Windows (`reloj.go`, `udp.go`) y depende de Focus Timer.

**Condiciones**, en los cinco bloques:
- Mismo protocolo y mismo emparejamiento: el Pixel no necesita otro APK. Sin servidor ni extensiones.
- Windows usa el código que ya comparten el Pixel y el Linux, y lo escribe el usuario en la app. No se crea otro sin que lo pida ni se desempareja a nadie. Claude no lo pide en el chat, y no sale en registros, capturas, informes ni commits.
- Administrador solo al instalar, actualizar y desinstalar.
- Tres seguros para que nada quede bloqueado: 30 s sin señales, limpieza al arrancar Windows y limpieza al desinstalar.
- Defender y el cortafuegos no se desactivan ni se les ponen exclusiones. Solo se añade una regla para Antivagos, en redes privadas.
- Linux y Android no cambian de comportamiento. Cada bloque pasa sus tests.
- Claude no ejecuta nada como administrador ni toca el `hosts` real: eso lo hace el usuario con la orden exacta.

**Tests.** En este PC: `scripts/test.sh windows` (lo crea el 19) y `GOOS=linux go vet ./...`, que compila lo de Linux sin ejecutarlo. Sin WSL y sin compilar el APK aquí. Los tests de Linux y el APK los pasa el usuario en su portátil, y cada bloque los lleva apuntados como pendiente suyo. En esta fase, un bloque se cierra con `windows` en verde en vez de `todo`, dejando dicho en el informe qué falta por pasar en el portátil. El 23 no se cierra hasta que estén todos.

**Lo que no se podrá igualar**
- Tapar apps al instante, como en Android. En Windows se bloquean webs y, como mucho, se cierran programas de la lista (Discord).
- Impedir que alguien se lo salte: un administrador puede editar `hosts` o parar el servicio.
- Un navegador con DNS cifrado propio puede ignorar `hosts`. En el PC del usuario, Firefox, Edge y Chrome respetan el bloqueo tal como los tiene; Firefox con «Protección máxima» no consta que se probara.
- Cortar lo ya abierto: una pestaña cargada puede seguir un rato, y el navegador recuerda direcciones.
- Con una VPN como ProtonVPN encendida, puede no haber sincronización por la red; queda el QR, solo de PC a móvil.
- El móvil en el escritorio: mismo personaje, pero con aspecto de Windows (WinUI 3) desde el bloque 21, y sin Live Updates, widgets ni botón rápido.
- Instalar sin avisos: sin una firma de pago, SmartScreen avisa, y con Control inteligente de aplicaciones encendido puede no dejar.

**Lo que prueba el usuario**: emparejar y sincronizar con el Pixel, los tres navegadores, cortar la corriente en pleno foco, instalar y desinstalar, suspender, el aspecto y un Windows 10. Cada bloque dice los pasos.

## Traspaso
Máximo 15 líneas. Se REESCRIBE al cerrar cada bloque. Solo lo que no se deduce del código.

- 23 en [!]: lo de Claude está hecho (2.2.0, revisión, documentos, instalador). Unida `linux-instalar`, con los tests de Linux y el `.deb` hechos en el portátil. Falta el usuario: pasos 1 a 4, 7, 9 y 10 del principio de `PRUEBAS.md`, con el instalador vuelto a crear el 29-12-2026, ya con las licencias. Con eso bien se marca [x], y el 21 cuando dé el visto bueno al aspecto. Nada publicado ni subido; `git remote -v` y `git status` dicen si ya subió `dev`.
- Windows: instalador con `scripts/instalador.ps1`. `python build/simular.py` (fuera de git) prueba la app empaquetada en 45 s, con datos temporales y un `hosts` de mentira. A mano: `APPDATA`, `LOCALAPPDATA`, `ProgramData` y `ProgramFiles` a carpetas temporales, y `antivagos-servicio.exe probar CARPETA`, siendo esa carpeta `ProgramData\Antivagos`; no pongas la lista en `ProgramFiles`, o la app cerrará el Discord del usuario. Los navegadores recuerdan el fallo hasta 90 s.
- Sus commits llevan su correo de la universidad: lo sabe y lo deja así. El test de `lintian` se salta porque no está instalado. `foco/marca/capturas/acerca.png` aún dice 2.1.0: se repite en Linux.
- Si algo falla: cámara sin `foco://` → `foco/docs/bloques/07.md`; apps que se saltan el DNS → marcar la red en «Bloquear distracciones».
- La barra de tareas del usuario se oculta sola, es la pequeña y tiene los iconos a la izquierda, en dos pantallas (125 % y 100 %). El relojito solo sale cuando sale ella.
- Si una app se tapa cuando no toca, o se escapa: `adb shell dumpsys usagestats` da el orden real de avisos. Pásalo por las reglas de `Vigia` antes de cambiarlas; así salió el fallo del 14.
- `ControlTest` («al emparejar con otro codigo…») falla a veces, y repetido pasa. Sin causa confirmada.
- Capturas del móvil: `Configuración` enseña el código de emparejamiento. Abre la app con `am start --activity-clear-task`, que cae en el temporizador. `uiautomator` no lee sus pantallas.
- Sin el usuario delante, no uses su móvil ni su sesión de escritorio. Empezar un foco en el móvil también lo empieza en su PC y le cierra apps. No crees su clave de firma.
- `install.sh` y `uninstall.sh` se paran si está el `.deb`. Al probarlos, nunca sin `--dry-run`: `FOCO_PAQUETE` cambia la ruta que miran.
- El aviso del README se compara palabra por palabra con el de `foco/docs/bloques/13.md`: se cambian los dos a la vez.
- El SDK va en `local.properties`, fuera de git: cópialo si compilas en otro clon. Si Kotlin da `OutOfMemoryError`: `GRADLE_OPTS=-Dorg.gradle.jvmargs=-Xmx3g`.
- Están dos veces y se cambian a la vez: las reglas del nodo (`nodo.go` y `Nodo.kt`) y los dibujos de la guía (`textos.py` y `Guia.kt`, con `foco/vectors/guia.json`).
- `ventana.py` no puede pasar de 100 líneas (lo mira un test): lo nuevo va en `principal.py`. Si cambia la ventana, repite `foco/marca/capturar.py foco/marca/capturas` y mira las capturas: el README usa dos. Con `FOTOGRAMAS=1` y otra carpeta, saca los fotogramas de la guía.
- Para probar con el Focus Timer real sin tocar la sesión: bus sin servicios activables, `HOME` y `XDG_RUNTIME_DIR` temporales y `GDK_BACKEND=broadway`, las cuatro cosas. Con `unshare -rn`, también la red.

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
- `foco` no arranca Focus Timer si está cerrado: abrir una app que el usuario ha cerrado molesta. Excepción, desde el bloque 15: pulsar un botón del temporizador en la ventana de Foco. Al abrirla, se pone como el estado compartido.
- El temporizador de la ventana de Linux imita el de Focus Timer (anillo, hora dentro y una raya por foco del ciclo), porque el usuario lo prefiere. Se dibuja con cairo: el paquete pide `python3-gi-cairo`.
- Con Focus Timer cerrado, la duración y las etapas se leen de su fichero de ajustes: así se ve la hora sin arrancarlo.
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
- Al encender el móvil vuelve a escuchar, solo si está emparejado (hasta el bloque 12 había que abrir la app). Cuesta un permiso que Android no pregunta y que los widgets ya añadían.
- Un foco a medias sigue tras reiniciar, contando el tiempo apagado: si no, reiniciar sería la forma de saltárselo. Lo distingue de un cambio de hora el contador de encendidos de Android.
- La sesión en marcha queda fuera de las copias de seguridad: en un móvil nuevo parecería un reinicio y bloquearía por un foco viejo.
- Si el foco acabó con el móvil apagado, o era infinito, al encender se vuelve al principio y no se cuenta en estadísticas: no se sabe si alguien estaba trabajando.
- Sin reintentos periódicos de red: se reintenta al cambiar de red, al encender la pantalla y al dar el permiso.
- Solo wifi, cable o el punto de acceso propio; nunca datos móviles.
- El código se guarda en `foco.xml`, fuera de las copias de seguridad.
- Los textos de Foco van en `foco.xml`, uno en inglés (el de los demás idiomas) y otro en español, con claves `foco_`: así no se tocan los de Tomato ni chocan con ellos.
- Los primeros pasos salen una vez y nunca a quien ya tenía algo emparejado o el bloqueo encendido.
- Android no distingue siempre entre rechazar y cerrar su diálogo de VPN: cancelar cuenta como cerrado y se ofrece repetir; solo es rechazo lo que se rechaza en la explicación de Foco.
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
- El ayudante del paquete atiende a quien lo active desde la ventana, con `pkexec` y la contraseña, y vale el último. Riesgo: en un ordenador compartido solo se bloquea para uno, y quien sepa la contraseña de administrador puede quedárselo.
- Abrir la ventana activa el servicio de usuario, en vez de activarlo el paquete para todos: así no corre en cuentas que no usan Foco ni en la pantalla de acceso. Quien lo pare a mano lo vuelve a arrancar al abrirla.
- La lista no es un «conffile» de Debian: dpkg preguntaría qué hacer al venir de `install.sh`, y con doble clic no se puede contestar bien.
- `purge` borra también el código y el `rev` de la casa del usuario activado, como `uninstall.sh`. Debian lo desaconseja, pero lo pide el plan. Se hace como ese usuario, no como root.
- La regla del cortafuegos solo se añade si está en uso al instalar o actualizar. Quien lo encienda después tendrá que actualizar o abrir el puerto.
- El paquete lleva el correo `noreply` de GitHub, no el del usuario: el `.deb` es público.
- El APK de publicación lo firma `apksigner` fuera de Gradle, que pide la contraseña él mismo: así no queda en ficheros ni en variables. Gradle solo firma si existe `androidApp/keystore.jks`, como en GitHub Actions.
- El binario del paquete es estático y se comprime con xz: vale en más distribuciones.
- `install.sh` y `uninstall.sh` no siguen con el `.deb` puesto, en vez de intentar convivir: es una comprobación, y quien los necesite puede quitar antes el paquete.
- «Acerca de», en Linux, no nombra autor: el README dice que nadie se presenta como tal. El mantenedor del paquete sí va, porque Debian lo exige.
- El tiempo apagado de un foco a medias adelanta el temporizador, pero no cuenta en estadísticas. Se pierde también lo medido desde el último guardado (un minuto como mucho): no se sabe cuándo se apagó, y ante la duda cuenta de menos.
- El test de los enlaces y el aviso del README va con los de Go: son los más rápidos y ya leen ficheros del repositorio.
- «Bloquear apps» es aparte de la VPN y viene apagado: cada uno funciona sin el otro y tiene sus permisos.
- Sin servicio nuevo: el vigilante vive en el proceso que ya mantiene `TimerService`, y solo mira en foco y con la pantalla encendida, cada 400 ms.
- La pantalla de Foco se queda hasta pulsar su botón o abrir otra cosa: si se quitara al llegar al inicio, no daría tiempo a leerla.
- Las apps conocidas se reconocen por paquete o por nombre: las modificadas suelen conservar el nombre. La lista se guarda solo cuando el usuario la toca.
- Con el inicio o las recientes delante no se tapa nada: con gestos, la app de debajo puede seguir contando como abierta.
- La pantalla que tapa usa Compose y el tema de Foco, a petición del usuario. Por eso `TomatoTheme` ya no exige estar en una actividad.
- El test de `install.sh` usa una ruta de paquete falsa: con el `.deb` puesto en el equipo fallaba. Lo autorizó el usuario y no cambia lo que comprueba.
- Los botones de la ventana no tocan el nodo: ordenan a Focus Timer y el cambio vuelve por sus señales. Un solo camino, sin eco.
- Una orden que tarda más de 15 s se da por perdida y no se hace después: empezar un foco por sorpresa sería peor.
- Las pestañas van en su propia fila: en la barra del título la ventana no bajaba de 439 de ancho, y antes cabía en 340.
- Los ciclos saltados no cuentan en «Ciclo 2 de 4»: Focus Timer pone otro en su lugar.
- El QR de sincronizar no lleva el código de emparejar: sale a menudo y a la vista. En su lugar, debajo hay un botón que abre el de emparejar.
- El PC no puede saber si el móvil se ha desemparejado, solo que no contesta: por eso «Emparejar» sale siempre que no está conectado.
- El texto del móvil que nombraba `foco emparejar` se cambió aquí, con su test, y no en el 17: es lo que confundió al usuario.
- La guía se da por vista al saltarla o acabarla, no al abrirla: si se cierra a medias, vuelve a salir. En el PC lo apunta `~/.config/foco/guia-vista`.
- Cada dibujo se mueve una vez y se queda en la imagen final: en bucle distrae y gasta.
- En el PC la guía sale una vez también a quien ya usaba Foco; en el móvil no, como hasta ahora: ahí se ve desde Ajustes.
- El PC no sabe si está emparejado hasta oír al móvil: sin él, la guía añade «Si ya lo hiciste, no hace falta otra vez».
- En Linux la guía usa `Gtk.Stack` y no `Adw.Carousel`: con las animaciones reducidas, el carrusel no cambiaba de pantalla en el test.
- La guía del móvil sustituye a los tres primeros pasos: avisos va en «Empieza un foco», y webs y apps en «Qué se bloquea y cómo parar».
- Desde el bloque 18 la app se llama Antivagos en todo lo que se ve. Por dentro sigue siendo `foco` (`applicationId`, `foco://`, D-Bus, `/etc/foco`, `~/.config/foco`, servicios, orden y paquete `.deb`): así se actualiza encima sin emparejar otra vez. «Foco» es solo la fase.
- El logo es el tomate vigilante que dibujó el usuario; sustituye a la «F». Para los iconos de un solo color, `generar.py` pinta la figura y sigue su contorno: lo verde queda hueco. Así vale para cualquier dibujo sin rehacerlo a mano.
- Los colores están en `foco/marca/colores.json`, y `generar.py` escribe de ahí `Marca.kt` y `marca.py`. Así no se copian a mano.
- La versión anterior guardaba «colores del fondo de pantalla» aunque nadie lo eligiera, y no se distingue de haberlo elegido: al actualizar, esos pasan una sola vez a los de Antivagos. Cualquier otro color se respeta.
- Con los colores de Antivagos el botón principal es verde también en los descansos. Los widgets siguen con los del sistema, como los demás de la pantalla de inicio.
- «Iniciar», «Detener», «Omitir» y «Reiniciar» de Tomato pasan en español a las palabras comunes. El foco infinito es «Foco sin límite», como en Linux.
- El personaje sospecha solo si se pausa un foco; en los descansos, pausados o no, y sin foco, te deja en paz. Los casos están en `foco/vectors/caras.json`.
- En Linux va al lado del nombre de la fase y no encima: encima empujaba el estado del bloqueo fuera de la ventana.
- Al tapar una app, la frase va de título y «Estás en foco» pasa a la línea de debajo, para que el estado se lea siempre en serio.
- En la guía el humor son dos coletillas fijas, no frases que rotan: los textos se comparan uno a uno entre los dos equipos. El personaje sale donde ya estaba el logo.
- El emparejamiento, los servicios y las apps del móvil van en SharedPreferences, que en los tests no hay: se comprueba que los nombres internos son los de la 2.0.1, y se ve al instalar encima.
- «Esperando a tu ordenador» es un aviso aparte (id 3) y no el del temporizador cambiado, que era fijo y Android lo trataba como actividad en directo: ahora se puede quitar, el servicio sigue escuchando y no vuelve hasta usar otra vez el temporizador.
- En el móvil, webs y apps van en una sola sección, «Bloquear distracciones» (lo pidió el usuario): marcar una red vale para su web y su app, y «Otras apps» es para las que no son redes. Por debajo siguen siendo `Bloqueo` y `BloqueoApps`, y `Distracciones` las lleva a la vez: si a una le falta un permiso, la otra bloquea igual.
- Al actualizar no se quita nada de lo elegido: si estaba la app de una red sin marcar, se sigue tapando y sale en «Otras apps» para poder quitarla. En cambio, una red marcada tapa siempre su app, aunque antes estuviera quitada.
- El APK que se publica sigue reducido: el cierre al abrir era un constructor que faltaba y se arregla con una regla. `scripts/test.sh apk` compila también esa versión y tarda unos minutos más, a cambio de no volver a publicar algo que no abre.
- El README va solo en español, y los créditos y el aviso de no autoría, al final del todo: lo pidió el usuario y sustituye al orden del bloque 13. El test del aviso exige ahora ese sitio.
- En Windows, `hosts` lo edita un servicio y no la propia app: dar a la cuenta del usuario permiso sobre `hosts` ahorraría el servicio, pero cualquier programa suyo podría desviar webs, y nadie limpiaría si la app se cae.
- Inno Setup y no el instalador de Compose: hay que instalar un servicio, limpiar `hosts` y quitar la regla del cortafuegos, y el de Compose no lo trae hecho.
- Las licencias de lo que lleva el instalador de Windows están en `foco/pc/windows/licencias`, con el código fuente de JLayer, que pide la LGPL. Si entra una biblioteca sin apuntar en su `LEEME.md`, el instalador no se crea. Al cambiar de JDK o de Skiko hay que repasarlo a mano.
- En Windows, el bloque de `hosts` lleva saltos LF aunque el fichero use CRLF: Windows los entiende, y así es el mismo código que en Linux. Al quitarlo se aceptan los dos.
- Los permisos del socket del servicio dejan a quien tiene la sesión abierta solo conectarse (medido: basta `FILE_WRITE_DATA`). No hace falta tubería con nombre.
- `instalar` copia el servicio y la lista a `Archivos de programa`: un servicio de SYSTEM en una carpeta del usuario le daría permisos de administrador a cualquier programa suyo.
- Windows reinicia el servicio a los 5 s si se cae. Era del 20 y se adelantó: el usuario cerró su proceso y se quedó bloqueado.
- La app de Windows bloquea también sin emparejar, como la de Linux: el bloqueo sigue al temporizador, no a la red.
- En Windows la app escucha solo en la dirección con la que sale a la red, no en todas: menos superficie y ningún aviso del cortafuegos al pasar los tests.
- Los tests de Go que solo valen en Linux (procesos, usuario del socket y `Guardia`) van en `solo_linux_test.go`, sin cambiarlos.
- El instalador cierra Antivagos sin preguntar: al pedírselo de buenas solo se esconde en la bandeja. No se pierde nada guardado.
- Aspecto de Windows: el código común pregunta por `LocalAspecto` (`Aspecto.kt`), que solo pone Windows. En Android es null y todo sale como antes. Los botones de Tomato pasan por `Piezas.kt`, cambiando el `import`.
- En Windows la barra de título es siempre la de Windows: se quita el ajuste «Custom window decorations». Quien elija otro color lo ve en botones e interruptores, pero el círculo del foco sigue coral.
- Red «Pública» y VPN en Windows no se detectan: si los otros equipos no contestan, se dice que lo miren.
- «Una sola copia» pasa del 21 al 20: con el arranque oculto, abrirla desde el menú Inicio habría creado dos equipos con el mismo id.
- Si al desinstalar no se puede limpiar `hosts`, no se quita nada: el servicio sigue y lo intenta cada segundo.
- El desinstalador limpia `hosts` con código propio además de con el servicio. Son las mismas reglas dos veces: un test compara los dos en cientos de casos.
- El arranque al iniciar sesión es para todos los usuarios del PC, y cada uno puede apagarlo en Configuración → Aplicaciones → Inicio.
- En Windows se elige qué se bloquea con un interruptor por servicio y sin uno general, como en Linux. Lo guarda el servicio en `elegidos.json`, junto a la lista. Al desinstalar se borra: si no, se quedaría la carpeta del programa.
- Discord se cierra de golpe en Windows: pedírselo de buenas solo lo manda a la bandeja.
- El QR de emparejar y el código, mientras se ven, no salen en capturas ni al compartir pantalla (`SetWindowDisplayAffinity`).
- Windows va sin Mica: Compose tapa el fondo de la ventana y solo salía en la barra de título (probado de cinco formas). Se usa el fondo liso que pone Windows 11 cuando no hay Mica, con la barra de título de Windows del mismo color; así también vale para Windows 10.
- El reloj de Windows sigue siendo `System.nanoTime`: medido en este PC, cuenta el tiempo dormido (99,25 h desde el arranque, con solo 13,95 h despierto). Un test lo compara con el de Windows.
- En Windows el foco a medias se guarda en `sesion.properties`. Al volver a abrir la app sigue por donde iría, también si se salió con «Salir»: igual que en el móvil, reiniciar no es una forma de librarse. El rato cerrada no suma en las estadísticas.
- Durante un foco, la app de Windows pregunta al servicio cada 2 s si sigue bloqueando. La señal sigue siendo cada 10 s, pero así un servicio reiniciado no deja huecos de 10 s.
- Dos usuarios de Windows: el servicio no distingue quién pide, y `hosts` es de todo el PC. El foco de uno bloquea también al otro. Si el otro acaba el suyo, hay unos 2 s sin bloqueo hasta que la app del primero lo repone. Distinguirlos pedía cambiar el servicio y no compensa.
- El icono de la barra solo se llena en el foco, no en los descansos: llenos igual, se confundirían. Con la ventana cerrada no hay icono, y quedan el de junto al reloj y el relojito.
- El tiempo se enseña en el título de la ventana: es lo que Windows pone al pasar por el icono.
- El relojito es una ventana aparte que mira la barra cada 250 ms, y no una metida dentro de la del Explorador: eso Windows 11 no lo admite, y un fallo de uno podría colgar al otro. Apagado no mira nada.
- El relojito lleva fondo propio, del tono de la barra de Windows y no del de la app: así se lee aunque la barra sea transparente o de color.
- Se guarda en qué pantalla está y a qué altura de la barra, no los píxeles: vale con otro tamaño o escalado. Si no cabe sin tapar iconos o la bandeja, no sale.
- Para saber si hay algo a pantalla completa se mira qué ventana hay en cinco puntos de la barra: vale para juegos y vídeos y en cada pantalla, sin adivinar por programa.
- En Linux, si falta Focus Timer, lo instala la ventana con flatpak, solo para el usuario y solo al pulsar. El `.deb` no descarga nada: así se ve qué baja y no hace falta `sudo`.
- Cerrar la ventana para esa descarga: nada se instala sin que se vea. flatpak se ejecuta con `LC_ALL=C` para poder leer su progreso y sus errores.
- Lo que `Piezas.kt` pone por defecto tiene que ser lo de Material: Android también pasa por ahí. Lo mira `PiezasTest`.
- La versión 2.2.0 va en los tres, aunque Linux y Android casi no cambian: un número por equipo confundiría, y hay un test que los compara.
- Si `ProgramData\Antivagos` ya existe y no es de Administradores, el servicio la aparta con otro nombre en vez de usarla o borrarla: puede llevar enlaces puestos por otro programa, y borrar lo ajeno como SYSTEM es peor.
- El servicio no limita cuántas conexiones acepta: quien ya puede pedirle «desbloquear» no gana nada saturándolo.
- `test.sh windows` pasa también los tests del README, que no dependen de Linux.
- El README explica SmartScreen y cómo comprobar la suma, y dice que no se desactive nada. Con «Control inteligente de aplicaciones», puede no poder instalarse.
