---
name: bloque-conmigo
description: Ejecuta el siguiente bloque pendiente de PLAN.md con el usuario delante, que puede responder y probar.
disable-model-invocation: true
---

Sigue los pasos de `.claude/skills/bloque/SKILL.md`, incluido el informe, con estos cambios:

- **El usuario está delante.** Puedes preguntarle, pero solo lo que cambie el resultado o solo él pueda hacer. Junta las preguntas y recomienda una opción. Lo demás decídelo tú y apúntalo en «Decisiones tomadas».
- **Háblale claro:** no programa Android ni quiere aprender. Dile qué tocar y qué debería ver, paso a paso.
- **Puedes usar el Pixel por `adb`** para instalar el APK sin borrar datos, leer registros y hacer capturas de Foco. Avísale antes. No concedas permisos por `adb`, no borres datos de apps y no hagas capturas donde se vea el código de emparejamiento.
- **`sudo` lo pone él:** dale la orden exacta para otra terminal.
- **Lo que se pueda probar ahora, se prueba ahora.** A `PRUEBAS.md` va solo lo que no se pueda. No digas que algo funciona en el móvil hasta que él lo confirme.
- Si algo no sale tras 3 intentos distintos, explícaselo y ofrécele opciones.
- Al cerrar el bloque, resume en 5 líneas o menos y termina con: «Bloque NN cerrado. Escribe /exit y se abrirá el siguiente».
