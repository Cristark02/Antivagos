; Solo para los tests: quita el bloque de cada caso y sale sin instalar nada.
; CASOS lleva todos seguidos, cada uno acabado en el byte 30. Uno por fichero
; tardaría minutos.
[Setup]
AppName=Prueba
AppVersion=1
CreateAppDir=no
Uninstallable=no
PrivilegesRequired=lowest

[Code]
#include "..\limpiar.iss"

function InitializeSetup: Boolean;
var
  Todo, Uno, Sale: AnsiString;
  I: Integer;
begin
  LoadStringFromFile(ExpandConstant('{param:CASOS}'), Todo);
  for I := 1 to Length(Todo) do
    if Todo[I] <> #30 then
      Uno := Uno + Todo[I]
    else
    begin
      while QuitarUnBloque(Uno) do;
      Sale := Sale + Uno + #30;
      Uno := '';
    end;
  SaveStringToFile(ExpandConstant('{param:CASOS}') + '.sale', Sale, False);
  Result := False;
end;
