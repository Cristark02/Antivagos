# Plan

Estados: `[ ]` pendiente, `[~]` a medias, `[x]` cerrado, `[!]` bloqueado (necesita al usuario). Detalle en `foco/docs/bloques/NN.md`.

- [x] 00 Base: compilar Tomato y darle identidad propia
- [x] 01 PC: mensajes y reglas de sincronización
- [x] 02 PC: conexión con Focus Timer
- [ ] 03 PC: bloqueo e instalador
- [ ] 04 Android: sincronización en el temporizador
- [ ] 05 Android: red local y permisos
- [ ] 06 Android: bloqueo por DNS
- [ ] 07 QR de respaldo
- [ ] 08 Cierre: revisión y lista de pruebas

## Traspaso
Máximo 15 líneas. Se REESCRIBE al cerrar cada bloque. Solo lo que no se deduce del código.

- Bloques 00, 01 y 02 cerrados: `scripts/test.sh todo` en verde. El SDK está en `~/Android/Sdk` (por `local.properties`, que no va en git).
- La compilación de depuración lleva sufijo: el id instalado es `app.foco.pomodoro.debug`.
- `foco/pc/main.go` ya sincroniza, con el código en `FOCO_CODIGO`. El 03 debe leerlo de la configuración que deje el instalador.
- Pendiente para el 03: guardar el último `rev`; `Nodo` aún no permite restaurarlo. Sin eso, tras reiniciar `foco` sin ver al móvil, un cambio nuevo o un QR llevarían un `rev` antiguo y se ignorarían. El `device` ya es estable.
- Bloqueo (03): basta con mirar `Nodo.Estado()`; el nodo sigue contando aunque Focus Timer esté cerrado.
- Bloque 04: con `stopped`, el móvil debe ignorar modo y duración (el PC manda 0).
- Bloque 07: `PeerVisto()` es false también antes de oír a nadie; el QR se ofrece tras un cambio, pasados los 2 s.
- Para probar con el Focus Timer real sin tocar el del usuario hacen falta las cuatro cosas: bus sin servicios activables, `HOME` y `XDG_RUNTIME_DIR` temporales y `GDK_BACKEND=broadway`. Con el `dbus-run-session` normal arrancan portales y llavero sobre `/run/user/1000`.

## Decisiones tomadas
Una línea por decisión, con el motivo.

- Un solo fork (Tomato): ya trae interfaz, servicio, Live Updates, alarmas y botón de ajustes rápidos.
- Focus Timer no se modifica: se controla por D-Bus y se actualiza solo.
- El filtro DNS se escribe propio y pequeño; DNSNet se usa como referencia porque su motor en Rust es demasiado para una lista corta.
- Sin servidor: UDP multicast, y QR si los equipos no se ven.
- Se envía el tiempo transcurrido, no la hora: da igual que los relojes no coincidan.
- Permisos opcionales y explicados en `foco/docs/permisos.md`; sin cámara, porque el QR es un enlace.
- La pausa mantiene el bloqueo: si no, pausar sería la forma de saltárselo.
- Id `app.foco.pomodoro` (nombre visible Foco): neutro y distinto del de Tomato; `namespace` y paquetes no cambian. Se cambia `app_name`, así Ajustes y Acerca de también dicen Foco.
- El `device` de un `state` es el del autor del cambio, no el del que envía: así el desempate da lo mismo en todos.
- Solo el autor repite cada 5 s: con los dos repitiendo, se corregirían el uno al otro.
- El nodo no tiene reloj ni hilos propios (reloj inyectado y `Tick`): las pruebas de plazos no esperan de verdad.
- Focus Timer se adelanta con `Rewind` y un intervalo negativo: no está documentado, pero es la única forma de fijar el tiempo transcurrido. Comprobado con la 1.1.7 real. Redondea a segundos.
- Fin de fase automático: `FinishedTime` y la siguiente empieza a esa misma hora (o se queda esperando actividad). Lo demás cuenta como del usuario, incluida la pausa al bloquear la pantalla o al cerrar la app.
- Una fase sin empezar o acabada sin confirmar se cuenta como `paused`: su tiempo no avanza y mantiene el bloqueo.
- `foco` no arranca Focus Timer si está cerrado: abrir una app que el usuario ha cerrado molesta. Al abrirla, se pone como el estado compartido.
- El `device` del PC es un resumen de `/etc/machine-id`: estable y sin nada que guardar.
