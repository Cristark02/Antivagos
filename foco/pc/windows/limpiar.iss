// Quita de hosts el bloque de Antivagos sin ayuda de nuestro servicio, por si
// ha desaparecido. Las mismas reglas que sinBloque en foco/pc/bloqueo/hosts.go:
// un test compara los dos. Solo borra trozos, sin convertir el texto: hosts
// puede llevar cualquier byte.

const
  MarcaInicio = '# >>> foco >>>';
  MarcaSinSalto = '# >>> foco >>> sin-salto';
  MarcaFin = '# <<< foco <<<';
  Nulo4 = '0.0.0.0 ';
  Nulo6 = ':: ';
  MinimoInicio = 6; // "# >>> "

// Si S lleva Marca en la posición I.
function Lleva(var S: AnsiString; I: Integer; Marca: AnsiString): Boolean;
var
  J: Integer;
begin
  Result := I + Length(Marca) - 1 <= Length(S);
  J := 1;
  while Result and (J <= Length(Marca)) do
  begin
    Result := S[I + J - 1] = Marca[J];
    J := J + 1;
  end;
end;

// Si lo que queda de S desde I, hasta antes de Hasta, es el principio de Marca.
function EsPrincipio(var S: AnsiString; I, Hasta: Integer; Marca: AnsiString): Boolean;
var
  J: Integer;
begin
  Result := Hasta - I <= Length(Marca);
  J := 0;
  while Result and (I + J < Hasta) do
  begin
    Result := S[I + J] = Marca[J + 1];
    J := J + 1;
  end;
end;

// La posición del salto que acaba la línea de I, o la del final más uno.
function FinDeLinea(var S: AnsiString; I: Integer): Integer;
begin
  Result := I;
  while (Result <= Length(S)) and (S[Result] <> #10) do
    Result := Result + 1;
end;

// Quita el primer bloque, entero o a medias. Dice si había.
function QuitarUnBloque(var S: AnsiString): Boolean;
var
  Desde, Hasta, Salto, Marca: Integer;
  Entera, Nuestra, EsFin: Boolean;
begin
  Desde := 1;
  Result := False;
  while (Desde <= Length(S)) and not Result do
  begin
    Salto := FinDeLinea(S, Desde);
    Result := Lleva(S, Desde, MarcaInicio) or
      ((Salto > Length(S)) and (Salto - Desde >= MinimoInicio) and EsPrincipio(S, Desde, Salto, MarcaInicio));
    if not Result then
      Desde := Salto + 1;
  end;
  if not Result then
    Exit;

  Marca := Salto; // donde acaba la línea que lo abre
  Hasta := Salto + 1;
  EsFin := False;
  while (Hasta <= Length(S)) and not EsFin do
  begin
    Salto := FinDeLinea(S, Hasta);
    Entera := Salto <= Length(S);
    Nuestra := Lleva(S, Hasta, Nulo4) or Lleva(S, Hasta, Nulo6) or
      (not Entera and (EsPrincipio(S, Hasta, Salto, Nulo4) or EsPrincipio(S, Hasta, Salto, Nulo6) or
        EsPrincipio(S, Hasta, Salto, MarcaFin)));
    EsFin := Lleva(S, Hasta, MarcaFin) and
      ((Salto - Hasta = Length(MarcaFin)) or
       ((Salto - Hasta = Length(MarcaFin) + 1) and (S[Salto - 1] = #13)));
    if not Nuestra and not EsFin then
      Break;
    Hasta := Salto + 1;
  end;

  // Si el fichero no acababa en salto de línea, el que se puso se va también.
  if Hasta > Length(S) then
  begin
    Entera := S[Marca - 1] = #13;
    if Entera then
      Marca := Marca - 1;
    if (Marca - Desde > Length(MarcaInicio)) and EsPrincipio(S, Desde, Marca, MarcaSinSalto) and (Desde > 1) then
    begin
      if S[Desde - 1] = #10 then
        Desde := Desde - 1;
      if Entera and (Desde > 1) then
        if S[Desde - 1] = #13 then
          Desde := Desde - 1;
    end;
  end;
  Delete(S, Desde, Hasta - Desde);
end;

// Dice si hosts queda sin nada nuestro. Insiste: puede estar abierto un momento.
function LimpiarHosts(Ruta: String): Boolean;
var
  S: AnsiString;
  Vez: Integer;
begin
  Result := not FileExists(Ruta);
  Vez := 0;
  while not Result and (Vez < 10) do
  begin
    if Vez > 0 then
      Sleep(300);
    Vez := Vez + 1;
    if LoadStringFromFile(Ruta, S) then
      if not QuitarUnBloque(S) then
        Result := True
      else
      begin
        while QuitarUnBloque(S) do;
        SaveStringToFile(Ruta, S, False); // la vuelta siguiente lo comprueba
      end;
  end;
end;
