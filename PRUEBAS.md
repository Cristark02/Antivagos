# Pruebas a mano

## 00 Base
- [ ] `scripts/test.sh apk` y `adb install androidApp/build/outputs/apk/foss/debug/androidApp-foss-debug.apk` → la app aparece como «Foco» y, si tienes Tomato, las dos conviven.

## 02 PC: conexión con Focus Timer
- [ ] Con Focus Timer abierto: `cd foco/pc && FOCO_CODIGO=prueba go run .` y, en la app, empezar, pausar, reanudar, saltar y parar → una línea «Focus Timer: …» por acción, y ninguna más mientras corre.
- [ ] Sin parar `foco`, dejar que acabe una fase (con una duración de 1 min) → no sale ninguna línea.
- [ ] Sin parar `foco`, cerrar Focus Timer del todo, abrirlo y pulsar empezar → vuelve a salir una línea.
