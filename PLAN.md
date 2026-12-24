# Plan

Estados: `[ ]` pendiente, `[~]` a medias, `[x]` cerrado, `[!]` bloqueado (necesita al usuario). Detalle en `foco/docs/bloques/NN.md`.

- [x] 00 Base: compilar Tomato y darle identidad propia
- [x] 01 PC: mensajes y reglas de sincronización
- [x] 02 PC: conexión con Focus Timer
- [x] 03 PC: bloqueo e instalador
- [ ] 04 Android: sincronización en el temporizador
- [ ] 05 Android: red local y permisos
- [ ] 06 Android: bloqueo por DNS
- [ ] 07 QR de respaldo
- [ ] 08 Cierre: revisión y lista de pruebas

## Traspaso
Máximo 15 líneas. Se REESCRIBE al cerrar cada bloque. Solo lo que no se deduce del código.

- Bloques 00 a 03 cerrados: `scripts/test.sh todo` en verde. El SDK está en `~/Android/Sdk` (por `local.properties`, que no va en git).
- La compilación de depuración lleva sufijo: el id instalado es `app.foco.pomodoro.debug`.
- `install.sh` no se ha ejecutado nunca: solo `--dry-run`, `bash -n` y `systemd-analyze verify`. Pasos reales en `PRUEBAS.md`.
- El código de emparejamiento son 16 letras base32 en grupos (`XXXX-XXXX-XXXX-XXXX`) y la clave del HMAC es ese texto tal cual. El 05 y el 07 deben pasar lo tecleado a mayúsculas y con guiones.
- Bloque 04: con `stopped`, el móvil debe ignorar modo y duración (el PC manda 0). Debe conservar también el `rev` (en Go: `Restaurar`, y no contestar a `hello` sin estado propio).
- Bloque 06: la regla de bloqueo en Go es `bloqueo.DebeBloquear`.
- Bloque 07: `PeerVisto()` es false también antes de oír a nadie; el QR se ofrece tras un cambio, pasados los 2 s.
- El PC solo reintenta abrir la red si falla al arrancar; no manda `hello` al cambiar de red ni al despertar. Revisarlo en el 08 si las pruebas fallan ahí.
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
- El bloque de `hosts` va al final: así un corte al escribir no puede dañar lo del usuario.
- El ayudante cierra con SIGTERM los procesos de `linux_proc` del usuario instalado, también los que se abran durante el foco.
- `foco` repite `block` cada 10 s y solo pide `unblock` si antes bloqueó: al arrancar aún no sabe el estado, y los restos caducan a los 30 s. Al cerrarse no desbloquea.
- Con Focus Timer cerrado a media fase, el bloqueo sigue (como una pausa) hasta que se abra o el móvil cambie de fase.
- El `rev` se guarda en `~/.local/state/foco/rev`; tras reiniciar no se contesta a `hello` hasta tener un estado con autor.
- Una lista ya instalada en `/etc/foco/` no se sobrescribe al reinstalar: puede tener cambios del usuario.
