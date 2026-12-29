# Pruebas a mano

## Lo que te queda por probar

Lo corto, en orden. Nada de esto está probado de verdad. Si algo no sale como dice, apunta qué paso y qué has visto. Los detalles de cada uno están más abajo.

**En tu PC con Windows**, después del paso 7. El instalador que tienes no lleva los últimos arreglos: baja los cambios, pasa los tests y créalo otra vez. En PowerShell:

```powershell
cd C:\Users\mihai\foco
git pull --ff-only
& "C:\Program Files\Git\bin\bash.exe" scripts/test.sh windows
powershell -ExecutionPolicy RemoteSigned -File scripts\instalador.ps1
```

→ los tests acaban sin ningún `FALLO`. Luego instala `build\Antivagos-2.2.0-setup.exe` encima de la que tienes.

1. **Instalar encima** → acaba sin errores, sigues emparejado y un foco bloquea Instagram.
2. **Reiniciar a medio foco** → el foco sigue solo e Instagram no carga. *Obligatorio antes de publicar.*
3. **Desinstalar a medio foco y volver a instalar** → Instagram vuelve a cargar, y al reinstalar sigues emparejado. *Obligatorio antes de publicar.*
4. **Suspender el PC 5 minutos a medio foco** → al despertar marca lo mismo que el móvil y sigue bloqueando.
5. **Usarla un día**: mirar si te gusta el aspecto, el icono que se llena y el relojito, y si el móvil la sigue al cambiar de wifi a cable.
6. **En un Windows 10**, si consigues uno → instalar, emparejar, un foco y desinstalar.

**En tu portátil con Linux**

7. Sube los cambios. Es público, así que hazlo cuando quieras que se vean:

   ```sh
   cd ~/foco
   git push origin dev
   ```
8. ~~Pasar los tests.~~ Hecho por Claude el 29 de diciembre de 2026 en este portátil: `OK marca`, `OK go`, `OK kotlin` y `OK apk`.
9. Instala el paquete encima. Ya está creado:

   ```sh
   sudo apt install ./build/foco_2.2.0_amd64.deb
   foco version
   ```
   → `foco version` dice 2.2.0, sigues emparejado y un foco bloquea como siempre. Al abrir «Antivagos» no sale la pantalla de instalar Focus Timer, porque ya lo tienes.

**En tu Pixel**, conectado por USB al portátil

10. Mira qué versión llevas:

    ```sh
    adb shell pm list packages | grep app.foco
    ```
    Si sale `app.foco.pomodoro` sin `.debug`, es la firmada (pon la ruta de tu clave):

    ```sh
    scripts/publicar-apk.sh RUTA_DE_TU_CLAVE
    adb install -r build/foco-2.2.0.apk
    ```
    Si sale `app.foco.pomodoro.debug`, es la de pruebas:

    ```sh
    adb install -r androidApp/build/outputs/apk/foss/debug/androidApp-foss-debug.apk
    ```
    → dice `Success`, sigues emparejado y un foco se sigue en los dos. Si da un error, **no desinstales la que tienes**: perderías el emparejamiento y las estadísticas.

Cuando estén los pasos 1 a 4 y 7 a 10, el bloque 23 se puede cerrar.

## Los detalles

Los pasos con número del final son del móvil y de Linux, lo más arriesgado primero.

Salvo que se diga otra cosa: Focus Timer abierto, las mismas duraciones y avance automático en los dos equipos, y la misma wifi. Si no puedes hacerlos todos, los tres primeros son los que importan.

## Hecho (28 de diciembre de 2026, Pixel 7a con Android 17 y PC)
- [x] Instalar en el PC con `foco/pc/install.sh`.
- [x] Emparejar desde cero: el móvil encuentra el PC por la wifi y, con el código, queda conectado.
- [x] Empezar, pausar, seguir y parar, desde el móvil y desde el PC: el otro lo hace en menos de 2 s, también con el móvil bloqueado.
- [x] Dar el permiso de VPN y empezar un foco: sale la llave, `instagram.com` y `tiktok.com` no resuelven en el móvil y otras webs sí. Al parar, vuelven.
- [x] Bloqueo por app: TikTok, X e Instagram se tapan al momento y vuelven al parar, y Antivagos se puede usar mientras tanto.
- [x] Un pomodoro con su descanso desde la ventana de Antivagos del PC, sin abrir la de Focus Timer.
- [x] Emparejar leyendo el QR con la cámara, con y sin wifi en el móvil. Sin wifi, el QR de sincronizar pone el móvil al mismo tiempo.
- [x] Antivagos en el Pixel (29 de diciembre): el tomate nuevo en la notificación, sus tres caras, TikTok tapado con su frase y una sola sección «Bloquear distracciones». El logo antiguo que seguía saliendo en la notificación se fue al reiniciar.
- [x] El paquete `.deb` 2.0.1 instalado y en uso, y la guía rápida en los dos equipos (abierta desde los ajustes).
- [x] Versión 2.1.0 (29 de diciembre): el `.deb` se actualiza sin emparejar otra vez e Instagram no carga en el navegador del PC durante el foco.
- [x] Reiniciar el móvil a medio foco, sin abrir Antivagos: vuelven solas la cuenta atrás y la llave, TikTok se tapa y las estadísticas no suman el tiempo apagado.
- [x] Versión reducida 2.1.0 (29 de diciembre), firmada con la clave de depuración: abre, guía, emparejar, sincronizar en los dos sentidos, VPN, TikTok tapado, estadísticas y widgets, sin fallos en el registro del móvil.
- [x] APK 2.1.0 firmado con la clave del usuario: instalado y en uso en el Pixel, y en otro móvil reiniciado a medio foco (lo cuenta el usuario, sin decir el modelo).

## Windows (29 de diciembre de 2026, Windows 11 y Pixel)
- [x] Servicio instalado, app con el código de siempre, y los dos equipos se siguen. Instagram no carga en el foco y vuelve al parar. Sin avisos de Defender.
- [x] Finalizar solo la app en pleno foco: `hosts`, limpio a los 24 s. Finalizar también el servicio: Windows lo reinicia y limpia a los 5 s.
- [ ] **Actualizar a la 2.2.0 (bloque 23, SIN PROBAR).** Doble clic en `build/Antivagos-2.2.0-setup.exe` con la 2.1.0 puesta → sin errores, con tu código y estadísticas de siempre, y «Acerca de» dice 2.2.0. Empezar un foco → Instagram no carga, y al parar vuelve. Importa porque el servicio crea ahora su carpeta de otra forma, y con la cuenta del sistema no se ha podido probar.
- [ ] **Aspecto y uso en Windows (bloque 21).** Con el instalador nuevo: temporizador, Configuración y Estadísticas en claro y oscuro → parecen de Windows. Quitar y poner una red en «Bloquear distracciones» → se queda puesto. Cerrar la ventana → avisa una vez de que sigue junto al reloj. Durante un foco, «Salir» desde ese icono → pregunta antes.
- [ ] **QR si no contestan.** Con el móvil sin wifi, empezar un foco en Windows → a los pocos segundos sale «Tus otros equipos no contestan». Con «Mostrar» y la cámara del móvil, el móvil se pone en foco.
- [ ] **Teclado y Windows 10.** Moverse con el tabulador → se ve un borde en lo elegido. En un Windows 10, la app se lee bien.
- [ ] **DNS cifrado en Windows.** Con un foco en marcha, Firefox con «DNS sobre HTTPS» en «Protección máxima», y Edge y Chrome con «DNS seguro» y un proveedor elegido → `instagram.com` no carga. Si carga, apuntar en cuál. Dejar los ajustes como estaban.
- [x] **Instalador** (16:49, encima del servicio del bloque 19; el usuario lo buscó, lo ancló y sincronizó un foco). Doble clic en el instalador 2.1.0, marcando el escritorio → acaba sin errores, abre la app con tu código y ajustes de siempre, sale al buscar «Antivagos» y se puede anclar a la barra. Con ella en la bandeja, abrirla desde el menú Inicio → enseña la ventana, sin un segundo tomate junto al reloj.
- [ ] **Reinicio a medio foco (sin probar; obligatorio antes de publicar el `.exe`).** Empezar un foco, comprobar que Instagram no carga y reiniciar → al entrar, el tomate está junto al reloj sin ventana, el foco sigue por donde iría e Instagram no carga. Si el foco acabó con el PC apagado, está parado e Instagram carga en un minuto. En Estadísticas no suma el rato apagado. (Cambiado en el 22: antes el foco se perdía.)
- [ ] **Suspender en pleno foco (bloque 22, SIN PROBAR).** Con el foco también en el móvil, suspender el PC 5 min y despertarlo → en unos 10 s los dos marcan el mismo tiempo e Instagram sigue sin cargar (puede cargar un instante al despertar). Repetir pausando en el móvil mientras el PC duerme → al despertar, el PC queda en pausa. Si puedes, una vez hibernando.
- [ ] **Cambiar de red (bloque 22, SIN PROBAR).** Con un foco en marcha, pasar de cable a wifi y volver → a los 5 o 10 s, pausar en uno pausa en el otro. Quitar la red, pausar en el PC y volver a ponerla → el móvil se pausa en unos 10 s.
- [ ] **ProtonVPN (bloque 22, SIN PROBAR).** Encenderla en pleno foco → el bloqueo sigue; puede dejar de sincronizar y salir «Tus otros equipos no contestan». Apagarla → en unos 10 s vuelve a sincronizar sin tocar nada.
- [ ] **Una tarde en la bandeja (bloque 22, SIN PROBAR).** Dejarla abierta y sin ventana varias horas → en el Administrador de tareas, casi siempre 0 % de CPU. Apuntar la memoria al empezar y al acabar: no debería crecer sin parar.
- [ ] **Salir y volver (bloque 22, SIN PROBAR).** En pleno foco, «Salir» desde el icono y abrir Antivagos un minuto después → la cuenta va un minuto más adelante y bloquea. En Estadísticas, ese minuto no suma.
- [ ] **Dos usuarios de Windows (bloque 22, SIN PROBAR; solo si hay otra cuenta).** Empezar un foco en tu cuenta y «Cambiar de usuario» → en la otra tampoco carga Instagram, porque el bloqueo es de todo el PC. Cerrar tu sesión → en menos de un minuto carga.
- [ ] **Icono de la barra (bloque 24, SIN PROBAR).** Con la ventana de Antivagos abierta o minimizada, empezar un foco → su icono se va llenando. Pausar → amarillo. Pasar el ratón por encima → etapa y tiempo, con pausar o seguir y saltar, y los dos funcionan. En el descanso no se llena. Pasar por el tomate de junto al reloj → etapa y tiempo.
- [ ] **Relojito (bloque 24, SIN PROBAR; falta tu visto bueno).** Las muestras están en `build/muestras/relojito-todas.png`. Configuración → «Reloj sobre la barra de tareas» → sale junto a la bandeja, con la cara, el tiempo y una raya por foco. Tu barra se oculta sola: el relojito sale y se va con ella, con un cuarto de segundo de retraso. **Lo que más puede fallar**: dejar el ratón quieto encima → la barra no debería esconderse. Un clic abre Antivagos. Escribiendo en otro programa, sigues escribiendo ahí. No sale en Alt+Tab.
- [ ] **Mover el relojito (bloque 24, SIN PROBAR).** Arrastrarlo por la barra → no se pone sobre los iconos ni sobre el reloj de Windows. Con las dos barras a la vista, pasarlo a la otra pantalla → se queda, con buen tamaño. Cerrar Antivagos y abrirlo → sigue donde lo dejaste. Desconectar esa pantalla → pasa a la principal.
- [ ] **Relojito y pantalla completa (bloque 24, SIN PROBAR).** Un vídeo con F11 y un juego → no se ve encima. Al salir, vuelve con la barra. En el Administrador de tareas, reiniciar «Explorador de Windows» → vuelve solo, y el icono sigue llenándose. Repetir con la barra siempre visible, si algún día la pones así, y con los iconos en el centro.
- [ ] **Un foco entero con el relojito (bloque 24, SIN PROBAR).** Usarlo un foco completo → no estorba. Si estorba, apuntar en qué.
- [ ] **Corte de luz (sin probar).** Con todo guardado, foco en marcha y el botón de apagado 10 s → al volver, igual que «Reinicio a medio foco».
- [ ] **Apagar con Inicio rápido (sin probar).** Empezar un foco y «Apagar» normal → 30 s después de entrar, igual que «Reinicio a medio foco».
- [ ] **Desinstalar en pleno foco y reinstalar (sin probar; obligatorio antes de publicar el `.exe`).** Configuración → Aplicaciones → Antivagos → Desinstalar, y «No» a borrar los datos → Instagram carga en un minuto, y no quedan el acceso del menú Inicio, el servicio, la regla ni la carpeta. Instalar otra vez → sigue emparejado.

## Pendiente en el portátil con Linux
- [x] `scripts/test.sh` `go`, `kotlin`, `apk` y `marca`, y crear el `.deb` 2.2.0 (Claude, 29 de diciembre de 2026, tras unir `linux-instalar`). Son tests: no demuestran nada de la app instalada.
- [ ] Instalar el `.deb` y el APK de la 2.2.0 encima (SIN PROBAR): los pasos 9 y 10 del principio.
- [ ] **Botones del móvil (SIN PROBAR).** Con el APK 2.2.0, mirar los ajustes, borrar un tema y crear otro → los botones se ven como en la 2.1.0.
- [ ] **Instalar Focus Timer desde la ventana (SIN PROBAR en un ordenador sin nada de Flathub).** En un Linux sin Focus Timer, instalar el `.deb` y abrir «Antivagos» → sale «Falta Focus Timer». Pulsar «Instalar Focus Timer» → se ve el progreso, puede bajar varios cientos de MB, y al acabar sigue con la guía. Empezar un foco → la cuenta arranca sin cerrar la sesión. Repetir sin internet → lo dice y deja reintentar. Para verla sin desinstalar nada: `scripts/simular-instalar.py`.

## Pendiente

### Lo que más puede fallar
- [ ] 1. **Webs con datos móviles y apps normales.** Sin wifi, durante un foco, `tiktok.com` e `instagram.com` no cargan en el navegador del móvil. Mientras, otras webs, WhatsApp y el banco van normal, y se puede contestar una llamada. Al pasar al descanso, la llave desaparece y las redes vuelven.
- [ ] 2. **Segundo plano.** Móvil bloqueado 30 min sin tocarlo y empezar un foco en el PC → apunta cuánto tarda. Al encender la pantalla está al día en menos de 2 s y ya bloquea.
- [ ] 3. **Reiniciar el móvil con todo parado.** Sin abrir Antivagos después, empezar un foco en el PC → el móvil lo sigue y bloquea. Con un foco de 1 min y el móvil apagado más tiempo → al encender está parado y no suena nada.

### Lo demás
- [ ] 4. **QR y redes que aíslan.** Con la wifi del móvil apagada, empezar un foco en el PC → a los 2 o 3 s sale «El móvil no contesta» con «Mostrar QR». Si puedes, con los dos en eduroam, leerlo → el móvil empieza con el mismo tiempo y bloquea. Desemparejado y sin wifi, buscar el ordenador → «No encuentro tu ordenador», y ofrece el QR.
- [ ] 5. **Activar y desinstalar en el PC.** `sudo rm /etc/foco/usuario` y `sudo systemctl stop foco-helper`, para verlo como en un equipo nuevo. Abrir «Antivagos» → «Falta activar el bloqueo». Pulsar «Activar» y cancelar la contraseña → no sale ningún error. Escribirla → pasa a «Sin bloqueo». Empezar un foco y desinstalar «Antivagos» desde el centro de software → `/etc/hosts` queda sin el bloque de Antivagos. Instalarlo otra vez → sigue emparejado.
- [ ] 6. **Sincronización y cortes.** Saltar de fase en el PC y en el móvil, y usar el widget y el botón rápido → el otro lo sigue en menos de 2 s. Dejar que acabe un foco con la alarma sonando y empezar el descanso en el PC → la alarma calla y las estadísticas del móvil suman ese foco una sola vez. Pausar en el móvil sin wifi y encenderla → el PC se pausa en unos segundos. Con un foco en marcha, suspender el PC 5 min y despertarlo, y luego cambiarlo de red y volver → en unos 10 s los dos marcan el mismo tiempo, sin reiniciar nada.
- [ ] 7. **Ventana del PC.** Parado, encender YouTube → no pide contraseña, y en el foco siguiente se bloquea. Durante ese foco no se puede quitar. Cerrar Focus Timer del todo → «Ajustes» lo dice, y «Empezar» lo arranca sin enseñar su ventana. `sudo systemctl stop foco-helper` y empezar un foco → «El bloqueo no funciona»; «Reiniciar» pide la contraseña y en unos 10 s vuelve a bloquear. `systemctl --user stop foco` durante un foco → a los 30 s `/etc/hosts` queda sin el bloque de Antivagos (luego, `systemctl --user start foco`).
- [ ] 8. **Permiso de VPN.** Olvidar Antivagos en los ajustes de VPN de Android. Decir que no en la explicación de Antivagos; repetir y cerrar el aviso de Android; repetir y aceptar → tres textos distintos. En pleno foco, desconectar la VPN, y otro día usar otra VPN → el temporizador sigue, y Antivagos dice que no bloquea, también bajo el temporizador, y no pelea por la VPN.
- [ ] 9. **Aspecto y GitHub.** Mirar el tomate enfadado sobre verde en los iconos temáticos, el botón rápido, el widget de historial y «Acerca de»: todos con el mismo personaje. Poner el móvil en inglés → las pantallas de Antivagos, en inglés y sin cortes. Con la rama subida, en el móvil, «Acerca de» → Código, Privacidad y Créditos abren su página. En el PC, solo si quieres quitarlo del todo, `sudo apt purge foco` → no quedan `/etc/foco`, `~/.config/foco` ni `~/.local/state/foco`.
