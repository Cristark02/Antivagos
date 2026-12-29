# Crea build\Antivagos-X.Y.Z-setup.exe. No pide administrador ni instala nada.
# Hacen falta Go, un JDK, Python e Inno Setup 6:
#   winget install JRSoftware.InnoSetup --scope user
$ErrorActionPreference = 'Stop'
$raiz = Split-Path $PSScriptRoot
Set-Location $raiz

function Invoke-Paso($nombre, [scriptblock]$orden) {
    Write-Host $nombre
    & $orden
    if ($LASTEXITCODE -ne 0) { throw "Ha fallado: $nombre" }
}

$version = (Select-String -Path gradle\libs.versions.toml -Pattern '^app-versionName = "(.+)"').Matches[0].Groups[1].Value
$iscc = "$env:LOCALAPPDATA\Programs", ${env:ProgramFiles(x86)}, $env:ProgramFiles |
    ForEach-Object { "$_\Inno Setup 6\ISCC.exe" } | Where-Object { Test-Path $_ } | Select-Object -First 1
if (-not $iscc) { throw 'Falta Inno Setup 6: winget install JRSoftware.InnoSetup --scope user' }

# Aquí se junta lo que instala, ni más ni menos.
$origen = "$raiz\build\instalador"
if (Test-Path $origen) { Remove-Item $origen -Recurse -Force }
New-Item -ItemType Directory $origen | Out-Null

Invoke-Paso 'Servicio' {
    Push-Location foco\pc
    try { go build -trimpath -o "$origen\antivagos-servicio.exe" ./windows } finally { Pop-Location }
}
Invoke-Paso 'Aplicación' { .\gradlew.bat :desktopApp:createDistributable -q --console=plain }
Copy-Item desktopApp\build\compose\binaries\main\app\Antivagos\* $origen -Recurse
Copy-Item foco\blocklist.json, CREDITS.md $origen
Copy-Item LICENSE "$origen\LICENSE.txt"
Copy-Item foco\pc\windows\licencias $origen -Recurse
Invoke-Paso 'Contenido' { python scripts\comprobar-instalador.py $origen }
Invoke-Paso 'Instalador' {
    & $iscc /Qp "/DVersion=$version" "/DOrigen=$origen" "/DRaiz=$raiz" "/O$raiz\build" foco\pc\windows\antivagos.iss
}

$setup = "$raiz\build\Antivagos-$version-setup.exe"
$suma = (Get-FileHash $setup -Algorithm SHA256).Hash.ToLower()
[IO.File]::WriteAllText("$setup.sha256", "$suma  Antivagos-$version-setup.exe`n")
Write-Host "$setup`nSHA-256 $suma"
