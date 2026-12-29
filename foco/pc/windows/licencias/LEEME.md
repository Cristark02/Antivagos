# Licencias de lo que lleva Antivagos para Windows

Antivagos es software libre con licencia GPL-3.0 ([texto](../LICENSE.txt)), sin ninguna garantía. Su código fuente está en <https://github.com/Cristark02/Antivagos>.

Lleva dentro el trabajo de otros proyectos, sin modificar. Aquí están sus licencias completas y sus avisos.

## Aplicación

La primera columna dice los ficheros de la carpeta `app`, sin su versión.

| Ficheros | Proyecto | Licencia |
|---|---|---|
| `desktopApp` `shared-jvm` | Antivagos y [Tomato](https://github.com/nsh07/Tomato), de Nishant Mishra y colaboradores | [GPL-3.0](../LICENSE.txt) |
| `adaptive-desktop` `adaptive-layout-desktop` `adaptive-navigation-desktop` `adaptive-navigation3-desktop` `animation-core-desktop` `animation-desktop` `foundation-desktop` `foundation-layout-desktop` `library-desktop` `material-ripple-desktop` `material3-desktop` `material3-ripple-desktop` `navigation3-ui-desktop` `ui-backhandler-desktop` `ui-desktop` `ui-geometry-desktop` `ui-graphics-desktop` `ui-skiko-desktop` `ui-text-desktop` `ui-tooling-data-desktop` `ui-tooling-desktop` `ui-tooling-preview-desktop` `ui-unit-desktop` `ui-util-desktop` `window-core-desktop` | Compose Multiplatform. Copyright 2020-2021 JetBrains s.r.o. y autores, y The Android Open Source Project | [Apache-2.0](Apache-2.0.txt) |
| `annotation-jvm` `collection-jvm` `core-common` `graphics-shapes-desktop` `lifecycle-common-jvm` `lifecycle-runtime-compose-desktop` `lifecycle-runtime-desktop` `lifecycle-viewmodel-compose-desktop` `lifecycle-viewmodel-desktop` `lifecycle-viewmodel-savedstate-desktop` `navigation3-runtime-desktop` `navigationevent-compose-desktop` `navigationevent-desktop` `room3-common-jvm` `room3-runtime-jvm` `runtime-annotation-jvm` `runtime-desktop` `runtime-retain-desktop` `runtime-saveable-desktop` `savedstate-compose-desktop` `savedstate-desktop` `sqlite-async-jvm` `sqlite-bundled-jvm` `sqlite-jvm` `window-core-jvm` | AndroidX, de The Android Open Source Project. `sqlite-bundled-jvm` lleva SQLite, de dominio público | [Apache-2.0](Apache-2.0.txt) |
| `skiko-awt` `skiko-awt-runtime-all` `skiko-ganesh-awt` `skiko-ganesh-awt-runtime-all` `skiko-platform-awt` `skiko-platform-awt-runtime-all`, y los `skiko-*.dll` e `icudtl.dat` | Skiko, de JetBrains. Lleva Skia: ver abajo | [Apache-2.0](Apache-2.0.txt), [aviso](avisos/Skiko.txt) |
| `kotlin-stdlib` | Kotlin. Copyright 2010-2024 JetBrains s.r.o. y autores. Con partes de ThreeTen y de Boost | [Apache-2.0](Apache-2.0.txt), [aviso](avisos/Kotlin.txt), [BSD-3-Clause](BSD-ThreeTen.txt), [Boost-1.0](Boost-1.0.txt) |
| `kotlinx-coroutines-core-jvm` `kotlinx-coroutines-swing` | kotlinx.coroutines, de JetBrains | [Apache-2.0](Apache-2.0.txt), [aviso](avisos/kotlinx.coroutines.txt) |
| `kotlinx-serialization-core-jvm` `kotlinx-serialization-json-jvm` | kotlinx.serialization, de JetBrains | [Apache-2.0](Apache-2.0.txt), [aviso](avisos/kotlinx.serialization.txt) |
| `kotlinx-io-bytestring-jvm` `kotlinx-io-core-jvm` | kotlinx-io, de JetBrains | [Apache-2.0](Apache-2.0.txt), [aviso](avisos/kotlinx-io.txt) |
| `atomicfu-jvm` | kotlinx-atomicfu, de JetBrains | [Apache-2.0](Apache-2.0.txt), [aviso](avisos/kotlinx-atomicfu.txt) |
| `kotlinx-datetime-jvm` | kotlinx-datetime, de JetBrains. Con partes de ThreeTen | [Apache-2.0](Apache-2.0.txt), [BSD-3-Clause](BSD-ThreeTen.txt) |
| `annotations` `jbr-api` | JetBrains Java Annotations (Copyright 2000-2016 JetBrains s.r.o.) y JetBrains Runtime API | [Apache-2.0](Apache-2.0.txt) |
| `koin-compose-jvm` `koin-compose-viewmodel-jvm` `koin-core-jvm` `koin-core-viewmodel-jvm` | Koin. Copyright 2017-present Arnaud Giuliani | [Apache-2.0](Apache-2.0.txt) |
| `compose-desktop` `compose-m3-desktop` | Vico, de Patryk Goworowski y Patrick Michalik | [Apache-2.0](Apache-2.0.txt) |
| `poko-annotations-jvm` | Poko, de Drew Hamilton | [Apache-2.0](Apache-2.0.txt) |
| `stately-concurrency-jvm` `stately-concurrent-collections-jvm` `stately-strict-jvm` | Stately, de Touchlab | [Apache-2.0](Apache-2.0.txt) |
| `jspecify` | JSpecify, de The JSpecify Authors | [Apache-2.0](Apache-2.0.txt) |
| `jna` `jna-platform` | JNA, de Timothy Wall y colaboradores. De sus dos licencias se usa la Apache. Lleva libffi | [Apache-2.0](Apache-2.0.txt), [MIT de libffi](MIT-libffi.txt) |
| `material-color-utilities-jvm` `material-kolor-core-jvm` `material-kolor-material3-jvm` | MaterialKolor, de Jordon de Hoog, con Material Color Utilities, de Google | [MIT](MIT-MaterialKolor.txt), [Apache-2.0](Apache-2.0.txt) |
| `filekit-core-jvm` `filekit-dialogs-compose-jvm` `filekit-dialogs-jvm` | FileKit, de Vincent Guillebaud | [MIT](MIT-FileKit.txt) |
| `colormath-jvm` | Colormath, de AJ Alt | [MIT](MIT-Colormath.txt) |
| `dbus-java-core` `dbus-java-transport-native-unixsocket` | dbus-java, de Matthew Johnson y David M. | [MIT](MIT-dbus-java.txt) |
| `slf4j-api` | SLF4J, de QOS.ch | [MIT](MIT-SLF4J.txt) |
| `qrcodegen` | QR Code generator, de Project Nayuki | [MIT](MIT-qrcodegen.txt) |
| `jlayer-converter` `jlayer-decoder` `jlayer-player` | JLayer, de JavaZOOM: ver abajo | [LGPL-2.1](LGPL-2.1.txt) |

Dentro de `shared-jvm` va la fuente Google Sans Flex. Copyright 2015 The Google Sans Flex Authors, con licencia [SIL Open Font License 1.1](OFL-GoogleSansFlex.txt).

### JLayer

Antivagos usa JLayer para que suene la alarma. JLayer y su uso están cubiertos por la [LGPL-2.1](LGPL-2.1.txt), o a elección de quien lo reciba una versión posterior.

- Su código fuente completo está aquí: [player](codigo/jlayer-player-2024.04.19-sources.jar), [decoder](codigo/jlayer-decoder-2024.04.19-sources.jar) y [converter](codigo/jlayer-converter-2024.04.19-sources.jar). Son ficheros zip.
- Puedes cambiarlo por una versión tuya: sustituye los `jlayer-*.jar` de la carpeta `app`, con el mismo nombre.

### Skia

`skiko-windows-x64.dll` lleva [Skia](BSD-Skia.txt), de Google, y dentro de ella:

- [Expat](Skia-expat-COPYING.txt), [HarfBuzz](Skia-harfbuzz-COPYING.txt), [ICU](Skia-icu-LICENSE.txt) (también `icudtl.dat`), [libpng](Skia-libpng-LICENSE.txt), [zlib](Skia-zlib-LICENSE.txt) y [D3D12 Memory Allocator](Skia-d3d12allocator-LICENSE.txt)
- libwebp: [licencia](Skia-libwebp-COPYING.txt) y [patentes](Skia-libwebp-PATENTS.txt)
- libjpeg-turbo: [licencia](Skia-libjpeg-turbo-LICENSE.txt) y [aviso del IJG](Skia-libjpeg-turbo-README.ijg.txt)
- Wuffs y SPIRV-Cross: [Apache-2.0](Apache-2.0.txt)

This software is based in part on the work of the Independent JPEG Group.

## Java

La carpeta `runtime` y el lanzador `Antivagos.exe` son de Eclipse Temurin 25.0.5.1+2 (OpenJDK), reducido con `jlink`: GPL-2.0 con la excepción Classpath. Su [licencia](../runtime/legal/java.base/LICENSE), la [excepción](../runtime/legal/java.base/ASSEMBLY_EXCEPTION) y las de lo que lleva dentro están en `runtime\legal`. Aparte, el [aviso de Temurin](avisos/Temurin.txt).

Su código fuente: <https://github.com/adoptium/temurin25-binaries/releases/download/jdk-25.0.5.1%2B2/OpenJDK25U-jdk-sources_25.0.5.1_2.tar.gz>

## Servicio e instalador

- `antivagos-servicio.exe` lleva la biblioteca estándar de Go: [BSD-3-Clause](BSD-Go.txt) y [patentes](BSD-Go-patentes.txt). También golang.org/x/sys: [BSD-3-Clause](BSD-golang-x-sys.txt).
- El instalador y el desinstalador están hechos con Inno Setup, de Jordan Russell y Martijn Laan: [licencia](InnoSetup.txt).
