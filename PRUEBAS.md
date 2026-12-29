# Pruebas a mano

Lo que los tests no pueden ver. Quedan 14 pasos, lo más arriesgado primero. Si algo no sale como dice, apunta qué paso y qué has visto.

Salvo que se diga otra cosa: Focus Timer abierto, las mismas duraciones y avance automático en los dos equipos, y la misma wifi. Si no puedes hacerlos todos, los seis primeros son los que importan.

## Hecho (28 de diciembre de 2026, Pixel 7a con Android 17 y PC)
- [x] Instalar en el PC con `foco/pc/install.sh`.
- [x] Emparejar desde cero: el móvil encuentra el PC por la wifi y, con el código, queda conectado.
- [x] Empezar, pausar, seguir y parar, desde el móvil y desde el PC: el otro lo hace en menos de 2 s, también con el móvil bloqueado.
- [x] Dar el permiso de VPN y empezar un foco: sale la llave, `instagram.com` y `tiktok.com` no resuelven en el móvil y otras webs sí. Al parar, vuelven.
- [x] «Bloquear apps»: TikTok, X e Instagram se tapan al momento y vuelven al parar, y Antivagos se puede usar mientras tanto.
- [x] Un pomodoro con su descanso desde la ventana de Antivagos del PC, sin abrir la de Focus Timer.
- [x] Emparejar leyendo el QR con la cámara, con y sin wifi en el móvil. Sin wifi, el QR de sincronizar pone el móvil al mismo tiempo.

## Pendiente

### Instalar
- [ ] 1. **Paquete en el PC**, sin desinstalar lo que haya. `scripts/paquete.sh` y doble clic en `build/foco_2.0.1_amd64.deb` (si no se abre, `sudo apt install ./build/foco_2.0.1_amd64.deb`) → pide la contraseña e instala sin más preguntas. Abrir «Antivagos» desde el menú → sale con el icono del tomate enfadado, el móvil sigue conectado sin emparejar otra vez y no pide activar el bloqueo. `systemctl status foco-helper` y `systemctl --user status foco` salen activos y con `/usr/bin/foco`.
- [ ] 2. **APK de publicación** (versión reducida, que nunca se ha ejecutado). `scripts/publicar-apk.sh` sin clave → explica cómo crearla. Crearla con esa orden, guardar una copia y repetir → pide la contraseña y deja `build/foco-2.0.1.apk`. Desinstalar la app de pruebas e instalar esta con `adb install` → abre, y sale la guía rápida, de cuatro pasos: qué hace, emparejar, empezar un foco y qué se bloquea. Cada permiso se pide solo al tocar su botón. En el de emparejar, elegir leer el QR → se abre la cámara y, con el QR de «Emparejar móvil» del PC, pide confirmar y empareja.

### Lo que más puede fallar
- [ ] 3. **Webs con datos móviles y apps normales.** Sin wifi, durante un foco, `tiktok.com` e `instagram.com` no cargan en el navegador del móvil. Mientras, otras webs, WhatsApp y el banco van normal, y se puede contestar una llamada. Al pasar al descanso, la llave desaparece y las redes vuelven.
- [ ] 4. **Navegador del PC.** Durante un foco, `getent hosts tiktok.com` da `0.0.0.0` o `::`, e Instagram no carga al recargar. Si carga, apaga el «DNS seguro» del navegador y apunta cuál es.
- [ ] 5. **Reiniciar el móvil.** Emparejado y con el bloqueo encendido, empezar un foco de 25 min, reiniciar, desbloquear y no abrir Antivagos → en un minuto vuelven la cuenta atrás, descontado el tiempo apagado, y la llave. Reiniciar otra vez con todo parado, sin abrir Antivagos, y empezar un foco en el PC → el móvil lo sigue y bloquea. Con un foco de 1 min y el móvil apagado más tiempo → al encender está parado y no suena nada.
- [ ] 6. **Segundo plano.** Móvil bloqueado 30 min sin tocarlo y empezar un foco en el PC → apunta cuánto tarda. Al encender la pantalla está al día en menos de 2 s y ya bloquea.
- [ ] 7. **QR y redes que aíslan.** Con la wifi del móvil apagada, empezar un foco en el PC → a los 2 o 3 s sale «El móvil no contesta» con «Mostrar QR». Leerlo → el móvil empieza con el mismo tiempo (2 s de diferencia como mucho) y bloquea. Si puedes, repetir con los dos en eduroam. Desemparejado y sin wifi, buscar el ordenador → «No encuentro tu ordenador», y ofrece el QR.
- [ ] 8. **Activar y desinstalar en el PC.** `sudo rm /etc/foco/usuario` y `sudo systemctl stop foco-helper`, para verlo como en un equipo nuevo. Abrir «Antivagos» → «Falta activar el bloqueo». Pulsar «Activar» y cancelar la contraseña → no sale ningún error. Escribirla → pasa a «Sin bloqueo». Empezar un foco y desinstalar «Antivagos» desde el centro de software → `/etc/hosts` queda sin el bloque de Antivagos. Instalarlo otra vez → sigue emparejado.

### Lo demás
- [ ] 9. **Sincronización.** Saltar de fase en el PC y en el móvil, y usar el widget y el botón rápido → el otro lo sigue en menos de 2 s. Dejar que acabe un foco con la alarma sonando y empezar el descanso en el PC → la alarma calla y las estadísticas del móvil suman ese foco una sola vez.
- [ ] 10. **Cortes.** Pausar en el móvil sin wifi y encenderla → el PC se pausa en unos segundos. Con un foco en marcha, suspender el PC 5 min y despertarlo, y luego cambiarlo de red y volver → en unos 10 s los dos marcan el mismo tiempo, sin reiniciar nada.
- [ ] 11. **Ventana del PC.** Parado, encender YouTube → no pide contraseña, y en el foco siguiente se bloquea. Durante ese foco no se puede quitar. Cerrar Focus Timer del todo → «Ajustes» lo dice, y «Empezar» lo arranca sin enseñar su ventana. `sudo systemctl stop foco-helper` y empezar un foco → «El bloqueo no funciona»; «Reiniciar» pide la contraseña y en unos 10 s vuelve a bloquear. `systemctl --user stop foco` durante un foco → a los 30 s `/etc/hosts` queda sin el bloque de Antivagos (luego, `systemctl --user start foco`).
- [ ] 12. **Permiso de VPN.** Olvidar Antivagos en los ajustes de VPN de Android. Decir que no en la explicación de Antivagos; repetir y cerrar el aviso de Android; repetir y aceptar → tres textos distintos. En pleno foco, desconectar la VPN, y otro día usar otra VPN → el temporizador sigue, y Antivagos dice que no bloquea, también bajo el temporizador, y no pelea por la VPN.
- [ ] 13. **Aspecto y capturas.** Mirar el tomate enfadado sobre verde en el cajón de apps, los iconos temáticos, la notificación, el botón rápido, el widget de historial y «Acerca de»: todos con el mismo personaje. Poner el móvil en inglés → las pantallas de Antivagos, en inglés y sin cortes. Hacer dos o tres capturas del móvil, sin código de emparejamiento ni datos tuyos, y guardarlas como `1.png`, `2.png`… en `fastlane/metadata/android/es-ES/images/phoneScreenshots/` y en la misma carpeta de `en-US`. Añadirlas en «Qué es» del `README.md` y quitar la frase que dice que faltan.
- [ ] 14. **Al final, con la rama subida a GitHub.** En el móvil, «Acerca de» → Código, Privacidad y Créditos abren su página. En el PC, solo si quieres quitarlo del todo, `sudo apt purge foco` → no quedan `/etc/foco`, `~/.config/foco` ni `~/.local/state/foco`.
