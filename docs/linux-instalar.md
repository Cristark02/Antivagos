# Instalar Focus Timer desde Antivagos (Linux 2.1.1)

**Unida en `dev` con la 2.2.0, la misma versión en los tres.** Lo vigente está en `INFORME.md`; esto queda como estaba en la rama.

Notas de la rama `linux-instalar`. No toca Android, Windows, `PLAN.md` ni `INFORME.md`.

## Qué hace
- Al abrir la ventana, si falta Focus Timer sale una pantalla con el tomate y «Instalar Focus Timer». Si está, para el usuario, para todo el sistema o sin flatpak, no sale nada.
- Al pulsar, y solo entonces, ejecuta `flatpak remote-add --user --if-not-exists flathub …` y `flatpak install --user -y flathub io.github.focustimerhq.FocusTimer`. Sin `sudo`.
- Enseña el progreso. Al acabar sigue con la guía rápida, o con la ventana si ya se vio, sin reiniciar.
- Si falla, dice por qué y ofrece «Reintentar»: falta flatpak, no hay internet, no queda sitio u otro error, con el texto de flatpak.
- Si aparece Focus Timer por otro lado con la pantalla abierta, se quita sola.

## Decisiones
- «Ahora no» deja usar el resto de la ventana. La pantalla vuelve a salir la próxima vez.
- «Cancelar» o cerrar la ventana paran la descarga: nada se instala sin que se vea.
- flatpak se ejecuta con `LC_ALL=C` para poder leer su progreso y sus errores.
- Si flatpak se instaló en esta misma sesión, D-Bus no mira sus carpetas y no podría arrancar Focus Timer. Se enlaza su servicio en `$XDG_RUNTIME_DIR/dbus-1/services`, que se borra al salir de la sesión.
- El `.deb` pasa de sugerir a recomendar flatpak. Sus guiones no descargan nada, y hay un test que lo comprueba.
- La versión de Linux puede ir por delante de la de Android en el último número. `TestLaVersionEsLaDelMovil` exigía que fueran iguales, y con 2.1.1 solo en Linux no podía cumplirse: ahora compara los dos primeros números.

## Dónde está
- `foco/pc/respaldo/textos.py`: textos, lectura del progreso y de los errores
- `foco/pc/respaldo/principal.py`: `Instalar`, `primeros_pasos`, `lanzador_focus_timer` y `activable_en_esta_sesion`
- Tests: `foco/pc/respaldo/instalar_test.go` y `testdata/instalar.py`, con el flatpak de mentira `testdata/flatpak-falso.sh`

## Verla sin desinstalar nada
`scripts/simular-instalar.py [bien|sin-internet|sin-flatpak|sin-sitio|falla]`. Usa una casa temporal, un bus privado y el flatpak de mentira.

## Comprobado
- Con el flatpak real (1.14.10) en una casa temporal y una pantalla invisible: descarga, progreso, guía y servicio de D-Bus. GNOME Platform ya estaba instalado en el sistema.
- Sin comprobar: un ordenador sin nada de Flathub, donde la descarga es mucho mayor, y otras versiones de flatpak.

## Pendiente al unir con dev
- `README.md` aún nombra `foco_2.1.0_amd64.deb` y pide instalar Focus Timer a mano. Cámbialo al publicar la 2.1.1.
