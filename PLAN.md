# Plan

Estados: `[ ]` pendiente, `[~]` a medias, `[x]` cerrado, `[!]` bloqueado (necesita al usuario). Detalle en `foco/docs/bloques/NN.md`.

- [x] 00 Base: compilar Tomato y darle identidad propia
- [~] 01 PC: mensajes y reglas de sincronización
- [ ] 02 PC: conexión con Focus Timer
- [ ] 03 PC: bloqueo e instalador
- [ ] 04 Android: sincronización en el temporizador
- [ ] 05 Android: red local y permisos
- [ ] 06 Android: bloqueo por DNS
- [ ] 07 QR de respaldo
- [ ] 08 Cierre: revisión y lista de pruebas

## Traspaso
Máximo 15 líneas. Se REESCRIBE al cerrar cada bloque. Solo lo que no se deduce del código.

- Bloque 00 cerrado: `scripts/test.sh todo` en verde. El SDK está en `~/Android/Sdk` (por `local.properties`, que no va en git).
- La compilación de depuración lleva sufijo: el id instalado es `app.foco.pomodoro.debug`.
- `PRUEBAS.md` ya existe; añade cada bloque en su propia sección.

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
