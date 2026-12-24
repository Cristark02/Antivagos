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

## 05 Android: red local y permisos
Hace falta el PC con `install.sh` hecho (paso del 03), Focus Timer abierto y los dos en la misma wifi, con las mismas duraciones y avance automático.
- [ ] Instalar el APK y abrirlo → no pide ningún permiso nuevo al abrir.
- [ ] Ajustes → «Sincronizar con tu ordenador», escribir `abc` → dice que el código tiene 16 caracteres y no lo guarda.
- [ ] Escribir el código en minúsculas y sin guiones → sale «Para hablar con tu ordenador»; «Continuar» → pregunta de Android (Android 17; en versiones anteriores no sale nada). Permitir → en unos 5 s «Conectado con tu ordenador».
- [ ] Repetir desemparejando y eligiendo «No permitir» → la fila dice «Falta el permiso de red local», el temporizador funciona igual y no vuelve a preguntar solo. Tocar la fila del permiso → vuelve a explicar y preguntar, o abre los ajustes de la app si Android ya no pregunta.
- [ ] Primer pomodoro con los avisos sin conceder → sale «Para ver la cuenta atrás» una sola vez; el tiempo corre aunque digas «Ahora no».
- [ ] En el PC: empezar, pausar, reanudar, saltar y parar → el móvil hace lo mismo en menos de 2 s, con la notificación, el widget y el botón rápido al día. Lo mismo del móvil al PC.
- [ ] Emparejado y con todo parado, salir de la app → notificación «Esperando a tu ordenador». Empezar en el PC → el móvil empieza.
- [ ] Móvil con la pantalla apagada 30 min en reposo y empezar en el PC → apuntar cuánto tarda; al encender la pantalla se pone al día en menos de 2 s.
- [ ] Apagar la wifi del móvil, empezar un foco en el PC y encenderla → se pone al día en menos de 5 s.
- [ ] En el PC, una duración de foco distinta (p. ej. 40 min) y empezar → la app y la barra de la notificación muestran 40 min y el progreso va bien, también con barra por intervalos.
- [ ] Con la alarma sonando en el móvil, empezar la fase siguiente en el PC → la alarma se calla y el móvil sigue la fase sin pausarse.
- [ ] Con No molestar activado en el tema: empezar un foco en el PC lo activa y el descanso lo quita.
- [ ] «Desemparejar» → la notificación de espera desaparece y el PC deja de afectar al móvil.
- [ ] Reiniciar el móvil → no escucha hasta abrir la app una vez.

## 06 Android: bloqueo por DNS
Se puede probar sin el PC. Usa focos cortos y, entre prueba y prueba, para el temporizador.
- [ ] Ajustes → «Bloquear redes sociales» → sale «Para bloquear Instagram y TikTok…»; «Continuar» → pregunta de Android. Rechazar → la fila dice «Falta el permiso de VPN» y un foco funciona igual, sin bloquear. Tocar la fila y aceptar → «Se activa solo durante el foco».
- [ ] Empezar un foco → llave en la barra de estado y notificación «Bloqueo activo». Pausar la mantiene; saltar al descanso o reiniciar la quita en unos 2 s.
- [ ] Con wifi, en foco: abrir Instagram y TikTok (cerradas antes) y deslizar → no llega contenido nuevo; puede verse lo ya descargado. Si llega, apuntar qué app: se salta el DNS o le faltan dominios en la lista, y habría que bloquearla aparte.
- [ ] Lo mismo en el navegador con `instagram.com` y `tiktok.com` → no cargan. Si cargan, mirar si el navegador usa «DNS seguro» y apuntarlo.
- [ ] Repetir los dos pasos anteriores con datos móviles, sin wifi → igual.
- [ ] Con Instagram abierto y cargando vídeos, empezar un foco y volver a la app → deja de cargar. Lo mismo con TikTok. Apuntar cuánto tarda.
- [ ] En foco, abrir otra web, WhatsApp, el correo y la app del banco → todo va normal. Apuntar lo que falle.
- [ ] En foco, pasar de wifi a datos y volver → las webs permitidas siguen abriendo en unos segundos y las bloqueadas siguen sin abrir.
- [ ] En foco, Ajustes → el interruptor y la lista de servicios no se pueden tocar. Al acabar, sí.
- [ ] En foco, desconectar la VPN desde los ajustes de Android → el tiempo sigue, Ajustes dice «Se ha desconectado la VPN» y no vuelve sola hasta el foco siguiente.
- [ ] Con otra VPN conectada, empezar un foco → la otra VPN sigue conectada y Ajustes dice «Hay otra VPN activa».
- [ ] Con un DNS privado escrito a mano en Android (p. ej. `dns.google`) → Ajustes avisa «Tienes un DNS privado». Empezar un foco y apuntar si bloquea y si las demás webs abren.
- [ ] Emparejado con el PC y el móvil con la pantalla apagada, empezar un foco en el PC → al encender la pantalla ya bloquea.

## 07 QR de respaldo
Hace falta repetir `foco/pc/install.sh` (añade la ventana) e instalar el APK nuevo.
- [ ] Al acabar, `install.sh` dice «Listo. Para emparejar con la cámara del móvil: foco emparejar». Si dice que falta GTK 4, instalar los paquetes que indica.
- [ ] Móvil sin emparejar: `foco emparejar` en el PC y apuntar con la cámara del móvil → ofrece abrir Foco. **Si la cámara no ofrece nada, apuntarlo: es lo más importante de esta lista** (hay alternativa con un enlace `https`).
- [ ] Al abrirlo sale «¿Emparejar con este ordenador?» con el mismo código que `~/.config/foco/codigo`. «Cancelar» → Ajustes sigue «Sin emparejar». Repetir con «Emparejar» → sale la explicación de la red local.
- [ ] **Con la wifi del móvil apagada**, empezar un foco en Focus Timer → a los 2 o 3 s sale en el PC «El móvil no contesta» con el botón «Mostrar QR».
- [ ] Pulsar «Mostrar QR» → se abre la ventana, delante de las demás, con el dibujo cambiando cada segundo. Escanearlo → el móvil empieza el foco con el mismo tiempo (diferencia de 2 s como mucho) y, si el bloqueo está activado, bloquea.
- [ ] Sin encender la wifi, pausar en el PC y escanear el QR nuevo → el móvil se pausa.
- [ ] Hacer una foto del QR, saltar de fase en el PC, escanear el QR nuevo y después la foto → «Este QR es antiguo» y el móvil no cambia.
- [ ] Tras escanear, girar el móvil, y también cerrar Foco y volver desde recientes → no sale ningún aviso ni cambia el tiempo.
- [ ] Encender la wifi del móvil con el aviso a la vista → en unos segundos el aviso desaparece solo.
- [ ] Con los dos en la misma wifi y la pantalla del móvil encendida, empezar y pausar varias veces → no sale el aviso. Repetir con el móvil en reposo y apuntar si sale.
- [ ] Reiniciar la sesión del PC y repetir «Mostrar QR» → la ventana se abre igual. Si no, mirar `journalctl --user -u foco`.
