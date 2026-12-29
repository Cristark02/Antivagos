# Privacidad

Antivagos no tiene servidor, cuentas, anuncios, analíticas ni informes de error. Nadie recibe tus datos: ni quien lo mantiene ni terceros.

## Qué ve
- **El temporizador**: fase, estado y tiempo. El móvil y el ordenador se lo cuentan por tu red local.
- **Los nombres de las webs y servicios que se abren en el móvil** (por ejemplo, `tiktok.com`), solo si activas el bloqueo y solo durante el foco.
- **Qué app del móvil está abierta**, solo si activas «Bloquear distracciones» y le das acceso a los datos de uso, durante el foco (también en pausa) y con la pantalla encendida. Al empezar repasa las últimas 24 horas de avisos de uso de Android, para saber cuál estaba ya abierta. Solo lo tiene en memoria: no lo guarda, no lo registra y no lo envía.
- **Qué programas están abiertos en Windows**, solo durante el foco y solo si has elegido bloquear un servicio que también tiene programa (hoy, Discord), para cerrarlo. Compara los nombres en memoria: no los guarda, no los registra y no los envía.
- **La lista de apps instaladas**, solo al elegir qué apps bloquear.

## Qué no ve
- El contenido de lo que visitas, tus mensajes ni tus contraseñas: por la VPN del móvil solo pasan consultas DNS, y de las apps solo sabe cuál está abierta, no lo que haces dentro.
- Qué webs abres en el ordenador: allí solo se cambia el fichero `hosts` (en Linux, `/etc/hosts`).

## Qué sale de tus equipos
- **Por la red local**, mensajes con el estado del temporizador y un identificador del equipo (`movil-` o `pc-` y unas letras y números). Van firmados con tu código, así que nadie sin él puede falsificarlos, pero **no van cifrados**: alguien en la misma wifi podría leerlos. Al emparejar, el móvil pregunta sin firmar si hay algún ordenador con Antivagos, y este contesta solo que sí: quien esté en tu wifi puede saber que lo usas, pero no el código.
- **Consultas DNS del móvil durante el foco**: las permitidas se reenvían sin cambios al DNS de tu red, el mismo que ya usa Android, pero **sin cifrar**, aunque Android las cifrase con el DNS privado en «Automático». Las bloqueadas no salen del móvil.

## Qué guarda
- **Móvil**: el código de emparejamiento, un identificador al azar, el número del último cambio, si ya se explicaron los avisos, si ya has visto la guía rápida, qué webs y apps has elegido bloquear y la sesión en marcha, para seguir con ella tras reiniciar. No entra en las copias de seguridad. Las estadísticas y ajustes del temporizador sí pueden entrar en la copia de Android, si la tienes activada.
- **Linux**: el código (`~/.config/foco/codigo`, solo legible por ti), el número del último cambio (`~/.local/state/foco/rev`) y, si lo pides, que no se avise más (`~/.config/foco/sin-aviso`), y que ya has visto la guía rápida (`~/.config/foco/guia-vista`). En `/etc/foco/`, que pueden leer los demás usuarios del equipo: a qué usuario atiende el bloqueo, la lista y qué servicios has elegido. El registro del sistema (`journalctl`) anota los cambios de fase y los errores.
- **Windows**, en `%APPDATA%\app.foco.pomodoro`, dentro de tu cuenta: el código de emparejamiento, un identificador al azar, el número del último cambio, si ya has visto la guía y los avisos, dónde está el relojito, el foco a medias, para seguir tras reiniciar, y tus ajustes y estadísticas. El código está sin cifrar: puede leerlo cualquier programa que ejecutes con tu cuenta, y los administradores. En `Archivos de programa\Antivagos`, que pueden leer las demás cuentas: la lista y qué servicios has elegido. En `C:\ProgramData\Antivagos`, que solo lee un administrador: el registro del servicio, con sus arranques, paradas y errores.
- Los nombres de las webs, y qué apps abres, no se guardan ni se registran.

Al desinstalar la app se borra lo del móvil. En Windows, el desinstalador borra lo del servicio y lo elegido, y te pregunta si quieres borrar también tus datos. En Linux, quitar el paquete `.deb` conserva el código, el número y lo de `/etc/foco/`, por si vuelves a instalarlo; `sudo apt purge foco` los borra, y `uninstall.sh` también. El registro del sistema caduca solo.

## Permisos de Android
Los que Android pregunta son opcionales: sin ellos solo se pierde su función.

| Permiso | Para qué |
|---|---|
| VPN (Android lo pregunta) | Bloquear durante el foco. Es local: no hay servidor al otro lado |
| Acceso a datos de uso (en ajustes de Android) | Saber si tienes delante una app que has elegido bloquear |
| Mostrar sobre otras apps (en ajustes de Android) | Taparla con la pantalla de Antivagos y llevarte al inicio |
| Red local (Android 17 lo pregunta) | Hablar con tu ordenador |
| Notificaciones (Android 13 o posterior lo pregunta) | Ver la cuenta atrás y el aviso de fin de fase |
| Acceso a No molestar (en ajustes de Android) | Activarlo durante el foco, si lo eliges |
| Internet, estado de la red y multicast | La red local y reenviar el DNS. Android no tiene un permiso de «solo red local» sin el de internet |
| Alarmas exactas | Avisar a la hora justa |
| Servicio en primer plano (tres permisos) | Que el temporizador y el bloqueo sigan con la app cerrada |
| Notificación destacada y vibración | La cuenta atrás en la barra de estado y vibrar al acabar |
| Arrancar al encender el móvil | Volver a escuchar a tu ordenador, solo si está emparejado, y seguir con el foco y el bloqueo que quedaran a medias. También lo usan los widgets |
| Mantener despierto | Lo añade la biblioteca de widgets de Android para actualizarlos |

Antivagos no pide la cámara: el QR lo lee la cámara de tu móvil.

## En Linux
Un ayudante con permisos de administrador edita `/etc/hosts` y cierra las apps que hayas puesto en la lista. Solo acepta «bloquear», «desbloquear», «estado» y activar o quitar un servicio de su lista, y solo de tu usuario. No usa la red.

La ventana solo se conecta a internet si falta Focus Timer y pulsas «Instalar Focus Timer»: entonces Flatpak lo descarga de Flathub, y Flathub ve esa descarga como la de cualquier otra aplicación.

## En Windows
El instalador pide permiso de administrador para poner un servicio y una regla del cortafuegos. La app funciona sin él.

- **El servicio** corre con la cuenta del sistema, porque `hosts` solo lo cambia un administrador. Solo toca su bloque de ese fichero y no usa la red. Acepta «bloquear», «desbloquear», «estado» y activar o quitar un servicio de su lista, de cualquier programa que se ejecute con una sesión abierta en el PC.
- **La regla** deja entrar por el puerto UDP 53570 solo a Antivagos, solo en redes privadas y solo desde tu red local. El cortafuegos y el antivirus se quedan como estaban.
- **Las capturas**: mientras se ve el código o un QR, la ventana no sale en capturas de pantalla ni al compartirla.

La app no busca actualizaciones ni se conecta a internet. Los enlaces de «Acerca de» se abren en tu navegador, solo si los pulsas.
