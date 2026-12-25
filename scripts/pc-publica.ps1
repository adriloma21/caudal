# Instala en este PC el programa de GitHub (runner) para que las versiones se compilen aquí sin gastar cuota.
# Ejecutar en PowerShell como administrador. Repetirlo lo reinstala (hace falta si el PC pasa 14 días apagado).
# Para quitarlo: C:\caudal-runner\config.cmd remove, y borrar la variable CAUDAL_PC del repositorio.
$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
$repo = 'adriloma21/caudal'
$dir = 'C:\caudal-runner'
function Comprobar($que) { if ($LASTEXITCODE) { throw "Ha fallado: $que" } }

$yo = [Security.Principal.WindowsPrincipal][Security.Principal.WindowsIdentity]::GetCurrent()
if (-not $yo.IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)) { throw 'Abre PowerShell como administrador y repite.' }
foreach ($ruta in 'C:\Program Files\Git\bin\bash.exe', 'C:\AndroidDev\sdk\platforms') {
    if (-not (Test-Path $ruta)) { throw "No encuentro $ruta" }
}
# en un repositorio público cualquiera podría hacer que este PC ejecutara su código
$privado = gh api "repos/$repo" --jq .private
Comprobar 'consultar el repositorio'
if ($privado -ne 'true') { throw 'El repositorio no es privado: no se instala.' }

if (Test-Path "$dir\.runner") {
    $baja = gh api -X POST "repos/$repo/actions/runners/remove-token" --jq .token
    Comprobar 'pedir permiso para quitar la instalación anterior'
    & "$dir\config.cmd" remove --token $baja
    if ($LASTEXITCODE) {
        # si cambió el nombre del repositorio, GitHub puede no reconocer la instalación antigua: se borran sus
        # datos de aquí y «--replace» la sustituye. Con el servicio aún puesto, el fallo es otro
        if (Test-Path "$dir\.service") { throw 'Ha fallado: quitar la instalación anterior' }
        Remove-Item "$dir\.runner", "$dir\.credentials", "$dir\.credentials_rsaparams" -Force -ErrorAction SilentlyContinue
    }
}

New-Item -ItemType Directory -Force $dir, "$dir\tmp" | Out-Null
Write-Host 'Descargando el programa de GitHub...'
$version = Invoke-RestMethod 'https://api.github.com/repos/actions/runner/releases/latest'
$paquete = $version.assets | Where-Object { $_.name -match '^actions-runner-win-x64-[\d.]+\.zip$' }
Invoke-WebRequest $paquete.browser_download_url -OutFile "$dir\runner.zip" -UseBasicParsing
if ($paquete.digest -and $paquete.digest -ne ('sha256:' + (Get-FileHash "$dir\runner.zip").Hash.ToLower())) { throw 'La descarga no es la original.' }
Expand-Archive "$dir\runner.zip" $dir -Force
Remove-Item "$dir\runner.zip"

# usa las herramientas de Android que ya hay; lo que descargue para compilar queda en su carpeta
[IO.File]::WriteAllText("$dir\.env", "ANDROID_HOME=C:\AndroidDev\sdk`nGRADLE_USER_HOME=$dir\gradle`nJAVA_TOOL_OPTIONS=-Djdk.net.unixdomain.tmpdir=C:/caudal-runner/tmp`n")
# funciona con la cuenta «Servicio de red», que no puede leer tus documentos ni la clave de firma
icacls $dir /grant '*S-1-5-20:(OI)(CI)F' /Q | Out-Null
Comprobar 'dar permisos a la carpeta'
icacls 'C:\AndroidDev\sdk' /grant '*S-1-5-20:(OI)(CI)RX' /Q | Out-Null
Comprobar 'dar permisos a las herramientas de Android'

$alta = gh api -X POST "repos/$repo/actions/runners/registration-token" --jq .token
Comprobar 'pedir permiso para instalar'
& "$dir\config.cmd" --unattended --url "https://github.com/$repo" --token $alta --name "PC-$env:COMPUTERNAME" --labels caudal-pc --work w --replace --runasservice
Comprobar 'configurar el programa'
gh variable set CAUDAL_PC --body si -R $repo
Comprobar 'avisar a GitHub de que use este PC'
Write-Host ''
Write-Host 'Listo: con el PC encendido, las versiones se compilan aquí.' -ForegroundColor Green
