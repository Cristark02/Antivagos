# Plan

Estados: `[ ]` pendiente, `[~]` a medias, `[x]` cerrado, `[!]` bloqueado (necesita al usuario). Detalle en `foco/docs/bloques/NN.md`.

- [x] 00 Base: compilar Tomato y darle identidad propia
- [x] 01 PC: mensajes y reglas de sincronización
- [ ] 02 PC: conexión con Focus Timer
- [ ] 03 PC: bloqueo e instalador
- [ ] 04 Android: sincronización en el temporizador
- [ ] 05 Android: red local y permisos
- [ ] 06 Android: bloqueo por DNS
- [ ] 07 QR de respaldo
- [ ] 08 Cierre: revisión y lista de pruebas

## Traspaso
Máximo 15 líneas. Se REESCRIBE al cerrar cada bloque. Solo lo que no se deduce del código.

- Bloques 00 y 01 cerrados: `scripts/test.sh todo` en verde. El SDK está en `~/Android/Sdk` (por `local.properties`, que no va en git).
- La compilación de depuración lleva sufijo: el id instalado es `app.foco.pomodoro.debug`.
- `PRUEBAS.md` ya existe; añade cada bloque en su propia sección (el 01 no tiene pruebas a mano).
- Bloque 02: el estado inicial y los cambios automáticos de fase van por `Nodo.Local`; solo lo que hace el usuario por `Nodo.Cambio`. Hay que distinguirlos al escuchar D-Bus.
- Pendiente para cuando exista el programa (02/03): `foco` debe guardar su `device` y el último `rev`, y `Nodo` aún no permite restaurarlo. Sin eso, tras reiniciar sin ver al móvil, el QR llevaría un `rev` antiguo y se ignoraría.
- Bloque 07: `PeerVisto()` es false también antes de oír a nadie; el QR se ofrece tras un cambio, pasados los 2 s.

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
