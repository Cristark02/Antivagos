<img src="foco/marca/foco.svg" alt="Logo de Foco" width="96" height="96">

# Foco

Un pomodoro para Android que va al paso de tu ordenador y aparta las redes sociales mientras te concentras.

Es un fork de [Tomato](https://github.com/nsh07/Tomato), con su interfaz, estadísticas y widgets. Foco añade:

- **Sincronización** con [Focus Timer](https://github.com/focustimerhq/FocusTimer) de GNOME por la red local, en los dos sentidos, sin servidor ni cuenta.
- **Bloqueo** de Instagram, TikTok, X, Facebook y Reddit (Discord y YouTube, si quieres) durante el foco, en el móvil y en el ordenador.
- **QR de respaldo** para redes que no dejan que los equipos se vean, como eduroam.

[Privacidad](PRIVACY.md) · [Créditos y licencias](CREDITS.md) · [Cómo funciona](foco/docs/arquitectura.md) · [Pruebas a mano](PRUEBAS.md)

> Versión inicial: pasa sus pruebas automáticas, pero aún no se ha probado en un móvil de verdad.

## Instalar

### En el ordenador (Linux con systemd)
Necesitas [Focus Timer](https://flathub.org/apps/io.github.focustimerhq.FocusTimer) y Go 1.21 o posterior (si no es el 1.27, se lo baja él solo). Para la ventana, además, GTK 4 para Python (en Debian y Ubuntu, `sudo apt install python3-gi gir1.2-gtk-4.0 gir1.2-adw-1`).

```sh
foco/pc/install.sh --dry-run   # enseña cada cambio sin hacer nada
foco/pc/install.sh             # como tu usuario; pide sudo cuando hace falta
```

Instala el programa, un servicio de tu usuario y un ayudante con permisos de administrador que edita `/etc/hosts` durante el foco. Abre el puerto UDP 53570 si usas `ufw` o `firewalld`. Al acabar enseña el código para el móvil y deja «Foco» en el menú de aplicaciones. Para actualizar, ejecútalo otra vez.

### En el móvil (Android 8 o posterior)
Todavía no hay APK publicado. Con el SDK de Android y un JDK:

```sh
./gradlew :androidApp:assembleFossDebug
adb install androidApp/build/outputs/apk/foss/debug/androidApp-foss-debug.apk
```

Convive con Tomato: es otra app.

### Emparejar
En el móvil, Ajustes → «Sincronizar con tu ordenador» lo busca por la wifi. Al encontrarlo, copia el código que enseña Foco en el ordenador: «Emparejar móvil» → «Mostrar el código». Si no aparece, lee el QR de esa misma ventana con la cámara del móvil. El bloqueo se activa aparte, en Ajustes → «Bloquear redes sociales».

Usa las mismas duraciones en los dos y activa el avance automático.

## Usar
- Empieza, pausa o salta donde quieras: el otro equipo lo sigue.
- Si el móvil no contesta, el ordenador avisa y ofrece un QR, que también está siempre en la ventana de Foco. ¿No usas el móvil? Apaga ahí «Avisar si el móvil no contesta».
- Qué se bloquea en el ordenador: elígelo en la ventana de Foco. Durante un foco puedes añadir, pero no quitar.
- Si algo falla, la ventana dice qué hacer. Para más detalle: `journalctl --user -u foco` y `journalctl -u foco-helper`.

## Límites
- Solo sincroniza en la misma red o por QR. Una VPN en el ordenador puede impedirlo.
- Un DNS cifrado puesto a mano, un proxy u otra VPN pueden saltarse el bloqueo. En el navegador, apaga el «DNS seguro».
- Tras reiniciar el móvil hay que abrir Foco una vez.

## Desinstalar
`foco/pc/uninstall.sh` quita todo del ordenador, incluidos el código y las líneas de `/etc/hosts` (con `--dry-run`, solo lo enseña). En el móvil, desinstala la app.

## Desarrollo
`scripts/test.sh todo` pasa todas las pruebas. El código propio está en `foco/` y en las carpetas `foco` de `shared` y `androidApp`; lo demás es Tomato, con los cambios mínimos.

## Créditos y licencia
GPL-3.0, como Tomato y Focus Timer. La app es obra de [nsh07](https://github.com/nsh07) y quienes contribuyen a Tomato; aquí se ha modificado desde diciembre de 2026. Todos los proyectos, en [CREDITS.md](CREDITS.md). Foco no está afiliado a ninguno de ellos: los fallos de Foco se cuentan aquí, no allí.
