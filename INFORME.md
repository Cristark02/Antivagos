# Resumen (29 de diciembre de 2026, versión 2.2.0, con Windows, publicada)

- **Publicada** en Releases (`foco-2.2.0`) con el `.deb`, el APK y el `.exe`, y en la web. La suma del `.exe` descargado coincide con su `.sha256`: `97732d9057af7cd9b743434279f61843b9c16065e7b5c0f92e8e444a0cde22c2`.
- **Probado por el usuario, según cuenta**, en Windows 11, su portátil con Linux y su Pixel: instalar la 2.2.0 encima en los tres, un foco con bloqueo, los botones del móvil y, en Windows, reiniciar a medio foco, desinstalar y volver a instalar, suspender y un corte de luz.
- **SIN PROBAR**: Windows 10.
- **Visto bueno del usuario** al aspecto en Windows 11. El bloque 21 queda cerrado.
- **Sin confirmar uno a uno**, y por eso sin marcar en `PRUEBAS.md`: cambiar de red, VPN, DNS cifrado, dos usuarios, el icono y el relojito de la barra, muchas horas en marcha, e instalar Focus Timer en un ordenador sin nada de Flathub.
- **No comprobado por Claude**: el contenido del `.exe`. Se creó en el PC con Windows; aquí solo se han mirado su suma y su versión.
- La etiqueta apunta a `887a8ee9`, de donde salen el `.deb` y el APK. El commit siguiente (`55615937`) añade las licencias al instalador de Windows.

# Resumen (29 de diciembre de 2026, al cerrar el bloque 17: versión 2.1.0)

**Los 19 bloques están cerrados. Lo principal funciona en un Pixel 7a con Android 17 y en el PC del usuario.** En otros equipos no se ha probado.

- **Funciona de verdad**, visto por el usuario:
  - Emparejar, con código o QR, y empezar, pausar, seguir y parar en los dos sentidos.
  - El bloqueo: nombres de webs en el móvil, apps tapadas e Instagram en el navegador del PC.
  - La ventana de Linux, el `.deb` (instalar y actualizar) y la guía rápida.
  - Reiniciar el móvil a medio foco: sigue solo, vuelve a bloquear y no suma el tiempo apagado.
- **Solo pasa tests**: desinstalar y purgar el `.deb`, saltar de fase, los cortes de red, la suspensión y la app en inglés.
- **No se sabe**: si las webs se bloquean con datos móviles, cómo aguanta horas en segundo plano y cuánta batería gasta.
- **Publicada** en Releases el 29 de diciembre, con el `.deb` y el APK. El APK reducido se cerraba al abrirse; se arregló antes de publicar (último apartado).
- **Qué tienes que hacer tú, en orden**:
  1. Guardar una copia de la clave de firma fuera del equipo.
  2. Seguir `PRUEBAS.md`: 9 pasos, los tres primeros son los que importan.
  3. Opcional: avisar a los autores (`foco/docs/aviso.md`) y F-Droid (`foco/docs/fdroid.md`).

Los números de `PRUEBAS.md` que citan los informes de abajo son los de cuando se escribieron.

# Resumen (28 de diciembre de 2026, al cerrar el bloque 13)

**Los catorce bloques están escritos. La sincronización y el bloqueo por nombres del móvil funcionan en equipos reales; la ventana de Linux, el `.deb` y lo nuevo del móvil solo han pasado tests.**

- **Funciona de verdad** (Pixel 7a con Android 17 y el PC, en la misma wifi):
  - Emparejar desde cero, y empezar, pausar, seguir y parar en los dos sentidos, en menos de 2 s.
  - Durante el foco, `instagram.com` y `tiktok.com` no resuelven en el móvil y otras webs sí. Al parar, vuelven.
- **Solo pasa tests**:
  - La ventana de Linux, elegir servicios y «Activar».
  - El paquete `.deb`: instalar, actualizar, venir de `install.sh`, desinstalar y purgar, con `dpkg` de verdad pero sobre una carpeta temporal.
  - Los primeros pasos del móvil, seguir tras reiniciarlo, el inglés y la versión de publicación del APK.
  - El QR de sincronización, saltar de fase, los cortes de red y la suspensión.
- **No se sabe**: si las apps de Instagram y TikTok ya abiertas dejan de cargar, si bloquea con datos móviles, si los navegadores del PC respetan `/etc/hosts` con su «DNS seguro» y cómo aguanta horas en segundo plano.
- **Falta**: publicar el `.deb` y el APK, y las capturas del móvil.
- **Qué tienes que hacer tú, en orden**:
  1. Instalar el `.deb` (`PRUEBAS.md`, paso 1). Sustituye a lo de `install.sh` sin emparejar otra vez.
  2. Crear tu clave de firma, guardar una copia fuera del equipo y crear e instalar el APK (paso 2).
  3. Seguir el resto de `PRUEBAS.md`. Los pasos 3 a 6 son los que más dicen.
  4. Hacer las capturas del móvil (paso 13).
  5. Leer el `README.md`: habla en tu nombre.
  6. Subir la rama a GitHub y, si quieres, publicar el `.deb` y el APK en Releases con la etiqueta `foco-2.0.1`. Hasta entonces no funcionan los enlaces de «Acerca de».
  7. Opcional: avisar a los autores (`foco/docs/aviso.md`) y F-Droid (`foco/docs/fdroid.md`).

Los números de `PRUEBAS.md` que citan los informes de abajo son los de cuando se escribieron.

# Primera prueba real (28 de diciembre de 2026)

Con un Pixel 7a (Android 17) y el PC en la misma wifi. Lo que falta está en `PRUEBAS.md`.

- **VPN del móvil: no se ha reproducido el fallo, y no se ha cambiado código.** Con el APK del día 24 y el permiso retirado, «Continuar» abre el diálogo de Android. El registro del móvil dice que el 24 a las 16:35 también se abrió, unos 2 s, y volvió sin permiso; no se sabe por qué se cerró. La llave no sale al dar el permiso, sino durante el foco.
- **Sincronización: tampoco se ha reproducido, y no se ha cambiado código.** Funciona en los dos sentidos, también con el móvil bloqueado. Dos situaciones del día 24 encajan con lo visto, sin prueba de que fueran la causa: el servicio del PC no arrancó hasta las 16:41, 6 minutos después de instalar la app; y a las 22:37 Focus Timer estaba cerrado. Con Focus Timer cerrado, `foco` guarda el cambio y bloquea, pero no lo abre: se ve al abrirlo.
- **Orden al emparejar: cambiado.** Explicación y permiso de red local, búsqueda del ordenador por la wifi y, al encontrarlo, el código. El QR se ofrece si no aparece. Hacen falta dos mensajes sin firma y sin datos (`find` y `here`, en `foco/docs/arquitectura.md`): quien esté en la wifi puede saber que hay un PC con Foco. `foco emparejar` enseña ahora también el código escrito.
- **`install.sh`: corregido.** `~/.local/bin` va delante en el PATH y con un Go anterior a 1.21 se para antes de pedir sudo y dice cuál ha encontrado. Desde 1.21, Go se baja solo la versión de `go.mod`.
- **Comprobado en los equipos**:
  - Empezar, pausar, seguir y parar, desde el móvil y desde el PC: el otro lo hace en menos de 2 s.
  - Con el foco en marcha: llave y VPN activas; `instagram.com` y `tiktok.com` (con y sin `www`) no resuelven, `example.com` y `wikipedia.org` sí. Al parar, vuelven y la VPN se apaga.
  - Emparejar desde cero en el orden nuevo, hecho por el usuario, y `install.sh` ejecutado por el usuario.
- **NO comprobado**: las apps de Instagram y TikTok abiertas (solo la resolución de nombres), datos móviles, otra VPN activa, la pantalla «No encuentro tu ordenador» en el móvil (sí en tests), saltar fase, el paso al descanso, horas en segundo plano ni otras wifis.
- **Propuesta sin programar: que el móvil inicie el emparejamiento.** El móvil encuentra el PC y los dos acuerdan una clave con X25519. Cada pantalla enseña las mismas 6 cifras, sacadas de las claves de ambos; el usuario confirma que coinciden en los dos equipos y solo entonces el PC envía el código, cifrado con esa clave. Antes de las claves va un compromiso (un resumen de la del PC), para que nadie en medio pueda buscar unas que den las mismas cifras. La petición caduca en un minuto y el PC solo admite una a la vez. Sustituiría a copiar el código; el QR seguiría para las redes que aíslan los equipos.

# Resumen (24 de diciembre de 2026)

**Los nueve bloques están escritos y pasan sus tests, pero ese día nada se había usado aún de verdad.** Lo probado después está arriba.

- **Qué funciona, según los tests**: la sincronización entre Focus Timer y el móvil en los dos sentidos, el bloqueo por `/etc/hosts` en Linux y por DNS en Android, el QR de respaldo, el instalador en simulacro y la app, que compila también en su versión de publicación.
- **Qué falta**: un APK publicado, capturas para F-Droid, un icono propio (hoy es el de Tomato) y traducir las pantallas de Foco, que están solo en español.
- **Qué te necesita**:
  1. Seguir `PRUEBAS.md` con el móvil y el PC.
  2. Subir la rama a GitHub: hasta entonces, los enlaces de «Acerca de» no llevan a los ficheros nuevos.
  3. Decidir si se publica: `foco/docs/fdroid.md` tiene los pasos y `foco/docs/aviso.md` el mensaje a los autores, que conviene leer antes de enviarlo porque habla en tu nombre.
- **Qué vigilar**:
  - Que la cámara del móvil abra enlaces `foco://`. Si no, hay alternativa en `foco/docs/bloques/07.md`.
  - Apps o navegadores con DNS propio, que se saltan el bloqueo.
  - El móvil en reposo, que puede tardar en enterarse de un cambio.
  - Las versiones nuevas de Focus Timer: fijar el tiempo usa algo que no está documentado.

Lo que sigue es el informe de cada bloque en el momento de cerrarlo. Los números de `PRUEBAS.md` que citan son los de entonces: después se ha reordenado.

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

## 05 Android: red local y permisos

- **Hecho**: el móvil ya tiene todo lo necesario para sincronizar con el ordenador, aunque **no se ha probado en ningún dispositivo**.
  - Ajustes: escribir o borrar el código de emparejamiento, estado de la conexión y permisos que faltan (`shared/src/androidMain/.../foco/`).
  - Explicación previa antes de pedir el permiso de red local y el de avisos.
  - Red multicast, saludo al volver la red o encender la pantalla y escucha con el temporizador parado (`androidApp/.../foco/`, `TimerService.kt`).
  - Al llegar un cambio del ordenador se actualizan servicio, notificación, widget, botón rápido, No molestar y alarma.
  - Corregidos los dos choques anotados en el 04 (alarma con avance automático y progreso con duraciones remotas).
  - La lógica que no depende de Android está en `shared/src/commonMain/.../foco/` (`Control.kt`, `Enlace.kt`, `Codigo.kt`, `Permiso.kt`).
- **Comprobado**: `scripts/test.sh todo` en verde y los permisos nuevos aparecen en el manifiesto final. Los tests, con red y almacenamiento falsos, demuestran la comprobación del código, que la red se abre, se cierra y se recupera, que sin permiso no rompe nada, que las pantallas previas salen cuando toca y que los cambios viajan en los dos sentidos entre temporizador y red. **NO demuestran nada de la capa de Android**: socket, multicast, servicio, notificaciones, diálogos ni Ajustes solo compilan. No se ha modificado ningún test existente.
- **Pendiente que puede hacer Claude**:
  - Que el PC salude al cambiar de red o despertar (bloque 08).
  - Reenviar al reconectar un cambio hecho en el móvil sin red y en pausa; hoy se pierde hasta el siguiente cambio (bloque 08, toca el protocolo).
  - Ofrecer el QR: al rechazar la red local, Ajustes ya dice «Sincronizar con QR» y todavía no existe (bloque 07).
- **Pendiente que necesita al usuario**: seguir `PRUEBAS.md`, 05, con el móvil y el PC instalado, porque no hay dispositivo en el que probar.
- **Revisar en el futuro**:
  - Con la pantalla apagada y en reposo (Doze), Android puede retrasar o descartar el multicast. No hay forma de saberlo sin probar; el móvil debería ponerse al día al encender la pantalla.
  - El comportamiento del permiso de red local en Android 17 sale de la documentación, no de una prueba.
  - El punto de acceso propio está contemplado, pero Android no avisa de que aparece: solo se reintenta al encender la pantalla o cambiar de wifi.
  - Si Android mata el servicio, o se reinicia el móvil, no se escucha hasta abrir la app.
  - Emparejado, hay una notificación fija y la wifi recibe multicast todo el tiempo: conviene medir la batería.
  - `TimerService.kt` es de Tomato y ha crecido: posible conflicto al traer novedades. `stopAlarm` se ha partido en dos.
- **Cambios respecto al plan**: se reutiliza `TimerService` en vez de crear otro servicio. La notificación de avisos ya no se pide en cada arranque, solo tras su explicación la primera vez (después, desde Ajustes). Se añade a `permisos.md` una nota sobre los permisos que Android no pregunta. Los textos nuevos están solo en castellano.


## 06 Android: bloqueo por DNS

- **Hecho**: el móvil puede bloquear redes sociales durante el foco (y en pausa), aunque **no se ha probado en ningún dispositivo**. Abre una VPN local por la que solo pasan las consultas DNS: a los dominios bloqueados responde que no existen y el resto lo pregunta al DNS de la red.
  - Lectura y respuesta de consultas: `ConsultaDns.kt` y `FiltroDns.kt`, en `shared/src/commonMain/.../foco/`. Cuándo bloquear y qué hacer si algo falta: `Bloqueo.kt`. Lista compartida con el PC: `Lista.kt`.
  - Servicio VPN: `androidApp/.../foco/BloqueoVpnService.kt`.
  - Ajustes → «Bloquear redes sociales»: interruptor, servicios, explicación previa al permiso y avisos si falta el permiso, hay otra VPN, un DNS privado manual o se ha desconectado la VPN. Viene apagado.
- **Comprobado**: 221 tests de Kotlin sin fallos ni saltados, los de Go en verde y el APK compila con la lista, el servicio y su permiso dentro. No se ha modificado ningún test existente.
  - Demuestran que se entienden las consultas IPv4 e IPv6, que 1000 paquetes rotos no hacen fallar nada, que se bloquea por sufijo, que lo permitido vuelve intacto desde un servidor DNS local, que se enciende y apaga cuando toca, y que sin permiso o sin VPN el temporizador sigue igual.
  - Que no quede rastro de los dominios se comprueba con 100 consultas y buscando en el código llamadas que registren o escriban; no se ha mirado en un móvil.
  - **NO demuestran nada de la capa de Android**: `BloqueoVpnService.kt` y la pantalla de Ajustes solo compilan. `protect()` se sustituye en los tests por una función falsa. No se sabe aún si Instagram o TikTok quedan bloqueados de verdad.
- **Pendiente que puede hacer Claude**:
  - Bloquear aparte las apps que se salten el DNS, o ampliar la lista, según lo que digan las pruebas (bloque 08).
  - Explicar en `PRIVACY.md` el DNS en claro (bloque 08).
- **Pendiente que necesita al usuario**: seguir `PRUEBAS.md`, 06, porque hace falta un móvil. Lo más importante: Instagram y TikTok por app y por navegador, con wifi y con datos, y con la app ya abierta.
- **Revisar en el futuro**:
  - Una app o navegador con DNS cifrado propio, o que recuerde direcciones, se salta el bloqueo. A la lista también le pueden faltar dominios: no se ha contrastado con el tráfico real de las apps.
  - Durante el foco, las consultas permitidas salen en claro hacia el DNS de la red aunque Android las cifrase en modo «Automático». Alternativa: `DnsResolver.rawQuery`, desde Android 10.
  - No hay DNS por TCP: una respuesta demasiado grande para UDP puede fallar. Es raro en uso normal.
  - Las apps que se atan a una red concreta pueden fallar durante el foco, porque la VPN no se puede saltar.
  - Tres cosas se dan por ciertas sin confirmarlas en la documentación: que Android corta las conexiones ya abiertas al encender la VPN, que pedir el permiso puede desconectar otra VPN y que con el permiso dado se puede arrancar en segundo plano.
  - Si Android rechazase el servicio en primer plano justo al arrancar, podría cerrar la app. Se considera muy improbable y no está probado.
  - Si Android mata la app a medio foco, el bloqueo se pierde hasta que la app vuelva a arrancar.
- **Cambios respecto al plan**: el análisis de IPv6 está hecho y probado, pero la VPN solo ofrece un DNS IPv4, que debería bastar para ver todas las consultas. `TimerManager.kt`, de Tomato, tiene unas líneas más para avisar de cada cambio guardado. Los textos nuevos están solo en castellano.


## 07 QR de respaldo

- **Hecho**: si el móvil no contesta por la red, el PC ofrece un QR que se lee con la cámara del móvil. **No se ha probado con un móvil ni en un escritorio real.**
  - PC: a los 2 s de un cambio sin respuesta sale la notificación «El móvil no contesta», con «Mostrar QR». Si el móvil contesta tarde, se quita sola. Está en `foco/pc/respaldo/` (`aviso.go`, `qr.go`, `ventana.go`).
  - PC: la ventana (`ventana.py`, GTK 4 y libadwaita, 80 líneas) renueva el QR cada segundo. También se abre a mano con `foco qr`, y `foco emparejar` enseña el código de emparejamiento en un QR.
  - Android: la app abre los enlaces `foco://`. Un QR de sincronizar pone el temporizador igual, sin red ni permisos. Uno ajeno, dañado o antiguo se explica y no hace nada. El de emparejar siempre pregunta antes. Está en `Qr.kt`, `Control.kt` y `Nodo.kt` (`shared/src/commonMain/.../foco/`), `PantallaQr.kt` y `MainActivity.kt`.
  - **Corregido un fallo de los bloques 05 y 06**: la variante `foss` de Tomato quitaba el permiso `ACCESS_NETWORK_STATE` del APK. Sin él, lo previsible es que la app se cerrase al empezar a escuchar la red. Ese permiso no se pregunta al usuario y ya estaba en `permisos.md`.
- **Comprobado**: `scripts/test.sh todo` en verde. No se ha modificado ningún test existente.
  - Los tests leen el QR con una biblioteca distinta de la que lo dibuja y comprueban el mensaje, su firma y que el tiempo avanza. Un caso común asegura que Go y Kotlin entienden el mismo enlace.
  - También demuestran que con respuesta no hay aviso, que sin ella sale uno solo, y que rechazar el emparejamiento no cambia nada. Usan un bus privado y un servicio de notificaciones falso.
  - `scripts/test.sh apk` revisa ahora el manifiesto final: sin `CAMERA`, con `foco://` y con los cuatro permisos de red.
  - La ventana se abrió a mano en una pantalla virtual: enseña los dos QR, los errores, y el de sincronizar cambia. No se ha visto su aspecto.
  - **NO demuestran** que la cámara del móvil ofrezca abrir `foco://`, ni que la notificación, su botón y `systemd-run` funcionen en GNOME. `PantallaQr.kt` y `MainActivity.kt` solo compilan.
- **Pendiente que puede hacer Claude**:
  - Si la cámara no abre `foco://`: enlace `https` a una página que abra la app, con los datos tras `#` (bloque 08, según la prueba).
  - Contar en `README.md` las órdenes `foco qr` y `foco emparejar`, y los paquetes de GTK para Python (bloque 08).
- **Pendiente que necesita al usuario**: seguir `PRUEBAS.md`, 07, con la wifi del móvil apagada. Lo primero es ver si la cámara ofrece abrir Foco, porque de eso depende todo lo demás. Hay que repetir `install.sh`.
- **Revisar en el futuro**:
  - Quien use el PC sin móvil, o con el móvil en reposo, verá el aviso en cada cambio. Si molesta, hace falta una forma de apagarlo; hoy no la hay.
  - Un QR viejo del mismo cambio se detecta si retrasa el reloj de la fase en curso. No se detecta si es de otra fase o si el móvil está en pausa: el mensaje no lleva la hora.
  - Tras escanear, el PC no se entera: el aviso sigue ahí hasta que se cierre o vuelva la red.
  - Justo después de arrancar `foco` no hay QR de sincronizar hasta el primer cambio; la ventana lo dice.
  - El QR de emparejar lleva el código secreto: no conviene enseñarlo en una pantalla compartida.
  - `MainActivity` es ahora `singleTask`, para no abrir dos veces la app desde la cámara. Es un cambio en un fichero de Tomato.
- **Cambios respecto al plan**: la ventana va dentro del programa `foco` en vez de instalarse aparte. Se añaden dos bibliotecas de Go: `rsc.io/qr` y, solo para tests, `gozxing` (en `CREDITS.md`). El arreglo del permiso no estaba en el plan.

## 08 Cierre

- **Hecho**:
  - Revisión de todo lo cambiado respecto a Tomato. Fallos corregidos:
    - El PC dejaba de oír al móvil al cambiar de red, y no preguntaba al despertar. Ahora mira cada 5 s por dónde saldría el multicast y, si cambia o ha estado suspendido, vuelve a abrir la red y saluda (`foco/pc/sincro/enlace.go`, `reloj.go`).
    - El reloj del PC se paraba durante la suspensión: al despertar podía atrasar al móvil. Ahora usa uno que la cuenta.
    - Un cambio hecho sin red y en pausa se perdía. Ahora se repite al volver la red, en el PC y en el móvil (`nodo.go`, `Nodo.kt`).
    - Al pasar los datos a un móvil nuevo se copiaban el código y el identificador, y los dos móviles parecerían uno. Ya no se copian: hay que emparejar otra vez.
    - El aviso «El móvil no contesta» no se podía apagar. Ahora tiene «No volver a avisar».
    - La app decía «Tomato+» en la pantalla principal y en «Acerca de». Ahora dice «Foco».
  - `README.md` y `PRIVACY.md` nuevos, y «Acerca de» con código, privacidad y créditos.
  - F-Droid: ficha propia en inglés y español, pasos en `foco/docs/fdroid.md` y una comprobación en `scripts/test.sh apk` de que `foss` no lleva nada propietario.
  - `PRUEBAS.md` en 18 pasos y borrador del mensaje a los autores. No se ha enviado ni subido nada.
- **Comprobado**:
  - `scripts/test.sh todo` pasa desde un clon limpio (con `local.properties` apuntando al SDK; las bibliotecas ya descargadas se reutilizan).
  - Los tests demuestran, con redes simuladas, que se reabre al cambiar de red, que se nota la suspensión, que el cambio sin confirmar llega y que no se avisa más si se pide.
  - La versión de publicación compila con el código reducido.
  - NO demuestran que funcione con una wifi o una suspensión reales, ni con `install.sh` ejecutado. «Acerca de» compila y sus enlaces apuntan a ficheros que existen, pero no se ha visto en pantalla. La versión reducida no se ha ejecutado. La receta de F-Droid no se ha pasado por sus herramientas.
- **Pendiente que puede hacer Claude** (ya sin bloque; según lo que digan las pruebas):
  - Si la cámara no abre `foco://`: enlace `https` a una página que abra la app.
  - Si alguna app se salta el DNS: ampliar la lista o bloquearla aparte.
  - Traducir las pantallas de Foco.
- **Pendiente que necesita al usuario**: lo del resumen de arriba.
- **Revisar en el futuro**:
  - Seguridad del ayudante root: no se han encontrado formas de que otro usuario lo use ni de hacerle escribir algo que no sea la lista. Si su socket falla (por ejemplo, sin descriptores libres), termina, desbloquea y systemd lo reinicia.
  - Alguien en la misma wifi puede leer los mensajes y repetir uno reciente, lo que movería la cuenta de la fase en curso. No puede inventar cambios.
  - Un cambio sin confirmar se olvida si antes de volver la red se reinicia el programa o la app.
  - Si Android cerrase la VPN sin avisar, la app seguiría diciendo que bloquea. Se ve porque falta la llave.
  - Una VPN en el PC que se lleve todo el tráfico impide la sincronización por red.
  - `Hosts.Bloqueado` y `PeerVisto` (en Go) solo los usan los tests.
  - La variante `play` conserva la clave de RevenueCat de Tomato: no hay que publicarla.
  - Al traer cambios de Tomato habrá conflictos en `README.md` y `fastlane/`: se conservan los de Foco.
- **Cambios respecto al plan**: la ficha no lleva imágenes, porque las de Tomato no enseñan Foco y para hacer otras hace falta un móvil. Lo demás, como estaba previsto.

## 09 Identidad

- **Hecho**:
  - Logo propio: una «F» con forma de lámpara (un foco) sobre un punto, amarilla sobre azul. El original es `foco/marca/foco.svg`; `foco/marca/generar.py` saca de él todos los demás ficheros sin instalar nada.
  - Android: icono adaptable y monocromo, notificaciones, botón rápido, widget de historial y su vista previa, y «Acerca de».
  - Linux: icono en color y simbólico en `foco/pc/iconos/`. `install.sh` los pone en `/usr/local/share/icons/hicolor` y `uninstall.sh` los quita. Los usan el aviso «El móvil no contesta» y la ventana del QR.
  - También la ficha de `fastlane/` y la cabecera del README.
  - Textos: la copia de seguridad se llama `foco-backup-…`; «Acerca de» ya no pide traducir Tomato; las donaciones dicen que son para Nishant Mishra, autor de Tomato. Las plantillas de incidencias de GitHub ya no se asignan a esa persona.
- **Comprobado**:
  - `scripts/test.sh marca`: volver a generar no cambia ningún fichero. En los PNG compara los píxeles, no la compresión.
  - `scripts/test.sh apk`: el icono del manifiesto del APK ya compilado lleva, en sus capas de color y monocroma, el trazo de `foco.svg`.
  - Tests del nombre de la copia, los textos de donación, el icono del aviso y los dos guiones, en simulacro.
  - Mirado a 16, 48 y 512 px sobre claro y oscuro. El primer diseño quedaba pequeño y apagado a 16 px, y se corrigió. La ventana del QR arranca con el cambio en una pantalla virtual, pero no se ha hecho captura.
  - NO demuestra cómo se ve en un móvil o en GNOME de verdad.
- **Pendiente que puede hacer Claude**:
  - El lanzador `.desktop` (bloque 10). Hasta entonces, en Wayland la ventana del QR puede salir con un icono genérico en la barra.
  - Los textos nuevos de donación están solo en español (bloque 12).
- **Pendiente que necesita al usuario**: repetir `foco/pc/install.sh`, actualizar el APK y mirar los iconos (`PRUEBAS.md`, 3c). Hacen falta root, un móvil y una pantalla. Hasta repetir la instalación, el PC sigue con la versión anterior.
- **Revisar en el futuro**:
  - La vista previa del widget de historial es una imagen de Tomato retocada una vez: `generar.py` no la hace ni la vigila. Si cambia el logo, hay que retocarla.
  - `generar.py` solo entiende los trazos que usa este logo (rectas y arcos cortos). Con otro tipo de curva se para con un error.
  - No se ha buscado si ya existe una marca parecida. Conviene hacerlo antes de publicar.
  - El botón de patrocinio de GitHub (`.github/FUNDING.yml`) sigue llevando a nsh07, a propósito.
- **Cambios respecto al plan**: los ficheros `tomato_logo_*` conservan el nombre, aunque el dibujo es el de Foco, para que traer cambios de Tomato dé menos conflictos. La versión de escritorio de Tomato y la de Google Play, que Foco no publica, tienen el icono nuevo pero aún dicen «Tomato» en algunos textos.

## 10 Aplicación de Linux

- **Hecho**:
  - Ventana «Foco» (GTK 4 y libadwaita, sin usar nada posterior a la 1.3 de este equipo): dice la fase y el tiempo, si bloquea, cómo está el móvil y si Focus Timer está abierto. Cuando algo falla explica qué hacer y, si se puede, pone un botón: reiniciar el bloqueo, arrancar Foco, abrir Focus Timer o ir a su página.
  - «Mostrar QR de sincronización» está fijo abajo. «Emparejar móvil» enseña el QR y esconde el código hasta que se pide.
  - Se eligen los servicios bloqueados, también YouTube y Discord, sin contraseña. Durante un foco se puede añadir, no quitar.
  - Interruptor para el aviso «El móvil no contesta», «Acerca de» y lanzador en el menú de aplicaciones. `foco qr` y `foco emparejar` siguen.
  - Ficheros: la ventana, en `foco/pc/respaldo/` (`principal.py`, `textos.py`, `ventana.py`, `estado.go`); la orden nueva del ayudante, en `foco/pc/bloqueo/elegir.go`; el lanzador, `foco/pc/app.foco.Ventana.desktop`, que ponen y quitan los dos guiones. Capturas en `foco/marca/capturas/`.
- **Comprobado**:
  - `scripts/test.sh todo` pasa.
  - Los tests demuestran: que el ayudante rechaza sin tocar nada un servicio desconocido, un dominio, una línea larga, otro usuario o quitar algo durante un foco; que lo elegido sobrevive a un reinicio y a una reinstalación; que el estado por D-Bus es correcto en cada situación del plan; y que el código no sale en registros ni órdenes. Con dos fugas puestas a propósito, los tests de fugas fallan, como deben.
  - Probado una vez a mano, no con un test que quede: el programa y el ayudante reales, en una red y un bus aislados y con un `hosts` temporal. Desde la ventana se cambiaron servicios y el aviso; un móvil simulado empezó, pausó y pasó al descanso, y bloqueó y desbloqueó lo elegido; volver a abrirla mantuvo la primera abierta.
  - Miradas 11 capturas, en claro, oscuro y a 340 px de ancho: sin textos cortados. Mirándolas se corrigió que el botón del QR se perdía al deslizar.
  - NO demuestran: que `install.sh` funcione (solo se ha probado en simulacro), cómo se ve en GNOME de verdad, ni los botones «Reiniciar», «Arrancar Foco», «Abrir» y «Ver página», que no se han pulsado. Tampoco se ha visto la variante «Focus Timer está cerrado» con su botón, solo «no está instalado». Los tests no pulsan la ventana: comprueban sus textos y lo que hay detrás.
- **Pendiente que puede hacer Claude**:
  - Meter el lanzador, los iconos y las dependencias de la ventana en el paquete (bloque 11).
  - Usar las capturas en el README (bloque 13).
- **Pendiente que necesita al usuario**: repetir `foco/pc/install.sh` y hacer los pasos 3d a 3h de `PRUEBAS.md`. Hacen falta root y su pantalla. Hasta entonces sigue la versión anterior, sin ventana.
- **Revisar en el futuro**:
  - Si se instala a mano una lista nueva, un servicio ya elegido conserva su elección aunque la lista cambie su valor de partida.
  - Cualquier programa del usuario puede cambiar los servicios fuera de un foco, igual que ya podía bloquear y desbloquear.
  - La ventana está solo en español.
  - `capturar.py` usa funciones internas de GTK porque PyGObject 3.42 no las ofrece: puede romperse con otra versión. Solo sirve para hacer capturas.
- **Cambios respecto al plan**: `foco emparejar` ya no enseña el código al abrirse: hay que pulsar «Mostrar el código». Lo demás, como estaba previsto.

## 11 Paquete .deb

- **Hecho**:
  - `scripts/paquete.sh` crea `build/foco_2.0.1_amd64.deb` (1,7 MB) sin root. Lleva el programa ya compilado, la ventana, los iconos, el lanzador, los dos servicios, la lista y las licencias. Lo que hay detrás está en `foco/pc/paquete/`.
  - Al instalar prepara el servicio de bloqueo y abre el puerto en `ufw` o `firewalld` si están en uso. No escribe nada en la casa del usuario, salvo para retirar el servicio viejo de `install.sh`.
  - La primera vez, abrir «Foco» arranca la sincronización y crea el código. La ventana muestra entonces «Falta activar el bloqueo» con «Activar», que pide la contraseña una vez (`foco/pc/activar.go`).
  - Actualizar conserva el código, los servicios elegidos y el `rev`. Si había una instalación de `install.sh`, la sustituye sin tener que emparejar ni activar otra vez.
  - Desinstalar quita antes el bloqueo de `/etc/hosts`. Si no puede, no se desinstala y lo dice. `purge` borra también la configuración y el código.
- **Comprobado**:
  - Pasan los cuatro grupos de `scripts/test.sh` (go, kotlin, apk y marca), lanzados por separado a la vez.
  - Los tests instalan, actualizan, migran, desinstalan y purgan con el `dpkg` de verdad, sobre una raíz temporal. También desinstalan con cada orden rota (`systemctl`, `ufw`, `firewall-cmd`, `runuser`, `getent`): `/etc/hosts` queda limpio siempre.
  - Comprueban además el contenido, los propietarios y los permisos, y que no hay rutas de este equipo ni nada con forma de código.
  - `lintian` no está instalado y su test se salta. Se pasó una vez a mano, extraído en una carpeta temporal: ningún error, con una excepción declarada (el programa es estático a propósito), y avisos por llamar a `systemctl` directamente y por no tener página de manual.
  - Dos construcciones seguidas dan el mismo fichero, byte a byte.
  - Mirada la captura nueva, `foco/marca/capturas/por-activar.png`. Las demás se rehicieron.
  - NO demuestran: que se instale con doble clic, que systemd arranque los servicios nuevos, que `pkexec` active el bloqueo ni que los servicios del usuario se reinicien al actualizar. En los tests esas órdenes son falsas. El botón «Activar» no se ha pulsado.
- **Pendiente que puede hacer Claude**: contar el paquete en el README (bloque 13).
- **Pendiente que necesita al usuario**: los pasos 3i a 3l de `PRUEBAS.md`. Hacen falta root y su pantalla.
- **Revisar en el futuro**:
  - En un ordenador con varios usuarios solo se bloquea para uno: el último que pulse «Activar».
  - Si el cortafuegos se enciende después de instalar, el puerto no se abre solo.
  - Quien venga de `install.sh` conserva su lista: si no es idéntica a la que trae el paquete, no se renovará con él.
  - Usar `install.sh` o `uninstall.sh` con el paquete puesto mezcla las dos instalaciones: `uninstall.sh` borra `/etc/foco`, que el paquete necesita. Se arregla reinstalando el paquete.
  - Pide libadwaita 1.2 o posterior: un Ubuntu 22.04 sin más trae una anterior y no lo dejará instalar. Solo se ha construido para amd64; el guion admite arm64, sin probar.
  - `purge` solo borra el código del usuario activado, no el de otras cuentas.
- **Cambios respecto al plan**:
  - El servicio de usuario lo activa la ventana, no el paquete: así no corre en cuentas que no usan Foco.
  - Para Focus Timer la ventana ya abría su página de Flathub; solo se ha añadido la explicación.

## 12 Pulir el móvil

- **Hecho**:
  - Primeros pasos: emparejar, bloquear y avisos. Se pueden saltar y repetir desde Ajustes, y cada permiso se pide al tocar su botón (`PrimerUso.kt`, `PantallaPrimerUso.kt`). A quien ya tenía Foco configurado no le salen.
  - Permiso de VPN: hay un texto distinto para «ahora no», para el aviso de Android cerrado y para el permiso concedido, que avisa de cuándo saldrá la llave (`Bloqueo.kt`).
  - Al encontrar el ordenador salen dos botones iguales: leer el QR o escribir el código (`FocoAjustes.kt`).
  - Bajo el temporizador se ve si bloquea o qué falta, y al tocarlo se abre Ajustes (`EstadoBloqueo.kt`).
  - Al encender el móvil, tras el primer desbloqueo, o al actualizar la app: si está emparejado vuelve a escuchar, y un foco a medias sigue con su bloqueo, descontando el tiempo apagado (`AlEncender.kt`, `Arranque.kt` y cambios pequeños en `TimerManager.kt` y en el almacén de la sesión).
  - Pantallas de Foco en español e inglés (`foco.xml`). El resto de idiomas ve Foco en inglés.
  - `scripts/publicar-apk.sh` compila la versión de publicación y la firma con la clave del usuario. Si falta la clave o está dentro del repositorio, no sigue y explica qué hacer.
- **Comprobado**:
  - `scripts/test.sh todo` pasa. En Kotlin, 263 tests sin fallos ni saltados. En Go sigue saltándose uno, el de `lintian`, porque no está instalado, como en el bloque 11.
  - Los tests demuestran, con un reloj y una red simulados: que saltarse los primeros pasos deja el temporizador funcionando; los tres textos de la VPN; que al arrancar solo escucha si está emparejado, que un foco a medias bloquea y que uno acabado con el móvil apagado no; y que ningún texto falta en un idioma ni está suelto en el código.
  - El APK lleva el permiso de arranque, y las reglas de Android 17 para arrancar servicios al encender se leyeron en developer.android.com.
  - `publicar-apk.sh` se ejecutó entero una vez, con la clave de depuración que ya había en el equipo: firma y la firma se verifica. Ese APK se borró.
  - NO demuestran: nada de esto se ha visto en un móvil. En concreto, que Android entregue el aviso de arranque, que el servicio y la VPN se abran entonces, que el contador de encendidos distinga un reinicio (esa parte no tiene test), ni el aspecto de las pantallas nuevas. La versión reducida que se publica compila, pero nunca se ha ejecutado.
- **Pendiente que puede hacer Claude**: contar en el README los primeros pasos y el arranque (bloque 13).
- **Pendiente que necesita al usuario**:
  - Los pasos 3m a 3t de `PRUEBAS.md`: hace falta su móvil.
  - Crear su clave de firma, guardar una copia fuera del equipo y ejecutar `scripts/publicar-apk.sh`. Si la pierde, no podrá actualizar la app a quien la tenga instalada.
- **Revisar en el futuro**:
  - Sin emparejar, un foco en pausa sigue bloqueando tras reiniciar, como cualquier pausa, y no hay cuenta atrás que lo recuerde: se quita al abrir la app y parar.
  - Entre encender el móvil y el primer desbloqueo no se escucha ni se bloquea.
  - Android puede silenciar el sonido de una app arrancada al encender. Podría afectar a la alarma si se elige el volumen multimedia para ella.
  - La primera vez que se actualice desde una versión anterior y se reinicie a la vez, la sesión a medias se pierde, como antes.
  - Al traer novedades de Tomato, mirar `TimerManager.restoreSession` y `SharedPreferencesTimerStateStore`: Tomato descarta la sesión al reiniciar y Foco no.
  - El inglés lo ha escrito Claude y no lo ha revisado nadie.
- **Cambios respecto al plan**:
  - Android no distingue entre cancelar y cerrar su aviso de VPN: los dos cuentan como «cerrado». «Rechazado» es decir que no en la explicación de Foco.
  - Un foco infinito no se recupera al reiniciar: contaría como trabajo todo el tiempo apagado.
  - La sesión en marcha ya no entra en las copias de seguridad: en un móvil nuevo parecería un reinicio y podría bloquear por un foco viejo.

## 13 README y cierre

- **Hecho**:
  - `README.md` nuevo, para quien llega sin saber nada: qué es, por qué, cómo funciona, de dónde sale, instalar sin terminal, límites y problemas. Lleva el aviso de no autoría tal cual y traducido al inglés.
  - Revisado lo cambiado desde el bloque 09. Dos arreglos, cada uno con su test:
    - `install.sh` y `uninstall.sh` se paran si está puesto el `.deb` (`foco/pc/comun.sh`). Antes, el segundo borraba la configuración que el paquete necesita. En simulacro solo avisan.
    - «Acerca de», en Linux, ya no presenta a nadie como autor de Foco y dice que se ha generado con IA.
  - Al día `PRIVACY.md` (decía que al desinstalar se borra todo, y el `.deb` conserva el emparejamiento), `CREDITS.md`, `foco/docs/arquitectura.md`, `foco/docs/aviso.md` y la ficha de `fastlane/`.
  - `PRUEBAS.md` pasa a 14 pasos pendientes, agrupados y con lo más arriesgado primero.
- **Comprobado**:
  - Desde un clon limpio pasa `scripts/test.sh todo` y se crea el `.deb`. Al clon solo se le añadió `local.properties`, que dice dónde está el SDK. Usó las descargas de Go y Gradle que ya había en este equipo: no demuestra que compile en uno recién instalado.
  - Un test nuevo (`foco/pc/leeme_test.go`) falla si se rompe un enlace interno de `README.md`, `PRIVACY.md`, `CREDITS.md` o `PRUEBAS.md`, o si el aviso cambia una palabra o se mueve.
  - En la revisión del ayudante root, los guiones del `.deb` y el arranque de Android no se vio otro fallo importante. Es una lectura del código, no una auditoría de seguridad.
  - Las capturas se rehicieron y se miró la de «Acerca de». Solo cambió esa.
  - NO demuestran: nada nuevo en equipos reales. Los enlaces a otras webs no se han abierto, y el README no se ha visto en GitHub.
  - `lintian` sigue sin instalar: su test se salta, como en los bloques 11 y 12.
- **Pendiente que puede hacer Claude**: arreglar lo que salga de `PRUEBAS.md`. No queda ningún bloque en el plan.
- **Pendiente que necesita al usuario**: la lista del principio de este fichero. Hacen falta su contraseña, su móvil, su clave y su cuenta de GitHub.
- **Revisar en el futuro**:
  - Tras reiniciar a medio foco, las estadísticas suman también el tiempo con el móvil apagado: un foco de 25 min cuenta 25. Es lo que comprueba `ArranqueTest`, aunque una decisión del plan dice que solo cuenta lo que ha medido el móvil. No se ha tocado.
  - Al leer un QR sin estar emparejado, el móvil aún habla de «foco emparejar», que funciona pero es una orden de terminal. Un test exige ese texto y la regla es no cambiar tests.
  - El README dice qué está probado y qué no: hay que cambiarlo según salga `PRUEBAS.md`. También nombra la versión 2.0.1 en el fichero del paquete.
  - El inglés del README y de la ficha lo ha escrito Claude y no lo ha revisado nadie.
- **Cambios respecto al plan**: donde el plan pedía decir que se programó «con ayuda de Claude Code», va el aviso obligatorio, que es más claro. El README enlaza a Releases aunque aún no haya nada publicado, y lo dice.

## 14 Android: bloqueo por app

- **Hecho**:
  - «Bloquear apps», en los ajustes de Foco: durante el foco, una pantalla tapa las apps elegidas (de serie, TikTok, X e Instagram). Viene apagado, es aparte de la VPN y explica cada permiso antes de pedirlo.
  - La pantalla que tapa, en Material 3 Expressive: cuenta atrás en un anillo ondulado, icono de la app y un botón grande.
  - Arreglado un fallo que encontró el usuario: la pantalla salía también sobre Foco. Una pausa antigua se comía el aviso de que Instagram se había cerrado. Dos tests nuevos lo cubren.
  - Al día `PRIVACY.md`, `CREDITS.md`, `README.md`, `PRUEBAS.md`, `foco/docs/permisos.md` y `foco/docs/arquitectura.md`.
- **Comprobado**:
  - El usuario, en su Pixel con Android 17 y la versión final: «funciona todo y es de inmediato». Respondía a una lista: las tres apps se tapan y vuelven al parar, Foco se puede usar mientras tanto, datos móviles, pantalla dividida y vídeo flotante. No contestó punto por punto.
  - `scripts/test.sh todo` pasa. Demuestra, con avisos simulados, cuándo se tapa y se destapa, y que el APK pide solo los dos permisos previstos.
  - La regla nueva, simulada con 24 horas de avisos reales de ese móvil: de 651 falsas alarmas a 10, de un segundo como mucho.
  - NO demuestran: otros móviles ni otras versiones de Android, el gasto de batería, ni la versión reducida que se publica, que compila pero no se ha ejecutado. Claude no ha visto la pantalla nueva en marcha.
- **Pendiente que puede hacer Claude**: buscar la causa de dos tests de Kotlin que fallaron una vez cada uno y al repetir pasaron: `SettingsViewModelTest` («session length is updated on action», de Tomato) y `ControlTest` («al emparejar con otro codigo se firma con el nuevo»). Los dos por tiempo agotado.
- **Pendiente que necesita al usuario**: nada de este bloque. Siguen los pasos de `PRUEBAS.md`.
- **Revisar en el futuro**:
  - Android no deja cerrar desde fuera un vídeo flotante. Si algún día uno se escapa, es por esto.
  - Se puede saltar quitando los permisos en los ajustes de Android. Es una ayuda, no un candado.
  - Al traer novedades de Tomato, conservar en `Theme.android.kt` que el tema funcione fuera de una actividad.
  - El inglés de los textos nuevos lo ha escrito Claude y no lo ha revisado nadie.
- **Cambios respecto al plan**:
  - El rediseño de la pantalla, a petición del usuario.
  - Con su permiso, un test de `install.sh` usa una ruta de paquete falsa: fallaba en equipos con el `.deb` puesto. No cambia lo que comprueba.

## 15 Linux: una sola ventana

- **Hecho**:
  - La ventana de Foco tiene dos pestañas. «Temporizador»: anillo con la cuenta atrás, etapas del ciclo, botones de empezar, pausar, seguir, saltar y parar, y si bloquea y si el móvil está conectado. «Ajustes»: lo que ya había y un acceso a las duraciones de Focus Timer. Está en `foco/pc/respaldo/principal.py` y `textos.py`.
  - Focus Timer sigue llevando la cuenta. Foco le da órdenes por D-Bus y lo arranca sin enseñar su ventana si está cerrado (`foco/pc/focustimer/ordenes.go`).
  - Arreglado lo que encontró el usuario: con el móvil desemparejado, el QR de sincronizar no servía y el mensaje mandaba a la terminal. Ahora ese mensaje dice qué botón pulsar, debajo de ese QR está «Emparejar móvil», y la fila del móvil ofrece «Emparejar» si no está conectado.
- **Comprobado**:
  - El usuario, en su PC y su Pixel, siguiendo dos listas: el pomodoro entero desde Foco («todo perfe»), y emparejar por QR con y sin wifi («ahora funciona todo bien»). No contestó punto por punto.
  - Los tests abren la ventana de verdad en una pantalla que no se ve, y demuestran que cada botón pide lo correcto, que no hay eco y que se recupera si Focus Timer se cierra.
  - Capturas en claro, oscuro y estrecha en `foco/marca/capturas/`. Tras el último arreglo, Claude miró solo dos de las que cambiaron.
  - NO demuestran: otras versiones de GNOME o de Focus Timer, ni cómo suena con un lector de pantalla: solo que los botones tienen nombre.
- **Pendiente que puede hacer Claude**: la causa de los dos tests de Kotlin que fallan a veces, anotados en el bloque 14. Sigue sin buscarse.
- **Pendiente que necesita al usuario**: nada de este bloque. Siguen los pasos de `PRUEBAS.md`.
- **Revisar en el futuro**:
  - Con Focus Timer cerrado, las duraciones se leen de su fichero de ajustes. Si cambia de formato, la hora mostrada en parado podría no ser la real.
  - El adelanto de tiempo en Focus Timer usa algo sin documentar, como desde el bloque 02.
  - La versión en inglés del móvil nombra los botones del PC en español, porque la ventana del PC solo está en español.
- **Cambios respecto al plan**:
  - El aspecto imita el de Focus Timer, a petición del usuario. El paquete pide por eso `python3-gi-cairo`.
  - El arreglo del emparejado no estaba en el plan. Incluye un cambio de texto previsto para el bloque 17, con su test, que el plan permitía cambiar.

## 16 Guía rápida animada en los dos

- **Hecho**:
  - Una guía de cuatro pantallas, con los mismos textos y dibujos en el PC y en el móvil: qué hace, emparejar (o «Ya están emparejados»), empezar un foco, y qué se bloquea y cómo parar.
  - Cada dibujo se mueve una vez, unos 3 segundos, y se queda en la imagen final. Con las animaciones quitadas sale ya terminado.
  - Linux: sale sola una vez dentro de la ventana y se repite desde Ajustes.
  - Android: sustituye a los tres primeros pasos. Los permisos se piden en su pantalla, al pulsar cada botón, y ahora incluye también «Bloquear apps». En español e inglés.
  - Arreglada la captura del final de Ajustes, que nunca bajaba hasta el final.
- **Comprobado**:
  - El usuario, en su Pixel y su PC, con una lista de pasos: «Todo perfe». No contestó punto por punto, y quitar las animaciones era opcional: no consta que lo probara.
  - Claude revisó 24 fotogramas y las capturas de la guía en Linux. No ha visto la del móvil en marcha.
  - `scripts/test.sh` pasa entero. Demuestra que sale una vez, se salta y se repite, el texto según esté emparejado, que con las animaciones quitadas no se mueve nada, que se detiene al salir y que textos y dibujos coinciden en los dos equipos.
  - NO demuestran: cómo se ven los dibujos en el móvil, porque los tests miran los datos y no la pantalla. Ni la guía en un móvil recién instalado: el usuario la abrió desde Configuración.
- **Pendiente que puede hacer Claude**: la causa de los dos tests de Kotlin que fallan a veces, anotados en el bloque 14. Sigue sin buscarse.
- **Pendiente que necesita al usuario**: ver la guía salir sola en una instalación nueva del móvil. Está en el paso 2 de `PRUEBAS.md`.
- **Revisar en el futuro**:
  - El inglés de la guía lo ha escrito Claude y no lo ha revisado nadie.
  - El logo de los dibujos está copiado a mano en dos ficheros. Si cambia el logo, hay que cambiarlo también ahí.
- **Cambios respecto al plan**:
  - Con permiso del usuario, se cambió en los tests de «Primeros pasos» la lista de pantallas esperada. Siguen comprobando lo mismo: saltar, repetir, volver atrás y que no se pide nada sin pulsar.

## 18 Antivagos: nombre, logo y estética común

- **Hecho**:
  - La app se llama Antivagos en todo lo que se ve, en los dos equipos. «Foco» es solo la fase. Los nombres internos no cambian, para actualizar encima sin emparejar otra vez.
  - Logo nuevo: `foco/marca/generar.py` crea todos los iconos desde `foco/marca/antivagos.svg`.
  - El tomate tiene tres caras (foco, pausa y descanso). Sale en el temporizador, en la guía y en la pantalla que tapa las apps, con frases que rotan.
  - Colores en `foco/marca/colores.json` y palabras comunes para los dos equipos. En el móvil se pueden activar los colores del fondo de pantalla.
  - A petición del usuario: «Bloquear redes sociales» y «Bloquear apps» son ahora una sección, «Bloquear distracciones» (`Distracciones.kt`, `BloqueoAjustes.kt`). Marcar una red vale para su web y su app.
  - Arreglado lo que encontró el usuario: el aviso «Esperando a tu ordenador» no se dejaba quitar.
  - Capturas del móvil en el README y en la ficha de `fastlane/`, y un `.deb` 2.0.1 rehecho con el logo nuevo.
- **Comprobado**:
  - El usuario, en su Pixel y su PC: «Todo funciona perfecto, y se ve genial», y tras los arreglos y la sección única, «Todo perfe». No contestó punto por punto.
  - Claude, en el Pixel: los tres estados del temporizador, la notificación y TikTok tapado. Puestas al lado de las de Linux, las capturas parecen de la misma familia: mismo personaje, colores y palabras.
  - El logo antiguo de la notificación se fue al reiniciar el móvil: era la caché de Android. El APK ya llevaba solo el nuevo.
  - `scripts/test.sh` pasa entero. Demuestra que no queda «Foco» como nombre de la app, que iconos, colores y palabras coinciden, que el contraste llega a 4,5, que al actualizar se conservan los datos y que, si a un bloqueo le falta un permiso, el otro sigue.
  - NO demuestran: el icono temático, el botón rápido y el widget en el móvil, ni la app en inglés. Claude no ha visto la sección nueva en el móvil, porque al lado sale el código de emparejamiento: solo la ha mirado el usuario. Tampoco consta que se probara quitando un permiso.
- **Pendiente que puede hacer Claude**: en el 17, poner al día los textos del README y la ficha con el bloqueo único. La causa de los dos tests de Kotlin que fallan a veces sigue sin buscarse.
- **Pendiente que necesita al usuario**: renombrar el repositorio de GitHub a Antivagos y subir la rama. Hasta entonces, los enlaces al repositorio no abren lo nuevo. Y el paso 13 de `PRUEBAS.md`.
- **Revisar en el futuro**:
  - El anillo del móvil se llena con el tiempo pasado y el de Linux se vacía con el que queda: cada uno hereda el de su app de origen.
  - Las capturas del móvil se hacen a mano: si cambia la pantalla, hay que repetirlas.
  - La ficha en inglés usa capturas en español.
- **Cambios respecto al plan**:
  - La sección única de bloqueo no estaba en el plan. A cambio, ya no se puede bloquear solo la web o solo la app de una red.
  - El arreglo del aviso de espera tampoco estaba.

## 17 Cierre de la versión 2.1

- **Hecho**:
  - Repaso de lo cambiado desde el bloque 14: permisos, apps protegidas, batería, privacidad y licencias. Sin fallos importantes.
  - Al reiniciar el móvil a medio foco, el tiempo apagado ya no suma en las estadísticas (`TimerManager.kt`).
  - Versión 2.1.0 en los dos equipos y `build/foco_2.1.0_amd64.deb`.
  - Al día `README.md`, `PRIVACY.md`, la ficha de `fastlane/`, `foco/docs/arquitectura.md` y `foco/docs/fdroid.md`. `CREDITS.md` y `foco/docs/permisos.md` se revisaron y no hizo falta cambiarlos.
  - `PRUEBAS.md`, de 14 pasos a 10.
- **Comprobado**:
  - El usuario, en su PC: «va perfe», tras una lista con actualizar el `.deb`, ver la versión, seguir conectado e Instagram en el navegador. En su Pixel: «todo ha funcionado genial», tras reiniciar a medio foco. No contestó punto por punto, ni dijo qué navegador usa ni cuántos minutos sumaron las estadísticas.
  - Las cuatro partes de `scripts/test.sh todo` pasan desde clones limpios, lanzadas por separado y a la vez. Los tests nuevos demuestran que no se suma el tiempo apagado, tampoco con dos reinicios, y que no se pierde lo hecho antes de una pausa.
  - Se comparó línea a línea lo añadido con el código de Mindful: solo coinciden líneas corrientes de Android.
  - La versión reducida del APK compila.
  - NO demuestran: el gasto de batería, que solo se ha mirado leyendo el código, ni que la versión reducida funcione. La comparación con Mindful no vería código copiado y reescrito.
- **Pendiente que puede hacer Claude**: la causa de los dos tests de Kotlin que fallan a veces, anotados en el bloque 14. Esta vez pasaron.
- **Pendiente que necesita al usuario**: lo del resumen de arriba.
- **Revisar en el futuro**:
  - Tras un reinicio se pierde hasta un minuto de estadísticas: el medido desde el último guardado.
  - Si Focus Timer rechaza la orden de empezar, `foco` podría tomar la siguiente fase automática por un cambio del usuario (`foco/pc/focustimer/puente.go`). Visto al leer el código; no se ha reproducido ni cambiado.
- **Cambios respecto al plan**:
  - Las capturas del PC se rehicieron, pero solo cambió la de «Acerca de»: las del README ya estaban al día.

## Arreglo de la 2.1.0: el APK de publicación se cerraba al abrirse

- **Causa**: los widgets (Glance) traen WorkManager 2.7.1, que al arrancar crea su base de datos por su nombre con Room 2.2.5. La regla de ese Room guarda la clase, pero no su constructor, y R8 lo borraba: `Failed to create an instance of androidx.work.impl.WorkDatabase`. La versión de pruebas no se reduce, y por eso iba bien.
- **Hecho**:
  - Una regla en `androidApp/proguard-rules-foss.pro` que conserva ese constructor. La reducción sigue activada: el APK pasa de 5,7 a 6,3 MB.
  - `scripts/comprobar-reducido.py`, dentro de `scripts/test.sh apk`: compila la versión reducida y mira que sigan las clases que se crean por su nombre (manifiesto, arranque, bases de datos, trabajos y acciones de los widgets).
- **Comprobado**:
  - La comprobación falla con el APK roto y pasa con el arreglado. `go`, `kotlin`, `apk` y `marca` pasan.
  - En el Pixel 7a, con el APK reducido y firmado con la clave de depuración: Claude vio que abre y que el registro no tiene fallos. El usuario probó la guía, emparejar, sincronizar, VPN, TikTok, estadísticas y widgets: «Funciona absolutamente todo». No contestó punto por punto.
  - El APK firmado con la clave del usuario pasa la comprobación y es idéntico al instalado en el Pixel. El usuario dice haber probado el reinicio a medio foco en otro móvil. Claude no lo ha visto: el Pixel no se había reiniciado con esta versión.
  - NO demuestran: que no haya otros fallos de la reducción. La comprobación solo ve clases y constructores que faltan.
- **README**, a petición del usuario: sin el párrafo en inglés, y con los créditos y el aviso de no autoría al final. Se cambió para eso el test que fijaba el sitio del aviso; sigue exigiendo el texto exacto.
- **Revisar en el futuro**: la variante `play`, que no se publica, no lleva la regla y seguramente falla igual.

## 19 Windows: lo arriesgado primero

- **Hecho**:
  - `Antivagos.exe` se sincroniza con el Pixel por la red de casa con el código que ya compartían los equipos (`shared/src/jvmMain/.../foco/`).
  - Un servicio de Windows bloquea y desbloquea las webs en `hosts` (`foco/pc/windows/`, reutilizando `foco/pc/bloqueo/`). `instalar` y `quitar` son órdenes suyas.
  - Pantalla mínima en Configuración: usar un código o crear uno, ver la conexión y ver si bloquea.
  - `scripts/test.sh windows`, en unos 25 s.
  - Arreglado lo que colgaba `BuscarTest`: cancelar la búsqueda en su primer instante dejaba la red abierta. Va en el próximo APK.
- **Comprobado**:
  - El usuario, con su Pixel: «funciona todo y no hay avisos» tras una lista con empezar, pausar, seguir y parar en los dos sentidos, e Instagram en tres navegadores. No contestó punto por punto ni dio tiempos.
  - Visto por Claude en el registro del PC: `hosts` se bloquea y se limpia con cada foco; al finalizar solo la app, limpio a los 24 s; al finalizar también el servicio, limpio a los 5 s. Al final tiene el mismo tamaño que al empezar. La regla del cortafuegos es la prevista y Defender no ha detectado nada.
  - Los tests demuestran las reglas de sincronización con tres equipos, la red de verdad dentro del propio PC, que el código no sale en registros ni errores, y que `hosts` queda igual byte a byte.
  - NO demuestran: Linux y el móvil. Solo se ha comprobado que el código de Go para Linux compila.
  - NO consta: Firefox con «Protección máxima» ni Edge y Chrome con «DNS seguro». Se le preguntó varias veces y no lo contestó.
- **Pendiente que puede hacer Claude**: elegir qué webs se bloquean y emparejar con QR desde Windows, las dos en el 21. El usuario pidió el QR para no depender del Linux.
- **Pendiente que necesita al usuario**: los tests de `go`, `kotlin` y `apk` en su portátil, y las dos pruebas de Windows de `PRUEBAS.md`.
- **Revisar en el futuro**:
  - `quitar` solo se ha probado con un gestor de servicios falso.
  - Si alguien para el servicio a mano, limpia antes, pero no vuelve hasta reiniciar Windows. A las 16:05:39 se paró así; el usuario dice que fue él. En reposo, el programa aguantó 48 s sin pararse.
  - Un equipo nuevo empieza con `rev` 0. Si los demás se han reiniciado y no tienen un estado vivo, ignorarán su primer cambio hasta que alguno haga uno. Visto al leer el código, y ya pasaba entre Linux y el móvil.
  - Dos copias de la app abiertas serían dos nodos con el mismo id. Se arregla en el 21.
  - Los navegadores recuerdan el fallo hasta un minuto después de desbloquear.
- **Cambios respecto al plan**:
  - El reinicio del servicio, que era del 20, se adelantó: el usuario finalizó su proceso y se quedó bloqueado hasta reinstalar.
  - La primera versión tenía una fila que parecía un botón y no hacía nada. Ahora solo informa.

## 20 Windows: que nada quede bloqueado, e instalador

- **Hecho**:
  - `scripts/instalador.ps1` crea `build/Antivagos-2.1.0-setup.exe` (`foco/pc/windows/antivagos.iss`): menú Inicio, escritorio opcional, desinstalar desde Configuración, el tomate como icono y el servicio incluido. Lleva su propio Java.
  - Se abre al iniciar sesión, oculto junto al reloj, si se deja la casilla. Abrirlo dos veces enseña la ventana que ya había (`UnaSola.kt`).
  - Si `hosts` está ocupado, el servicio insiste y no dice que ha desbloqueado. El desinstalador limpia `hosts` también sin el servicio, y si no puede, se detiene.
  - Si el servicio desaparece con webs bloqueadas, la app lo dice y explica cómo arreglarlo.
- **Comprobado**:
  - El usuario: instalar, buscar, anclar y un foco sincronizado. Claude vio en el PC la instalación de las 16:49 encima de la anterior, el servicio en marcha, la regla apuntando a la app instalada y `hosts` igual que antes de empezar el bloque.
  - Claude: la app empaquetada arranca oculta y no se abre dos veces, con datos temporales.
  - Los tests instalan, actualizan y desinstalan en una carpeta temporal, sin administrador ni servicio, y comparan las dos limpiezas de `hosts` en cientos de casos.
  - SIN PROBAR, y obligatorio antes de publicar el `.exe`: reiniciar a medio foco, y desinstalar en pleno foco y reinstalar. Corregido después de cerrar el bloque: aquí ponía que el usuario los había hecho, y ha aclarado que no.
  - SIN PROBAR: el corte de luz en pleno foco, y «Apagar» normal con Inicio rápido.
- **Pendiente que puede hacer Claude**: emparejar con QR desde Windows, lo primero del 21. El README de Windows y el aviso de SmartScreen, en el 23.
- **Pendiente que necesita al usuario**: antes de publicar el `.exe`, reiniciar a medio foco, y desinstalar y reinstalar; además, el corte de luz y apagar con Inicio rápido (`PRUEBAS.md`). En su portátil, `scripts/test.sh go`, `kotlin` y `apk`.
- **Revisar en el futuro**:
  - `quitar` y el desinstalador no consta que se hayan ejecutado como administrador en un equipo real.
  - Las reglas para limpiar `hosts` están dos veces, en Go y en el desinstalador: se cambian a la vez.
  - Si quien da la contraseña de administrador es otra cuenta, el desinstalador no encuentra los datos del usuario y no ofrece borrarlos.
  - El arranque al iniciar sesión vale para todos los usuarios del PC.
- **Cambios respecto al plan**:
  - «Una sola copia» era del 21 y se adelantó: con el arranque oculto habría dos equipos con el mismo id.
  - El README de Windows pasa entero al 23; ahora solo dice que está en pruebas y qué falta por probar.
  - Los tests de Kotlin usan su propia carpeta temporal: uno la revisa entera y tropezaba con otros programas.
  - Se cierra sin haber probado todo lo de «Hecho cuando», a petición del usuario.

## 21 Windows: QR y aspecto de Windows 11

**Cerrado después** con el visto bueno del usuario (resumen del principio). Al escribirse: sin cerrar, falta que el usuario la instale y diga si le vale.

- **Hecho**:
  - Emparejar el móvil con un QR que se oculta solo, y otro QR para pasar la cuenta si los demás no contestan.
  - Elegir qué redes se bloquean y cerrar Discord durante el foco, como en Linux.
  - Aspecto de Windows 11 en todas las pantallas, en claro y oscuro, con el coral de acento y el círculo del foco siempre coral.
  - Guía rápida, aviso al cerrar la ventana, pregunta al salir en pleno foco, las tres caras junto al reloj y «Antivagos» en vez de Tomato.
- **Comprobado**:
  - El usuario: emparejar el Pixel con el QR de Windows, y el visto bueno a la muestra del aspecto.
  - Claude: 362 tests de Kotlin, los de Go para Windows, `marca` y el código de Linux compila. Todas las pantallas dibujadas, al 100 % y al 150 %. La app empaquetada abre con datos temporales.
  - SIN PROBAR en la app instalada: los interruptores de las redes, el aviso y la pregunta al salir, el QR de sincronizar, el teclado y las animaciones reducidas. Tampoco Windows 10.
  - SIN COMPROBAR: la parte de Android no se compila aquí, porque falta su plataforma en el SDK. El código común sí.
- **Pendiente que puede hacer Claude**: lo que salga de la prueba del usuario.
- **Pendiente que necesita al usuario**: instalar y probar (`PRUEBAS.md`), y en su portátil `scripts/test.sh go`, `kotlin` y `apk`.
- **Revisar en el futuro**:
  - En claro, algunas pantallas de Tomato usan un coral más oscuro en lo elegido, para que se lea.
  - Con una versión nueva de Tomato, sus botones nuevos hay que importarlos de `Piezas.kt`.
- **Cambios respecto al plan**:
  - Sin Mica: se probó de cinco maneras y solo se veía en la barra de título. Va el fondo liso de Windows 11.
  - `DibujoGuia.kt` pasa de Android al código común, para que Windows use los mismos dibujos.

## 22 Windows: aguantar el día a día

Cerrado sin el usuario delante, por encargo suyo. **Suspender, cambiar de red y reiniciar solo se han simulado: en su equipo está SIN PROBAR** (`PRUEBAS.md`).

- **Hecho**:
  - Al despertar, aunque sean 4 s de siesta, la app vuelve a abrir la red, saluda y se pone al día. Si el foco sigue, vuelve a pedir el bloqueo (`Escritorio.kt`).
  - Si el servicio se cae, se actualiza o se reinicia en pleno foco, la app bloquea otra vez en unos 2 s; antes podía tardar 10 (`Guardia.kt`).
  - Al reiniciar el PC o volver a abrir la app, el foco a medias sigue por donde iría y bloquea. El tiempo apagado no suma en las estadísticas (`AlmacenSesion.kt`). Antes se perdía.
  - Callar la alarma ya no pausa el descanso que acaba de empezar otro equipo, y lo que se pulsa nada más abrir no pisa el foco que se está recuperando (`DesktopTimerHelper.kt`). La alarma tampoco debería seguir sonando si se calla justo al empezar (`MP3Player.kt`), pero eso no tiene test.
  - El cambio de red y el cambio hecho sin red ya funcionaban: solo faltaban sus tests.
- **Comprobado**:
  - El reloj, en este PC y sin suspenderlo: 99,25 h desde el arranque, solo 13,95 h despierto, y `nanoTime` marca 99,25 h. Cuenta el tiempo dormido y no hay que cambiarlo.
  - 385 tests de Kotlin (23 nuevos), los de Go para Windows, `marca` y el código de Linux compila. Los nuevos, repetidos tres veces más, pasan siempre. Con reloj y red falsos demuestran siestas de 4 s a 8 h, cambios de red, una VPN que va y viene, un cambio hecho sin red, mil mensajes rotos y los choques con la alarma.
  - La app del instalador, con datos temporales, un `hosts` de mentira y el servicio de verdad en modo de prueba:
    - Sesión de antes de un reinicio: bloquea a los 2,1 s de abrirla. Si el foco acabó con el PC apagado, no bloquea.
    - App congelada más de 30 s, que es lo más parecido a suspender: el servicio limpia, y al volver bloquea en 0,2 s.
    - Servicio finalizado: bloquea en 0,9 s desde que vuelve. Servicio parado: limpia, y al volver bloquea en 0,5 s.
    - Dos copias con datos distintos, como dos usuarios: la parada no quita el bloqueo de la otra en 25 s. Al cerrar la que está en foco, limpia a los 25 s.
  - Reposo, sin ventana: parada, 0,2 s de CPU por minuto (0,3 % de un núcleo) y 212-215 MB de memoria privada, de los que Windows deja en uso unos 95. Con un foco en marcha, hasta 1,4 s por minuto (2,3 %) y 227-229 MB. Estable en los 6 minutos medidos, y parada gasta como antes del bloque.
  - NO demuestran: una suspensión, una hibernación, un cambio de wifi a cable, ProtonVPN ni un reinicio de verdad; dos cuentas de Windows de verdad; ni horas seguidas en la bandeja, porque lo más largo que se ha medido son unos minutos.
- **Pendiente que puede hacer Claude**: lo que salga de las pruebas del usuario.
- **Pendiente que necesita al usuario**: los seis pasos de Windows marcados «bloque 22» en `PRUEBAS.md`, y el de reiniciar a medio foco, cuyo resultado esperado ha cambiado. En su portátil, `scripts/test.sh kotlin` y `apk`. `foco/pc/` no ha cambiado en este bloque.
- **Revisar en el futuro**:
  - **Riesgo con dos usuarios**: `hosts` es de todo el PC, así que el foco de uno bloquea al otro, también con la sesión en segundo plano. Y cuando el otro acaba su foco, el del primero se queda unos 2 s sin bloqueo.
  - Con una VPN encendida se elige su interfaz, y por ahí no se llega al móvil: queda el QR, solo de PC a móvil.
  - Si se cambia la hora de Windows con la app cerrada, el foco recuperado puede ir adelantado o darse por acabado.
  - Una pausa olvidada sigue en pausa, y bloqueando, tras reiniciar. En el móvil ya era así.
  - Tras un reinicio se pierde hasta un minuto de estadísticas, como en el móvil.
- **Cambios respecto al plan**:
  - Se marca cerrado sin cumplir la parte de «Hecho cuando» que pide probarlo en su equipo.
  - También sigue el foco si se sale con «Salir» y se vuelve a abrir, no solo al reiniciar. Pendiente de su visto bueno; se deshace en una línea de `desktopModules.kt`.
  - No hay capturas nuevas en `build/muestras`: este bloque no cambia ninguna pantalla.

## 24 Windows: el reloj en la barra de tareas

Cerrado sin el usuario delante, por encargo suyo. **Falta su visto bueno al aspecto y que lo use un foco entero** (`PRUEBAS.md`).

- **Hecho**:
  - El icono de Antivagos en la barra se llena con el foco y se pone amarillo en pausa. Al pasar el ratón, etapa y tiempo, con pausar o seguir y saltar (`IconoBarra.kt`).
  - El icono de junto al reloj dice etapa y tiempo (`AppSystemTray.kt`).
  - Un relojito sobre la barra, con la cara, el tiempo y una raya por foco. Apagado de serie: se enciende en Configuración, «Reloj sobre la barra de tareas». Se arrastra, recuerda su sitio, un clic abre la app y sale y se va con la barra (`Relojito.kt`, `Colocacion.kt`, `BarrasWindows.kt`, `VentanaRelojito.kt`).
- **Comprobado**:
  - 403 tests de Kotlin (18 nuevos), los de Go para Windows, `marca` y el código de Linux compila. Demuestran que tiempo y etapas salen del temporizador en todos los modos, que la posición vale con otras pantallas y escalados, y que apagado no hay ventana.
  - Con ventanas de verdad sobre una barra falsa, en las dos pantallas (125 % y 100 %): tamaño y sitio exactos, no quita el foco del teclado, vuelve a ponerse encima si la barra se adelanta, se esconde si algo tapa la barra, y al apagarlo desaparece. El clic y el arrastre se simularon dentro de la app.
  - La app del instalador, con datos temporales, sobre la barra de verdad: sale justo a la izquierda de la bandeja y lejos de los iconos, y no sale con la barra oculta. El título dice «Foco · 19:44 · Antivagos».
  - Una medida de 25 s con la ventana abierta y un foco en marcha: 1,7 s de CPU con el relojito y 1,1 s sin él; 423 y 376 MB de memoria privada. Las dos copias se midieron a la vez: es orientativo.
  - NO demuestran: cómo se ven el icono lleno, el amarillo y los botones, porque solo se sabe que Windows acepta las órdenes y que la app entiende la pulsación. Tampoco juegos ni vídeos, reiniciar el Explorador, los iconos en el centro, Windows 10 ni el ratón de verdad. La fila nueva de Configuración no se ha visto dibujada.
- **Pendiente que puede hacer Claude**: lo que salga de las pruebas del usuario.
- **Pendiente que necesita al usuario**: ver las muestras (`build/muestras/relojito-todas.png`), los cinco pasos «bloque 24» de `PRUEBAS.md` y, en su portátil, `scripts/test.sh kotlin` y `apk`.
- **Revisar en el futuro**:
  - **Lo más dudoso**: su barra se oculta sola. Con el ratón quieto sobre el relojito, Windows podría creer que ya no está en la barra y esconderla.
  - Windows no dice dónde están los widgets ni el reloj de las otras pantallas: se les deja un hueco fijo. En Windows 10 no se sabe dónde acaban los iconos, y con muchos podría tapar alguno.
  - Con la ventana cerrada no hay icono en la barra y, por tanto, no se llena. Minimizada, sí.
- **Cambios respecto al plan**:
  - La muestra no se enseñó antes de programar, porque no había nadie. Viene apagado y se quita sin tocar lo demás.
  - En los descansos el icono no se llena, para no confundirlos con un foco.

## 23 Windows: cierre

**Cerrado después**: el usuario hizo sus pruebas y se publicó (resumen del principio). Lo de abajo es de cuando se escribió.

**Sin cerrar, a propósito.** Lo que podía hacer Claude está hecho y en verde. Faltan las pruebas del usuario en Windows, en su portátil con Linux y en su Pixel: la lista corta y las órdenes están al principio de `PRUEBAS.md`. No se ha publicado ni subido nada.

- **Hecho**:
  - Revisión de lo de Windows desde el bloque 18, con ojos nuevos en el servicio. Tres fallos encontrados y arreglados:
    - **Carpeta plantada (seguridad)**: cualquier programa podía crear `C:\ProgramData\Antivagos` antes de instalar, y el servicio, que corre como SYSTEM, la usaba con lo que llevara dentro. Con un enlace puesto ahí podía hacerle escribir en otro fichero. Ahora la crea ya con sus permisos, y si existe y no es de Administradores la aparta (`permisos.go`).
    - **Servicio colgado**: si `ipconfig` no acababa, nadie podía desbloquear. Ahora se corta a los 5 s (`main.go`).
    - **Emparejamiento perdido**: si otro programa tenía cogido `foco.properties` justo al abrir la app, se tomaba por roto y se escribía encima. Ahora insiste 2 s (`AlmacenEscritorio.kt`).
  - Versión 2.2.0 en los tres sistemas, README, privacidad, créditos, permisos, arquitectura, ficha y pruebas. Los tests del README se pasan también en Windows y miran que nombre los ficheros de la versión actual.
  - `build/Antivagos-2.2.0-setup.exe`, con su SHA-256 al lado, en `.sha256`.
- **Qué puede hacer un programa cualquiera del usuario**, según el código:
  - Pedir al servicio bloquear, desbloquear o cambiar qué servicios de la lista se bloquean. Nunca un dominio, una ruta ni un programa. Lo peor es dejarte sin bloqueo o con esas webs cortadas.
  - Leer el código de emparejamiento: está sin cifrar en la carpeta del usuario, como en Linux.
  - Saturar el servicio con conexiones, o impedir que arranque poniendo un enlace en el lugar de su carpeta antes de instalar. Fastidia, pero no da permisos.
  - No puede escribir en `Archivos de programa\Antivagos` ni entrar en la carpeta del servicio. Mirado en el PC: los permisos de la primera son los de Windows, y la segunda no deja ni listarla.
- **Lista dañada**: ni un JSON roto, ni otra versión, ni un dominio con una línea de más escriben nada en `hosts`. El servicio contesta con un error y a los 30 s quita lo que hubiera.
- **Comprobado**:
  - Los tests desde cero, antes de tocar nada: 403 de Kotlin y 44 de Go para Windows. Al acabar, 404 y 48, más 3 del README, `marca` y el código de Linux, que compila. Ninguno saltado, y de los que ya había no ha cambiado lo que comprueban (solo se ha sacado a una función, `usuario`, un trozo que se repetía).
  - La app del instalador nuevo, con datos temporales y un `hosts` de mentira (`build/simular.py`): recupera un foco de antes de reiniciar y bloquea en 1,7 s; tras matar el servicio, 1,9 s desde que vuelve; con la app congelada, como al suspender, limpia a los 28 s y al volver bloquea en 0,1 s; con la lista dañada, limpia a los 30 s y al arreglarla bloquea en 0,5 s; un foco acabado con el PC apagado no bloquea; otra copia sin foco, como otro usuario, no quita el bloqueo, y al cerrar la del foco limpia a los 25 s. Siempre deja `hosts` igual que estaba.
  - NO demuestran: nada con el servicio instalado de verdad. En concreto, **crear la carpeta con la cuenta del sistema solo se ha probado como usuario normal**: por eso instalar la 2.2.0 encima es el primer paso. Tampoco un reinicio, una suspensión, una desinstalación, dos cuentas ni un Windows 10 de verdad.
  - SIN COMPROBAR: los tests de Go que solo valen en Linux, el `.deb` y el APK de la 2.2.0. Aquí no se pueden pasar.
- **Pendiente que puede hacer Claude**: lo que salga de las pruebas. Antes de publicar el `.exe`, conviene meter en el instalador los textos completos de las licencias MIT, BSD y LGPL de las bibliotecas: ahora lleva la GPL, las de Java y `CREDITS.md`, que las nombra.
- **Pendiente que necesita al usuario**: los diez pasos del principio de `PRUEBAS.md`, el visto bueno al aspecto y al relojito, y decidir si publica.
- **Revisar en el futuro**:
  - Con la lista dañada, la app dice que Windows no deja cambiar `hosts`, que no es la causa. Volver a instalar lo arregla igual.
  - Quien compruebe el SHA-256 con el fichero descargado del mismo sitio sabe que la descarga está entera, no quién la hizo. Eso solo lo da una firma de pago.
  - El README no enseña aún la app de Windows, y `foco/marca/capturas/acerca.png` dice 2.1.0.
- **Cambios respecto al plan**: el bloque queda en [!] y no en [x], por encargo del usuario, porque «Hecho cuando» pide lo del portátil.

## Unión de `linux-instalar` en `dev` (29 de diciembre de 2026)

- **La unión**: un merge normal. El único conflicto era la versión de `main.go`: queda la 2.2.0, la de Windows, en los tres. La rama había relajado `TestLaVersionEsLaDelMovil` para poder tener una 2.1.1 solo en Linux; vuelve a exigir la misma versión entera.
- **Qué trae: instalar Focus Timer desde la ventana de Linux.**
  - Si falta, al abrir sale una pantalla con «Instalar Focus Timer». Solo al pulsar añade Flathub y lo instala con `flatpak … --user`, sin `sudo`. Enseña el progreso y sigue con la guía o la ventana, sin reiniciar.
  - Si falla, dice si es que falta flatpak, no hay internet, no queda sitio u otra cosa, y ofrece «Reintentar». «Ahora no» deja usar el resto, y vuelve a salir la próxima vez. «Cancelar» o cerrar la ventana paran la descarga.
  - Si flatpak se instaló en esta misma sesión, D-Bus no ve Focus Timer: se enlaza su servicio en `$XDG_RUNTIME_DIR/dbus-1/services`, que se borra al salir.
  - El `.deb` recomienda flatpak, y sus guiones no descargan nada (hay un test).
  - Para verla sin desinstalar nada: `scripts/simular-instalar.py [bien|sin-internet|sin-flatpak|sin-sitio|falla]`.
- **Fallos que venían de `dev`, arreglados**:
  - Los tests de Kotlin no compilaban en Linux: `SEGUNDO` estaba dos veces, con el mismo valor.
  - Dos frases de `PRUEBAS.md` usaban «Foco» sin ser la fase, y un test de Go lo prohíbe.
  - **Android**: los `FilledTonalButton` («Cancelar», «Borrar tema»…) habían pasado de 16 a 24 dp de margen a cada lado por el valor por defecto de `Piezas.kt`. Corregido. `PiezasTest` compara cada pieza con la de Material, en tamaño y píxel a píxel.
  - **App de escritorio (Windows)**: al callar la alarma justo al empezar a sonar, el descanso no arrancaba, porque la fase aún se estaba cerrando. Ahora espera (`DesktopTimerHelper.kt`). Hacía fallar a veces a `ChoquesTest`; un test nuevo fuerza ese momento.
  - `SettingsViewModelTest` fallaba a veces: el tema se publicaba antes que sus valores. En la app no pasa, porque todo va en un hilo. Cambiado el orden.
- **El código compartido y Android**: revisado todo lo que cambia desde el bloque 18. Lo de Windows depende de `LocalAspecto`, que en Android es null. `androidApp` no cambia. De lo que Android ejecuta quedan distintos el cierre de la red si se cancela la búsqueda del ordenador (bloque 19) y el orden de arriba.
- **Comprobado**: `scripts/test.sh` `go`, `marca`, `kotlin` (406 tests, ninguno saltado) y `apk`. El servicio de Windows compila desde Linux. El `.deb` 2.2.0 está en `build/`, y su programa dice 2.2.0. La rama ya se había probado con el flatpak real (1.14.10), en una casa temporal.
- **SIN COMPROBAR al escribir esto** (lo que se probó después está en el resumen del principio): el `.deb` y el APK instalados; los botones en un móvil; instalar Focus Timer en un ordenador sin nada de Flathub, donde baja mucho más, o con otra versión de flatpak; `test.sh windows` y un instalador de Windows con estos cambios. `lintian` no está instalado y su test se salta.
