# Créditos

Antivagos se distribuye bajo GPL-3.0, como los proyectos en los que se apoya.

| Proyecto | Autor | Licencia | Cómo se usa |
|---|---|---|---|
| [Tomato](https://github.com/nsh07/Tomato) | nsh07 y colaboradores | GPL-3.0 | Base de las apps de Android y Windows (fork, con su historial) |
| [Focus Timer](https://github.com/focustimerhq/FocusTimer) | Kamil Prusko y colaboradores | GPL-3.0 | App de GNOME, sin modificar; se controla por D-Bus. La ventana de Linux imita el aspecto de su temporizador, sin copiar su código |
| [godbus](https://github.com/godbus/dbus) | Georg Reinke y colaboradores | BSD-2-Clause | Biblioteca de D-Bus del programa de PC, sin modificar |
| [rsc.io/qr](https://github.com/rsc/qr) | Russ Cox | BSD-3-Clause | Biblioteca que dibuja los QR en el programa de PC, sin modificar |
| [gozxing](https://github.com/makiuchi-d/gozxing) | Daisuke Makiuchi | MIT y Apache-2.0 | Lector de QR, solo en los tests del PC, sin modificar |
| [kotlinx.serialization](https://github.com/Kotlin/kotlinx.serialization) | JetBrains | Apache-2.0 | Biblioteca de JSON de los mensajes en Android y Windows, sin modificar |
| [QR Code generator](https://www.nayuki.io/page/qr-code-generator-library) | Project Nayuki | MIT | Biblioteca que dibuja el QR de emparejar en Windows, sin modificar |
| [JNA](https://github.com/java-native-access/jna) | Timothy Wall y colaboradores | Apache-2.0 o LGPL-2.1 | Llama a Windows desde la app de escritorio, sin modificar |
| [ZXing](https://github.com/zxing/zxing) | Los autores de ZXing | Apache-2.0 | Lector de QR, solo en los tests de Windows, sin modificar |
| [Inno Setup](https://jrsoftware.org/isinfo.php) | Jordan Russell y Martijn Laan | Inno Setup License | Crea el instalador de Windows, que lleva dentro su instalador y desinstalador sin modificar |
| [Compose Multiplatform](https://github.com/JetBrains/compose-multiplatform) y [Skiko](https://github.com/JetBrains/skiko) | JetBrains, con código de The Android Open Source Project | Apache-2.0 | Dibujan la app de Windows. Sin modificar. Skiko lleva dentro [Skia](https://skia.org/), de Google (BSD-3-Clause), con sus bibliotecas |
| [Eclipse Temurin](https://adoptium.net/) (OpenJDK 25) | Oracle, Eclipse Adoptium y colaboradores | GPL-2.0 con la excepción Classpath | El Java que va dentro del instalador de Windows, reducido con `jlink`. Sus licencias, en `runtime\legal` |
| [Google Sans Flex](https://github.com/googlefonts/googlesans-flex) | The Google Sans Flex Authors | OFL-1.1 | La letra de las apps. Ya la usaba Tomato |
| [JLayer](https://github.com/bowbahdoe/java-audio-stack) (`dev.mccue:jlayer-player`) | JavaZOOM; empaquetado por Ethan McCue | LGPL-2.1 | La alarma en Windows. Ya lo usaba Tomato. Va como `.jar` aparte, sin modificar y con su código fuente |
| [Go](https://go.dev/) | Los autores de Go | BSD-3-Clause | Lenguaje y biblioteca estándar del servicio de Windows y del programa de Linux |
| [golang.org/x/sys](https://pkg.go.dev/golang.org/x/sys) | Los autores de Go | BSD-3-Clause | Servicios y permisos de Windows, sin modificar |
| [DNSNet](https://github.com/t895/DNSNet) | t895 y colaboradores | GPL-3.0 | Referencia para el filtro DNS en Android, sin copiar su código |
| [Mindful](https://github.com/akaMrNagar/Mindful) | akaMrNagar y colaboradores | GPL-2.0 | Referencia para bloquear apps en Android: de él sale la idea de mirar cada poco qué app está delante y taparla. No se ha copiado código |
| [Reef](https://github.com/aload0/Reef) | aload0 y colaboradores | MIT | Consultado para bloquear apps en Android. No se ha tomado nada: usa el servicio de accesibilidad y Antivagos no |

La ventana de Linux usa el GTK 4, el libadwaita y el PyGObject del sistema: el paquete los pide, no los lleva dentro. Las demás bibliotecas de las apps de Android y Windows son las que ya usaba Tomato.

En el instalador de Windows van también, sin modificar, las que Tomato usa en el escritorio: AndroidX (Room, SQLite, Navigation y otras), Kotlin y kotlinx, Koin, Vico, Stately y Poko (Apache-2.0), y FileKit, MaterialKolor, Colormath, dbus-java y SLF4J (MIT). SQLite es de dominio público.

Los textos completos de todas estas licencias van dentro del instalador de Windows, en la carpeta `licencias`, y en el repositorio en [foco/pc/windows/licencias](foco/pc/windows/licencias/LEEME.md).

Lo que Antivagos añade se ha generado con Claude Code, un agente de programación con IA. La idea, los requisitos y las pruebas en equipos reales son de quien publica este repositorio, que no se presenta como autor del código.

Antivagos no está afiliado a estos proyectos ni avalado por ellos.

## Código copiado
Fichero de origen, fichero de destino y cambios.

- `androidApp/src/main/res/drawable/history_widget_preview.webp`, de Tomato: se ha cambiado el tomate por la marca de Antivagos
