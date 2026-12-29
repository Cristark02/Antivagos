# Foco

Fork de Tomato (pomodoro Android, Material 3 Expressive) que se sincroniza por red local con Focus Timer (pomodoro de GNOME) y bloquea redes sociales en ambos durante el foco.

## Estructura
- Raíz: código de Tomato. Cambios mínimos, para poder traer novedades del original.
- `shared/src/commonMain/kotlin/org/nsh07/pomodoro/foco/` lógica de sincronización y DNS en Kotlin; tests en `shared/src/jvmTest/.../foco/`
- `androidApp/.../foco/` red, VPN y enlaces QR
- `foco/pc/` programa Go para Linux: habla con Focus Timer por D-Bus, sincroniza y bloquea
- `foco/vectors/*.json`, `foco/blocklist.json` casos y lista compartidos por Go y Kotlin
- `foco/marca/` logo maestro y `generar.py`, que crea todos los iconos: no los edites a mano
- `foco/docs/` arquitectura y bloques

## Cómo trabajar
- `/bloque` ejecuta un bloque de `PLAN.md`. Uno por sesión.
- Lee solo `PLAN.md`, el bloque activo y lo que cite. No explores todo Tomato: busca lo que necesites.
- TDD por sección: escribe sus tests, comprueba que fallan, implementa y haz un commit.
- No cambies un test existente para que pase, ni de Tomato ni nuestro.
- Tests: `scripts/test.sh go|kotlin|apk|marca|todo`, y `windows` en Windows (solo imprime fallos).
- Ante la duda, la opción más simple. Apunta la decisión en `PLAN.md`.

## Reglas duras
- Nunca uses `sudo` ni toques `/etc`. Lo que necesite root va en `foco/pc/install.sh`, que ejecuta el usuario.
- En Windows, nada como administrador ni tocar el `hosts` real, tampoco para probar: dale la orden exacta al usuario y que la ejecute él.
- Los tests usan ficheros temporales y un bus D-Bus privado (`dbus-run-session`), nunca los reales.
- No hagas `push`, ni abras issues, discusiones o PR.
- Código copiado de otro proyecto: conserva su cabecera de licencia y apúntalo en `CREDITS.md`. Solo licencias compatibles con GPL-3.0.
- Ante una API reciente de Android, consulta developer.android.com en vez de suponer.
