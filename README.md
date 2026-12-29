<img src="foco/marca/antivagos.svg" alt="Logo de Antivagos" width="96" height="96">

# Antivagos

**In English.** Antivagos keeps a Pomodoro timer in step between an Android phone and a Linux computer, and blocks social media on both while you focus. No server, no account. The Android app is a fork of [Tomato](https://github.com/nsh07/Tomato); on Linux it drives an unmodified [Focus Timer](https://github.com/focustimerhq/FocusTimer). The Android app is in Spanish and English; the Linux window and these pages are in Spanish only. **Notice of non-authorship and liability — read this before evaluating or using this repository.** *No authorship:* I do not present myself as the author of Antivagos’s code, technical architecture or design; I provided the idea, the requirements and the testing. *AI experiment:* what Antivagos adds was generated with Claude Code, a coding agent that worked in a highly automated way. The base of the Android app is neither the AI’s nor mine: it is Tomato, by nsh07 and its contributors; see `CREDITS.md`. *Not a professional sample:* this code does not reflect my experience or technical skills; it is the result of delegating a task to an AI. *No warranty or support:* it is provided “as is”. I do not promise maintenance, or that it is secure, efficient or free of errors. It edits `/etc/hosts` with administrator rights and uses a local VPN on Android: use it at your own risk. To the extent permitted by law, I am not liable for data loss or any other damage. *License:* GPL-3.0, like Tomato. You may use, modify and share it under its terms, which include the absence of warranty.

## Qué es

Un pomodoro que va a la vez en tu móvil Android y en tu ordenador Linux, y que bloquea las redes sociales en los dos mientras te concentras.

<p>
  <img src="foco/marca/capturas/foco.png" alt="Ventana de Antivagos en Linux durante un foco: un anillo con los 18:24 que quedan, cuatro rayas para las etapas, botones de parar, pausar y saltar, redes bloqueadas y móvil conectado" width="260">
  <img src="foco/marca/capturas/foco-oscuro.png" alt="La misma ventana en modo oscuro" width="260">
</p>

La ventana de Linux, en claro y en oscuro, con datos de ejemplo.

<p>
  <img src="foco/marca/capturas/movil-foco.png" alt="Antivagos en el móvil durante un foco: quedan 22:38, el tomate está enfadado y pone «Bloqueando distracciones»" width="200">
  <img src="foco/marca/capturas/movil-tapado.png" alt="Pantalla que tapa TikTok durante el foco: «¿Otra vez TikTok?», el tiempo que queda y un botón para ir al inicio" width="200">
  <img src="foco/marca/capturas/movil-descanso.png" alt="El descanso corto en el móvil: quedan 03:55 y el tomate está tranquilo" width="200">
</p>

El móvil, en un Pixel 7a: el foco, lo que sale al abrir TikTok y el descanso.

<img src="foco/marca/capturas/movil-notificacion.png" alt="Notificaciones de Antivagos: 23 minutos restantes, con botones de pausar, parar y saltar, y otra con las redes bloqueadas" width="320">

### Aviso de no autoría y responsabilidad

Lee esto antes de evaluar o usar este repositorio.

- **No autoría:** no me presento como autor del código, la arquitectura técnica ni el diseño de Antivagos. Yo puse la idea, los requisitos y las pruebas.
- **Experimento con IA:** lo que Antivagos añade se ha generado con Claude Code, un agente de programación que ha trabajado de forma muy automatizada. La base de la app Android no es de la IA ni mía: es Tomato, de nsh07 y sus colaboradores. Ver `CREDITS.md`.
- **No es una muestra profesional:** este código no refleja mi experiencia ni mis habilidades técnicas. Es el resultado de delegar una tarea en una IA.
- **Sin garantía ni soporte:** se ofrece «tal cual». No prometo mantenimiento ni que sea seguro, eficiente o libre de errores. Edita `/etc/hosts` con permisos de administrador y usa una VPN local en Android: úsalo bajo tu responsabilidad. En la medida que permita la ley, no respondo de pérdidas de datos ni de otros daños.
- **Licencia:** GPL-3.0, como Tomato. Puedes usarlo, modificarlo y compartirlo según sus condiciones, que incluyen la ausencia de garantía.

## Por qué existe

Hay muchos pomodoros, pero casi siempre queda una vía para entrar en Instagram o TikTok: si se bloquean en el ordenador, está el móvil, y al revés. Antivagos los bloquea en los dos a la vez, en la app y en el navegador, sin extensiones, sin cuentas y sin servidor. No es infalible: mira sus [límites](#límites-y-privacidad).

## Qué hace

- **Sincroniza**: empieza, pausa, salta o para en un equipo y el otro lo sigue, por tu red local.
- **Bloquea durante el foco**, también en pausa: Instagram, TikTok, X, Facebook y Reddit. Discord y YouTube, si los activas; en el ordenador, el de Discord también cierra su app. En los descansos vuelven.
- **Tapa apps en el móvil**: marcar una red bloquea su web y su app, y puedes añadir cualquier otra app. Al abrirla sale una pantalla con el tiempo que queda.
- **Una sola ventana en Linux**: el temporizador, el bloqueo, el móvil y los ajustes. Focus Timer lleva la cuenta por detrás, sin abrir el suyo.
- **Ofrece un QR** si la red no deja que los equipos se vean: lo lees con la cámara del móvil y se pone al día.
- **Se explica sola**: una guía rápida de cuatro pantallas, igual en los dos, que puedes saltar o repetir.

Cada parte es opcional. Sin ordenador, la app del móvil funciona sola.

## Cómo funciona

```
      ORDENADOR                                       MÓVIL
Focus Timer <--> Antivagos  <--- red local o QR --->  Antivagos
                     |                                    |
           bloquea en /etc/hosts               bloquea con una VPN local
                                               y tapando apps
```

- Cada equipo lleva su propia cuenta. Solo se envían los cambios, firmados con el código que compartes al emparejar.
- En el ordenador, un ayudante con permisos de administrador apunta las webs bloqueadas en `/etc/hosts` y las quita al acabar.
- En el móvil, una VPN que no sale del teléfono mira qué nombre se busca (por ejemplo, `tiktok.com`) y, si está bloqueado, responde que no existe. El resto del tráfico no pasa por ella.
- También en el móvil, y si lo activas, Antivagos mira qué app está delante durante el foco y tapa las que hayas elegido. No usa el servicio de accesibilidad.

Los detalles están en [arquitectura](foco/docs/arquitectura.md).

## De dónde sale

| Proyecto | De quién | Licencia | Qué aporta |
|---|---|---|---|
| [Tomato](https://github.com/nsh07/Tomato) | nsh07 y colaboradores | GPL-3.0 | La base de la app Android: temporizador, interfaz, estadísticas y widgets |
| [Focus Timer](https://github.com/focustimerhq/FocusTimer) | Kamil Prusko y colaboradores | GPL-3.0 | El temporizador en Linux. Se usa sin modificar |
| [DNSNet](https://github.com/t895/DNSNet) | t895 y colaboradores | GPL-3.0 | Referencia para el filtro del móvil |

Antivagos añade la sincronización, el bloqueo en los dos equipos, los QR, la ventana de Linux y su paquete, la guía rápida en los dos y los ajustes propios en el móvil.

Antivagos no está afiliado a estos proyectos ni avalado por ellos. Sus fallos se cuentan aquí, no allí. La lista completa está en [créditos](CREDITS.md).

## Instalar, emparejar y desinstalar

Los ficheros para instalar se publicarán en [Releases](https://github.com/Cristark02/Antivagos/releases). Si aún no hay ninguno, tendrás que [compilarlos](#compilar-y-contribuir).

### En el ordenador
Hace falta un Linux con systemd y paquetes `.deb`, y libadwaita 1.2 o posterior: Debian 12 la trae; Ubuntu 22.04, no.

1. Instala [Focus Timer](https://flathub.org/apps/io.github.focustimerhq.FocusTimer) desde Flathub.
2. Haz doble clic en `foco_2.1.0_amd64.deb` e instálalo.
3. Abre «Antivagos» desde el menú de aplicaciones y pulsa «Activar». Pide la contraseña solo esa vez.

Con terminal, el paso 2 es `sudo apt install ./foco_2.1.0_amd64.deb`.

### En el móvil
Android 8 o posterior.

1. Abre el APK en el móvil e instálalo. Convive con Tomato: es otra app.
2. Sigue la guía rápida: qué hace Antivagos, emparejar, empezar un foco y qué se bloquea. Puedes saltarla y repetirla desde Configuración.

### Emparejar
1. Con los dos en la misma wifi, en el móvil: Configuración → «Sincronizar con tu ordenador».
2. En el ordenador, abre Antivagos y pulsa «Emparejar móvil».
3. Lee el QR con la cámara del móvil, o pulsa «Mostrar el código» y escríbelo en el móvil.

Pon las mismas duraciones en el ordenador (en Antivagos, «Ajustes» → «Cambiar») y en el móvil, y activa en los dos que la fase siguiente empiece sola.

### Desinstalar
- **Ordenador**: desde el centro de software o con `sudo apt remove foco`. Antes quita el bloqueo de `/etc/hosts`. Conserva el emparejamiento; `sudo apt purge foco` lo borra también.
- **Móvil**: como cualquier app.

## Límites y privacidad

**Qué no hace**
- Solo funciona en Linux y Android. No hay versión para Windows, Mac ni iPhone.
- No bloquea lo que no está en su lista, ni a quien quiera saltárselo: un DNS cifrado puesto a mano, un proxy u otra VPN pueden evitar el bloqueo.
- En el ordenador bloquea para un solo usuario: el último que pulse «Activar».
- Android solo permite una VPN a la vez: con otra activa, Antivagos no bloquea en el móvil.
- Los mensajes entre equipos van firmados, pero no cifrados: alguien en tu wifi podría ver en qué fase estás.

**Qué se ha probado**
- En un Pixel 7a con Android 17 y un ordenador, en la misma wifi: emparejar, empezar, pausar, seguir y parar en los dos sentidos, en menos de 2 s, y que `instagram.com` y `tiktok.com` dejan de resolverse en el móvil durante el foco. También que las apps de TikTok, X e Instagram se tapan al momento, con wifi y con datos, y vuelven al parar; el paquete `.deb`, un pomodoro con su descanso desde la ventana de Linux, la guía rápida, emparejar y sincronizar con el QR, también sin wifi, que Instagram no carga en el navegador del ordenador, y que el foco y el bloqueo siguen tras reiniciar el móvil.
- Solo con pruebas automáticas o simuladas: desinstalar el paquete, los cortes de red y la app en inglés.
- Sin comprobar: el bloqueo de webs con datos móviles, todos los navegadores, varias horas en segundo plano, el gasto de batería, otros móviles y otras versiones de Android. La lista está en [pruebas a mano](PRUEBAS.md).

**Permisos**

| Permiso | Para qué |
|---|---|
| Administrador, en el ordenador | Instalar y activar el ayudante que edita `/etc/hosts` |
| VPN, en el móvil | Bloquear durante el foco. No hay ningún servidor detrás |
| Acceso a datos de uso y mostrar sobre otras apps, en el móvil | Saber si tienes delante una app elegida y taparla |
| Red local, en el móvil (Android 17) | Hablar con tu ordenador |
| Notificaciones, en el móvil (Android 13 o posterior) | La cuenta atrás y el aviso de fin de fase |

Los del móvil son opcionales: sin uno, solo se pierde su función. Antivagos no pide la cámara. No hay anuncios ni analíticas, y ni los nombres de las webs ni qué apps abres se guardan. El resto de permisos y qué guarda cada equipo, en [privacidad](PRIVACY.md).

## Problemas frecuentes

- **El móvil no encuentra el ordenador.** Comprueba que están en la misma wifi y que el ordenador no usa una VPN. Hay redes, como las de muchas universidades, que aíslan los equipos: usa el QR de «Emparejar móvil».
- **«El móvil no contesta».** Pulsa «Mostrar QR de sincronización» y léelo con la cámara. Si no usas el móvil, apaga ese aviso en la ventana.
- **Encendiste el cortafuegos después de instalar Antivagos.** Abre el puerto UDP 53570 o vuelve a instalar el paquete.
- **Una red sigue cargando.** Recarga la página. En el ordenador, apaga el «DNS seguro» del navegador. En el móvil, pon el DNS privado de Android en «Automático».
- **«El bloqueo no funciona» en el ordenador.** Pulsa «Reiniciar» en la ventana.
- **Los tiempos no coinciden al cambiar de fase.** Revisa que las duraciones sean las mismas en los dos.
- **Empiezas en el móvil y el ordenador no se mueve.** Focus Timer tiene que estar en marcha, y desde el móvil no se arranca. Pulsa «Empezar» en la ventana de Antivagos del ordenador y él lo pone en marcha por detrás.
- **Sigue fallando.** En el ordenador, mira `journalctl --user -u foco` y `journalctl -u foco-helper`.

## Compilar y contribuir

**Paquete de Linux**: con Go 1.21 o posterior y `dpkg-deb`, `scripts/paquete.sh` lo deja en `build/`.

**App de Android**: con el SDK de Android y un JDK. Esta es la versión de pruebas; `scripts/publicar-apk.sh` crea la de publicación, reducida y firmada con tu clave. `scripts/test.sh apk` compila las dos y comprueba que a la reducida no le falte nada.

```sh
./gradlew :androidApp:assembleFossDebug
adb install androidApp/build/outputs/apk/foss/debug/androidApp-foss-debug.apk
```

**Linux sin paquetes `.deb`**: `foco/pc/install.sh` compila e instala, y `foco/pc/uninstall.sh` lo quita todo. Con `--dry-run` solo enseñan lo que harían. La ventana necesita Python con GTK 4 y libadwaita.

**Contribuir**: lo de Antivagos está en `foco/` y en las carpetas `foco` de `shared` y `androidApp`. El resto es Tomato y se toca lo mínimo, para poder traer sus novedades. Antes de proponer un cambio, añade su prueba y pasa `scripts/test.sh todo`.

## Licencia

[GPL-3.0](LICENSE), como Tomato y Focus Timer. La app de Tomato se ha modificado aquí desde diciembre de 2026.
