; El instalador de Antivagos para Windows. Lo compila scripts/instalador.ps1:
;   ISCC /DVersion=2.1.0 /DOrigen=carpeta /DRaiz=repositorio antivagos.iss
; Todo lo que instala está en Origen. Con /DPrueba no pide administrador ni toca
; nada fuera de su carpeta: es para los tests.

#ifdef Prueba
  #define Menu "{app}\menu"
  #define Escritorio "{app}\escritorio"
  #define AlIniciar "Software\AntivagosPrueba"
#else
  #define Menu "{autoprograms}"
  #define Escritorio "{autodesktop}"
  #define AlIniciar "Software\Microsoft\Windows\CurrentVersion\Run"
#endif

[Setup]
#ifdef Prueba
AppId=AntivagosPrueba
PrivilegesRequired=lowest
CreateUninstallRegKey=no
Compression=none
#else
AppId={{7B0E5D43-3C1F-4C56-9E57-6D1A0B5F2A91}
PrivilegesRequired=admin
Compression=lzma2/max
SolidCompression=yes
#endif
AppName=Antivagos
AppVersion={#Version}
AppVerName=Antivagos {#Version}
VersionInfoVersion={#Version}
; El servicio cuenta con esta carpeta, que solo cambia un administrador.
DefaultDirName={autopf}\Antivagos
DisableDirPage=yes
DisableProgramGroupPage=yes
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
MinVersion=10.0.17763
LicenseFile={#Origen}\LICENSE.txt
SetupIconFile={#Raiz}\desktopApp\src\main\logo.ico
WizardSmallImageFile={#Raiz}\shared\src\jvmMain\composeResources\drawable\logo.png
WizardSmallImageFileDynamicDark={#Raiz}\shared\src\jvmMain\composeResources\drawable\logo.png
WizardStyle=modern dynamic
UninstallDisplayName=Antivagos
UninstallDisplayIcon={app}\Antivagos.exe
; La app no se cierra al pedírselo, se va a la bandeja: la cierra PrepareToInstall.
CloseApplications=no
ShowLanguageDialog=auto
OutputBaseFilename=Antivagos-{#Version}-setup

[Languages]
Name: "es"; MessagesFile: "compiler:Languages\Spanish.isl"
Name: "en"; MessagesFile: "compiler:Default.isl"

[CustomMessages]
es.Escritorio=Crear un acceso directo en el escritorio
en.Escritorio=Create a desktop shortcut
es.Inicio=Abrir Antivagos al iniciar sesión, oculto junto al reloj
en.Inicio=Open Antivagos when you sign in, hidden next to the clock
es.Descripcion=Pomodoro que bloquea las distracciones
en.Descripcion=Pomodoro timer that blocks distractions
es.NoPara=No se ha podido parar el servicio de Antivagos ni limpiar el fichero hosts. Reinicia Windows y vuelve a abrir este instalador.
en.NoPara=The Antivagos service could not be stopped or the hosts file cleaned. Restart Windows and open this installer again.
es.SinServicio=Antivagos está instalado, pero el bloqueo no se ha podido activar. Reinicia Windows y vuelve a abrir este instalador.
en.SinServicio=Antivagos is installed, but blocking could not be turned on. Restart Windows and open this installer again.
es.HostsOcupado=No se ha desinstalado: Windows no deja quitar las webs bloqueadas del fichero hosts, y se quedarían bloqueadas. Cierra los programas que lo estén usando, o reinicia Windows, y vuelve a desinstalar.
en.HostsOcupado=Not uninstalled: Windows won't allow the blocked websites to be removed from the hosts file, so they would stay blocked. Close any program using it, or restart Windows, and uninstall again.
es.Datos=¿Borrar también tus datos de Antivagos (emparejamiento, ajustes y estadísticas)?%n%nSi vas a volver a instalarlo, elige No.
en.Datos=Also delete your Antivagos data (pairing, settings and statistics)?%n%nIf you plan to install it again, choose No.

[Tasks]
Name: "escritorio"; Description: "{cm:Escritorio}"; Flags: unchecked
Name: "inicio"; Description: "{cm:Inicio}"

[InstallDelete]
; Los ficheros de Java llevan la versión en el nombre: los de antes se quedarían.
Type: filesandordirs; Name: "{app}\app"
Type: filesandordirs; Name: "{app}\runtime"

[Files]
; El servicio, el primero: se saca antes de instalar, para parar el de antes.
Source: "{#Origen}\antivagos-servicio.exe"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Origen}\*"; DestDir: "{app}"; Excludes: "\antivagos-servicio.exe"; Flags: ignoreversion recursesubdirs createallsubdirs

[UninstallDelete]
; Qué se bloquea, que lo guarda el servicio.
Type: files; Name: "{app}\elegidos.json"
Type: files; Name: "{app}\elegidos.json.nuevo"

[Icons]
Name: "{#Menu}\Antivagos"; Filename: "{app}\Antivagos.exe"; WorkingDir: "{app}"; Comment: "{cm:Descripcion}"
Name: "{#Escritorio}\Antivagos"; Filename: "{app}\Antivagos.exe"; WorkingDir: "{app}"; Comment: "{cm:Descripcion}"; Tasks: escritorio

[Registry]
Root: HKA; Subkey: "{#AlIniciar}"; ValueType: string; ValueName: "Antivagos"; ValueData: """{app}\Antivagos.exe"" --oculto"; Flags: uninsdeletevalue; Tasks: inicio
Root: HKA; Subkey: "{#AlIniciar}"; ValueType: none; ValueName: "Antivagos"; Flags: deletevalue; Tasks: not inicio

[Run]
; Sin administrador: con la cuenta de quien ha abierto el instalador.
Filename: "{app}\Antivagos.exe"; Description: "{cm:LaunchProgram,Antivagos}"; Flags: postinstall nowait skipifsilent runasoriginaluser

[Code]
#include "limpiar.iss"

var
  Parado, Instalado: Boolean;

// Ejecuta algo sin ventana. Dice si ha ido bien.
function Hacer(Programa, Parametros: String): Boolean;
var
  Codigo: Integer;
begin
  Result := Exec(Programa, Parametros, '', SW_HIDE, ewWaitUntilTerminated, Codigo) and (Codigo = 0);
  Log(Format('%s %s: %d', [Programa, Parametros, Codigo]));
end;

function Sistema(Programa: String): String;
begin
  Result := ExpandConstant('{sys}\') + Programa;
end;

function Hosts: String;
begin
#ifdef Prueba
  Result := ExpandConstant('{param:HOSTS}');
#else
  Result := Sistema('drivers\etc\hosts');
#endif
end;

procedure CerrarApp;
begin
#ifndef Prueba
  if Hacer(Sistema('taskkill.exe'), '/F /IM Antivagos.exe') then
    Sleep(1000); // hasta que suelte sus ficheros
#endif
end;

function PrepareToInstall(var NeedsRestart: Boolean): String;
begin
  Result := '';
#ifndef Prueba
  CerrarApp;
  ExtractTemporaryFile('antivagos-servicio.exe');
  Parado := True;
  if not Hacer(ExpandConstant('{tmp}\antivagos-servicio.exe'), 'parar') then
    Result := CustomMessage('NoPara');
#endif
end;

procedure CurStepChanged(CurStep: TSetupStep);
begin
#ifndef Prueba
  if CurStep = ssPostInstall then
  begin
    Instalado := True;
    if not Hacer(ExpandConstant('{app}\antivagos-servicio.exe'), ExpandConstant('instalar "{app}\Antivagos.exe"')) then
      SuppressibleMsgBox(CustomMessage('SinServicio'), mbError, MB_OK, IDOK);
  end;
#endif
end;

// Si se cancela a medias, el servicio que hubiera vuelve a arrancar.
procedure DeinitializeSetup;
begin
  if Parado and not Instalado then
    Hacer(Sistema('sc.exe'), 'start Antivagos');
end;

procedure CurUninstallStepChanged(CurUninstallStep: TUninstallStep);
var
  Quitado: Boolean;
  Datos: String;
begin
  if CurUninstallStep = usUninstall then
  begin
    CerrarApp;
    Quitado := True;
#ifndef Prueba
    Quitado := Hacer(ExpandConstant('{app}\antivagos-servicio.exe'), 'quitar');
#endif
    // Lo comprueba él, y lo limpia si nuestro servicio ya no está.
    if not LimpiarHosts(Hosts) then
    begin
      SuppressibleMsgBox(CustomMessage('HostsOcupado'), mbCriticalError, MB_OK, IDOK);
      Abort;
    end;
    if not Quitado then
    begin
      Hacer(Sistema('sc.exe'), 'stop Antivagos');
      Hacer(Sistema('sc.exe'), 'delete Antivagos');
      Hacer(Sistema('netsh.exe'), 'advfirewall firewall delete rule name=Antivagos');
      Hacer(Sistema('ipconfig.exe'), '/flushdns');
      DelTree(ExpandConstant('{commonappdata}\Antivagos'), True, True, True);
    end;
  end;
#ifndef Prueba
  if CurUninstallStep = usPostUninstall then
  begin
    Datos := ExpandConstant('{userappdata}\app.foco.pomodoro');
    if DirExists(Datos) then
      if SuppressibleMsgBox(CustomMessage('Datos'), mbConfirmation, MB_YESNO or MB_DEFBUTTON2, IDNO) = IDYES then
        DelTree(Datos, True, True, True);
  end;
#endif
end;
