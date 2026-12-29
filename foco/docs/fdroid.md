# Enviar Antivagos a F-Droid

No se ha enviado nada. Esto es lo que hay y los pasos que faltan.

## Ya preparado
- La variante `foss` no lleva nada propietario: `scripts/test.sh apk` mira sus dependencias y falla si aparece algo.
- La ficha está en `fastlane/metadata/android/` (inglés y español); un test comprueba los límites de tamaño.
- La versión reducida que se publica compila (`./gradlew :androidApp:minifyFossReleaseWithR8`), y funciona en un Pixel 7a. `scripts/test.sh apk` comprueba que no le falte nada de lo que se crea por su nombre.

**No publiques la variante `play`**: lleva RevenueCat con la clave de Tomato.

## Antes de enviar
1. Pasa `PRUEBAS.md` en un móvil.
2. Las capturas ya están en `fastlane/`, también en la ficha en inglés, pero con la app en español. Si cambia la pantalla, repítelas.
3. El icono ya está en `fastlane/`. Sale de `foco/marca/antivagos.svg`: para cambiarlo, edita ese fichero y ejecuta `foco/marca/generar.py`.
4. Avisa a quien hace Tomato (borrador en `foco/docs/aviso.md`).
5. Sube la rama a tu GitHub. Los enlaces de «Acerca de» funcionan cuando la rama principal del fork tenga estos ficheros.
6. Crea y sube la etiqueta: `git tag foco-2.2.0 && git push origin foco-2.2.0`. No uses `v…`: son las de Tomato y lanzan sus paquetes en GitHub Actions.

En cada versión nueva, sube `app-versionCode` en `gradle/libs.versions.toml` y escribe `changelogs/<versionCode>.txt` en los dos idiomas.

## Enviar
Según la [guía de F-Droid](https://f-droid.org/docs/Submitting_to_F-Droid_Quick_Start_Guide/):

1. En GitLab, haz un fork de `fdroid/fdroiddata`, clónalo y crea la rama `app.foco.pomodoro`.
2. Crea `metadata/app.foco.pomodoro.yml` con lo de abajo. Sigue la [receta de Tomato](https://gitlab.com/fdroid/fdroiddata/-/blob/master/metadata/org.nsh07.pomodoro.yml), que ya funciona.
3. `fdroid lint app.foco.pomodoro` y `fdroid rewritemeta app.foco.pomodoro`, o sube la rama y mira sus pruebas automáticas.
4. Commit «New App: app.foco.pomodoro» y abre la petición de fusión. Responde a lo que pregunten.
5. Una vez aceptada, suele aparecer en uno o dos días.

```yaml
Categories:
  - Timer
License: GPL-3.0-only
SourceCode: https://github.com/Cristark02/Antivagos
IssueTracker: https://github.com/Cristark02/Antivagos/issues

AutoName: Antivagos

RepoType: git
Repo: https://github.com/Cristark02/Antivagos.git

Builds:
  - versionName: 2.2.0
    versionCode: 42
    commit: <hash completo del commit de la etiqueta>
    subdir: androidApp
    gradle:
      - foss
    prebuild: sed -i -e '/foojay/d' ../settings.gradle.kts

AutoUpdateMode: Version
UpdateCheckMode: Tags ^foco-[\d.]+$
UpdateCheckData: gradle/libs.versions.toml|app-versionCode\s*=\s*"(\d+)"|gradle/libs.versions.toml|app-versionName\s*=\s*"([\d.]+)"
CurrentVersion: 2.2.0
CurrentVersionCode: 42
```

Para dar el APK por tu cuenta (por ejemplo, en GitHub): `scripts/publicar-apk.sh RUTA_DE_TU_CLAVE` lo deja firmado en `build/`. Sin clave, explica cómo crearla.
F-Droid firma con su clave: su APK no actualiza al que hayas instalado tú, hay que desinstalar antes.
Que las incidencias (`IssueTracker`) estén activadas: GitHub las apaga en los forks.
