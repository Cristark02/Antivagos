# Pruebas a mano

## 00 Base
- [ ] `scripts/test.sh apk` y `adb install androidApp/build/outputs/apk/foss/debug/androidApp-foss-debug.apk` → la app aparece como «Foco» y, si tienes Tomato, las dos conviven.

## 02 PC: conexión con Focus Timer
- [ ] Con Focus Timer abierto: `cd foco/pc && FOCO_CODIGO=prueba go run .` y, en la app, empezar, pausar, reanudar, saltar y parar → una línea «Focus Timer: …» por acción, y ninguna más de ese tipo mientras corre (sin instalar el ayudante saldrá además «Sin bloqueo: …»).
- [ ] Sin parar `foco`, dejar que acabe una fase (con una duración de 1 min) → no sale ninguna línea.
- [ ] Sin parar `foco`, cerrar Focus Timer del todo, abrirlo y pulsar empezar → vuelve a salir una línea.

## 03 PC: bloqueo e instalador
- [ ] `foco/pc/install.sh --dry-run` y, si convence, `foco/pc/install.sh` → acaba con «Instalado. Código para el móvil: XXXX-XXXX-XXXX-XXXX»; `systemctl status foco-helper` y `systemctl --user status foco` salen activos.
- [ ] Empezar un foco en Focus Timer → en menos de 2 s `getent hosts tiktok.com` da `0.0.0.0` o `::` y `/etc/hosts` tiene el bloque de Foco al final. Pausar lo mantiene; saltar al descanso o parar lo quita.
- [ ] En el navegador de siempre (Flatpak incluido si lo usas), con Instagram ya abierto, empezar un foco y recargar → no carga. Si carga, mira si el navegador usa DNS seguro y apúntalo.
- [ ] Durante un foco, `systemctl --user stop foco` → a los 30 s el bloqueo desaparece. Después, `systemctl --user start foco`.
- [ ] Sin wifi ni cable, reiniciar sesión y empezar un foco → bloquea igual; al volver la red, `journalctl --user -u foco` no muestra reinicios.
- [ ] En `/etc/foco/blocklist.json`, poner `"enabled": true` en Discord y empezar un foco con Discord abierto → se cierra.
- [ ] `foco/pc/uninstall.sh` → `/etc/hosts` queda como antes de instalar y no quedan `/usr/local/bin/foco` ni `/etc/foco`.

## 04 Android: sincronización en el temporizador
Aún no sincroniza (llega en el 05): solo se comprueba que el temporizador sigue como antes.
- [ ] En el móvil, empezar un foco, pausar, reanudar, saltar y reiniciar → se comporta como en Tomato y las estadísticas suman el tiempo hecho.
- [ ] Con un foco pausado, quitar la app de recientes y abrirla otra vez → conserva la fase y el tiempo.
