# Pruebas a mano

Lo que los tests no pueden ver. Primero la instalación y luego lo que más puede fallar. Si algo no sale como dice, apunta qué paso y qué has visto.
Los pasos 3 a 16 dan por hecho: Focus Timer abierto, las mismas duraciones y avance automático en los dos, y la misma wifi salvo que se diga otra cosa.

## Instalar
- [x] 1. PC: `foco/pc/install.sh --dry-run` y luego `foco/pc/install.sh` → acaba con «Instalado. Código para el móvil: …», y `systemctl --user status foco` y `systemctl status foco-helper` salen activos.
- [ ] 2. Móvil: `scripts/test.sh apk` y `adb install androidApp/build/outputs/apk/foss/debug/androidApp-foss-debug.apk` → aparece «Foco», salen los primeros pasos sin pedir permisos (solo si aún no estaba emparejado ni bloqueaba) y convive con Tomato.
- [x] 3. Móvil: Configuración → «Sincronizar con tu ordenador» → explica la red local, Android pide «dispositivos cercanos» y sale «Ordenador encontrado»; copiar el código que enseña `foco emparejar` en el PC → «Conectado con tu ordenador».
- [ ] 3b. Desemparejar, apagar la wifi del móvil y repetir → «No encuentro tu ordenador» y ofrece el QR. Con la wifi encendida, leer el QR de `foco emparejar` con la cámara → pide confirmar y empareja.

- [ ] 3c. Icono, tras actualizar el móvil y repetir `foco/pc/install.sh` → la «F» con un punto, amarilla sobre azul, sale en el cajón de apps, los iconos temáticos, la notificación, el botón rápido, el widget de historial y «Acerca de»; en el PC, en el aviso «El móvil no contesta». Ningún tomate.
- [ ] 3d. Ventana, tras repetir `foco/pc/install.sh`: abrir «Foco» desde el menú de aplicaciones → sale con el icono de la «F», también en la barra, y dice la fase, si bloquea y si el móvil está conectado. Abrirla otra vez desde el menú → aparece la misma, no otra.
- [ ] 3e. En esa ventana, «Emparejar móvil» → sale el QR y el código no se ve hasta pulsar «Mostrar el código».
- [ ] 3f. Parado, encender YouTube → no pide contraseña, y en el foco siguiente `getent hosts youtube.com` da `0.0.0.0` o `::`. Durante ese foco los servicios encendidos salen atenuados y no se pueden quitar. Repetir `foco/pc/install.sh` después → YouTube sigue encendido.
- [ ] 3g. Cerrar Focus Timer del todo → la ventana dice «Focus Timer está cerrado» y «Abrir» lo abre.
- [ ] 3h. `systemctl stop foco-helper` y empezar un foco → sale «El bloqueo no funciona» con «Reiniciar»; al pulsarlo, GNOME pide la contraseña y en unos 10 s vuelve a bloquear.
- [ ] 3i. Paquete, sin desinstalar lo que haya: `scripts/paquete.sh`, y doble clic en el `.deb` de `build/` → se abre Software, pide la contraseña e instala sin preguntar nada más. Abrir «Foco» → el móvil sigue conectado sin emparejar otra vez, los servicios elegidos son los de antes y no pide activar el bloqueo. `command -v foco` da `/usr/bin/foco`, y `systemctl status foco-helper` y `systemctl --user status foco` salen activos y con `/usr/bin/foco`.
- [ ] 3j. Con el paquete puesto y un foco en marcha, desinstalar «Foco» desde Software → `/etc/hosts` queda sin el bloque de Foco y las redes cargan. Instalarlo otra vez y abrir «Foco» → sigue emparejado.
- [ ] 3k. Con el paquete puesto, `sudo rm /etc/foco/usuario` y `sudo systemctl stop foco-helper`, para verlo como en un equipo nuevo. Abrir «Foco» → «Falta activar el bloqueo» con «Activar». Cancelar la contraseña → no sale ningún error. Repetir y escribirla → pasa a «Sin bloqueo», y en el foco siguiente bloquea.
- [ ] 3l. Al final de todo, `sudo apt purge foco` → no quedan `/etc/foco`, `~/.config/foco` ni `~/.local/state/foco`.

## Pulido del móvil
- [ ] 3m. Primeros pasos: Ajustes → «Repetir los primeros pasos» → salen tres (emparejar, bloquear, avisos), cada permiso se pide solo al tocar su botón, y «Saltar todo» lleva al temporizador, que funciona.
- [ ] 3n. Permiso de VPN (para volver a pedirlo: Ajustes de Android → VPN → Foco → olvidar). Decir que no en la explicación de Foco; repetir y cerrar el aviso de Android; repetir y aceptar → tres textos distintos: «Has dicho que ahora no…», «El aviso de Android se ha cerrado…» y «Permiso concedido. La llave aparecerá cuando empieces un foco».
- [ ] 3ñ. Desemparejar y buscar el ordenador → al encontrarlo salen dos botones iguales, leer el QR y escribir el código. El del QR abre la cámara, y al leer el de `foco emparejar` empareja.
- [ ] 3o. Emparejado, reiniciar el móvil, desbloquearlo y no abrir Foco. Esperar un minuto y empezar un foco en el PC → el móvil lo sigue y bloquea.
- [ ] 3p. Sin emparejar y con el bloqueo encendido, empezar un foco de 25 min, reiniciar y desbloquear sin abrir Foco → vuelve la cuenta atrás, descontado el tiempo apagado, y la llave. Con el foco parado, reiniciar → no sale ninguna notificación de Foco.
- [ ] 3q. Repetir el 3p con un foco de 1 min y el móvil apagado más tiempo → al encender está parado, no suena nada y las estadísticas no suman ese foco.
- [ ] 3r. Durante un foco, mirar bajo el temporizador → dice si bloquea; quitando el permiso de VPN dice qué falta, y al tocarlo abre Ajustes.
- [ ] 3s. Poner el móvil, o solo Foco, en inglés → las pantallas de Foco salen en inglés, sin nada en español ni textos cortados.
- [ ] 3t. `scripts/publicar-apk.sh` sin clave → explica cómo crearla. Crearla con esa orden y repetir → pide la contraseña y deja `build/foco-2.0.1.apk`. Instalarlo con `adb install` → abre, empareja, bloquea y enseña los textos como la de depuración (es la versión reducida, que nunca se ha ejecutado).

## Lo que más puede fallar
- [ ] 4. (El 28-dic, por la wifi: permiso, llave y nombres sin resolver, bien. Falta con las apps abiertas y con datos móviles.) VPN: Ajustes → «Bloquear redes sociales», aceptar y empezar un foco con Instagram y TikTok ya abiertos → dejan de cargar, en la app y en el navegador; también con datos móviles. Apunta cuánto tardan o cuál se escapa.
- [ ] 5. VPN: en ese foco, usar otras webs, WhatsApp y el banco, y pasar de wifi a datos y volver → todo va normal; al pasar al descanso, la llave desaparece y las redes vuelven.
- [ ] 6. Segundo plano: móvil bloqueado 30 min sin tocarlo y empezar un foco en el PC → apunta cuánto tarda; al encender la pantalla está al día en menos de 2 s y ya bloquea.
- [ ] 7. `hosts` y DNS seguro: con un foco en marcha, `getent hosts tiktok.com` da `0.0.0.0` o `::` e Instagram no carga al recargar en tu navegador → si carga, apaga su «DNS seguro» y apunta cuál es.
- [ ] 8. eduroam: los dos en eduroam, empezar un foco en el PC → o el móvil lo sigue, o a los 2 o 3 s sale «El móvil no contesta» con «Mostrar QR».
- [ ] 9. QR: con la wifi del móvil apagada, empezar un foco en el PC, pulsar «Mostrar QR» y leerlo → el móvil empieza con el mismo tiempo (2 s como mucho) y bloquea; al encender la wifi, el aviso del PC se quita solo.

## Sincronización
- [ ] 10. (El 28-dic: empezar, pausar, reanudar y parar, bien en los dos sentidos. Falta saltar, el widget y el botón rápido.) Empezar, pausar, reanudar, saltar y parar, primero en el PC y luego en el móvil → el otro lo hace en menos de 2 s, con la notificación, el widget y el botón rápido al día, y sin avisos de «no contesta».
- [ ] 11. Pausar en el móvil sin wifi y encenderla → el PC se pausa en unos segundos.
- [ ] 12. Con un foco en marcha, suspender el PC 5 min y despertarlo → en unos 10 s los dos marcan el mismo tiempo, el real.
- [ ] 13. Cambiar el PC de red (cable, otra wifi) y volver a la del móvil → en unos 10 s vuelven a seguirse, sin reiniciar nada.
- [ ] 14. Dejar que acabe un foco con la alarma sonando y empezar el descanso en el PC → la alarma calla y las estadísticas del móvil suman ese foco una sola vez.

## Casos raros y final
- [ ] 15. En pleno foco, desconectar la VPN en los ajustes de Android; repetir otro día con otra VPN activa → el temporizador sigue, Ajustes explica qué pasa y Foco no pelea por la VPN.
- [ ] 16. Con un foco en marcha, `systemctl --user stop foco` → a los 30 s `/etc/hosts` queda sin el bloque de Foco. Después, `systemctl --user start foco`.
- [ ] 17. Ajustes → «Acerca de» → sale Foco, y Código, Privacidad y Créditos abren su página (hace falta haber subido la rama a GitHub).
- [ ] 18. (Solo si está instalado con `install.sh`; con el paquete es el 3l.) `foco/pc/uninstall.sh` → `/etc/hosts` queda como antes de instalar y no quedan `/usr/local/bin/foco`, `/etc/foco` ni `~/.config/foco`.
