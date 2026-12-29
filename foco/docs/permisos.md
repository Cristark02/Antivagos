# Permisos y privacidad

## Principios
- Cada permiso se pide al usar su función, nunca al abrir la app, y antes sale una pantalla propia que explica para qué es, qué no hace y qué pasa si se rechaza.
- Todos son opcionales: rechazarlos solo desactiva su función. No se insiste; se puede activar después en Ajustes.
- Sin permiso de cámara: el QR es un enlace que se lee con la cámara del móvil.
- Los textos son promesas. Si el código cambia y deja de cumplirlos, se corrige el código.

## Textos
| Permiso | Cuándo | Título | Texto | Si dice que no |
|---|---|---|---|---|
| VPN | Al activar el bloqueo | Para bloquear Instagram y TikTok, Antivagos usa una VPN local | Android te avisará de que una VPN puede supervisar tu tráfico. Antivagos solo mira el nombre de las webs y servicios que se abren (por ejemplo, tiktok.com) para decidir si los bloquea. No ve tus mensajes ni contraseñas, no guarda nada y se apaga al acabar el foco. Mientras esté activa verás una llave en la barra de estado. | Las webs no se bloquean |
| Red local | Al emparejar el PC | Para hablar con tu ordenador | Android lo llama «dispositivos cercanos». Solo sirve para sincronizar el pomodoro por tu wifi. | Sincronizar con QR |
| Notificaciones | Al empezar el primer pomodoro | Para ver la cuenta atrás | También te avisa cuando toca descansar. | Temporizador sin avisos |
| Datos de uso | Después del de la VPN | Para saber si tienes delante una app bloqueada | Android lo llama «acceso a datos de uso». Durante el foco, y con la pantalla encendida, Antivagos mira qué app está abierta para tapar solo las que elijas. No ve lo que haces dentro, y no guarda ni envía qué apps usas. | Las apps no se bloquean |
| Mostrar sobre otras apps | Después del anterior | Para tapar las apps bloqueadas | Android lo llama «mostrar sobre otras apps». Durante el foco, Antivagos pone su pantalla delante de la app que hayas elegido y te lleva al inicio. No lee lo que hay debajo ni sale en ningún otro momento. | Las apps se siguen pudiendo usar |

También se piden en la guía rápida, cada uno al pulsar su botón: los avisos en «Empieza un foco», y los tres del bloqueo, seguidos, en «Qué se bloquea y cómo parar». Se puede saltar y repetir desde Ajustes.

## Permisos que Android no pregunta
Internet, estado de la red y multicast: para hablar con el ordenador emparejado por la red local y, con el bloqueo activo, reenviar las consultas DNS permitidas al DNS de tu red. Antivagos no envía nada más.

Arrancar al encender el móvil: para volver a escuchar al ordenador, solo si está emparejado, y para seguir con un foco a medias y su bloqueo. Sin emparejar y sin foco a medias no hace nada. Funciona después del primer desbloqueo.

## Windows
La app no pide nada: funciona con la cuenta del usuario. Administrador, solo en el instalador y el desinstalador, para:
- El servicio, con la cuenta del sistema. Solo su bloque de `hosts`. Cualquier programa con la sesión abierta puede pedirle `block`, `unblock`, `status` y `service ID on|off`; nunca dominios, rutas ni programas
- Una regla del cortafuegos: entrada UDP 53570, solo `Antivagos.exe`, red privada y subred local
- El arranque al iniciar sesión, si se deja marcado

Quién puede escribir: en `Archivos de programa\Antivagos`, administradores; en `ProgramData\Antivagos`, SYSTEM y administradores (quien tiene la sesión abierta solo pasa y se conecta al socket); en `%APPDATA%\app.foco.pomodoro`, el usuario.

## Reglas para el código
- Qué apps se abren no se escribe en disco, registros ni informes de error: solo está en memoria, durante el foco. Tampoco se registra cuál se ha tapado.
- Los dominios consultados no se escriben en disco, registros ni informes de error, y no salen del móvil salvo la consulta DNS normal.
- Sin analíticas ni bibliotecas de seguimiento.
