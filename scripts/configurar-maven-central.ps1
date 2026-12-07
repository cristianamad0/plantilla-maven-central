# Configura en tus repos de GitHub los 4 secrets que necesita Maven Central:
#   MAVEN_CENTRAL_USERNAME, MAVEN_CENTRAL_PASSWORD, GPG_PRIVATE_KEY, GPG_PASSPHRASE
#
# Lo que escribes no se muestra en pantalla ni se guarda en los repos: va de este
# script a GitHub (cifrado) con la herramienta gh. Mientras corre, los valores pasan
# por una carpeta temporal tuya que el script borra al terminar, falle o no.
#
# Requisitos: GitHub CLI (winget install --id GitHub.cli)
#             Gpg4win     (winget install --id GnuPG.Gpg4win)
# Uso, desde la carpeta de tu repo:
#   powershell -ExecutionPolicy Bypass -File .\scripts\configurar-maven-central.ps1
# Para varios repos a la vez:
#   powershell -ExecutionPolicy Bypass -File .\scripts\configurar-maven-central.ps1 -Repos repo-uno,repo-dos
#
# Versión 5.1

param(
    [string[]]$Repos,
    [string]$Owner
)

# Windows PowerShell 5.1 turns any message a program writes to stderr into an error,
# so errors are not 'Stop' here: each step checks its own result, and the trap below
# stops the script with a clear message on any real failure.
$ErrorActionPreference = 'Continue'
$tmp = $null
trap {
    if ($tmp -and (Test-Path $tmp)) { Remove-Item -Recurse -Force $tmp }
    Write-Host "`nERROR: $($_.Exception.Message)" -ForegroundColor Red
    Write-Host 'Corrige lo que dice arriba y vuelve a correr el script: lo que ya se haya guardado se reemplaza.'
    break
}
Write-Host 'configurar-maven-central v5.1' -ForegroundColor DarkGray
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12

$secretNames = @('MAVEN_CENTRAL_USERNAME', 'MAVEN_CENTRAL_PASSWORD', 'GPG_PRIVATE_KEY', 'GPG_PASSPHRASE')
$utf8 = New-Object System.Text.UTF8Encoding $false

function Find-Tool([string]$name, [string]$install) {
    $cmd = Get-Command $name -CommandType Application -ErrorAction SilentlyContinue | Select-Object -First 1
    if (-not $cmd) { throw "No encuentro '$name'. Instálalo con: $install  (y abre una ventana nueva de PowerShell)" }
    return $cmd.Source
}

# Runs a program and returns what it prints. Fails if it exits with an error.
# Values never go through the program's input: .NET on Windows can prepend an
# invisible BOM to it, which corrupts passphrases and secrets. Files are exact.
function Invoke-Tool([string]$file, [string]$arguments, [switch]$CaptureOutput, [string]$what) {
    $psi = New-Object System.Diagnostics.ProcessStartInfo
    $psi.FileName = $file
    $psi.Arguments = $arguments
    $psi.UseShellExecute = $false
    $psi.RedirectStandardOutput = [bool]$CaptureOutput
    $p = [System.Diagnostics.Process]::Start($psi)
    $out = if ($CaptureOutput) { $p.StandardOutput.ReadToEnd() } else { $null }
    $p.WaitForExit()
    if ($p.ExitCode -ne 0) { throw "Falló: $what (código $($p.ExitCode))" }
    return $out
}

function Read-Secret([string]$prompt) {
    $secure = Read-Host $prompt -AsSecureString
    $ptr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
    try { return [Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr) }
    finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr) }
}

function Write-Exact([string]$path, [string]$text) {
    [IO.File]::WriteAllText($path, $text, $utf8)   # no BOM, no extra newline
}

$gh = Find-Tool 'gh' 'winget install --id GitHub.cli'
$gpg = Find-Tool 'gpg' 'winget install --id GnuPG.Gpg4win'

$tmp = Join-Path $env:TEMP ('maven-central-' + [guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $tmp | Out-Null

# 1. Sesión de GitHub
& $gh auth status *> $null
if ($LASTEXITCODE -ne 0) {
    Write-Host "`nInicia sesión en GitHub con la cuenta $owner (se abre el navegador)." -ForegroundColor Cyan
    & $gh auth login --web --git-protocol https
    if ($LASTEXITCODE -ne 0) { throw 'No se pudo iniciar sesión en GitHub.' }
}
$owner = if ($Owner) { $Owner } else { (& $gh api user --jq .login 2>$null | Out-String).Trim() }
if (-not $owner) { throw 'No pude saber tu usuario de GitHub. Pásalo con -Owner tu-usuario.' }
# With -File, PowerShell passes 'a,b,c' as one string: split it here.
$repos = @($Repos | ForEach-Object { $_ -split '[,\s]+' } | Where-Object { $_ })
if ($repos.Count -eq 0) {
    $here = (& $gh repo view --json name --jq .name 2>$null | Out-String).Trim()
    $answer = Read-Host "Repo donde guardar los secrets (Enter para '$here')"
    $repos = @(if ($answer) { $answer -split '[,\s]+' | Where-Object { $_ } } else { $here })
}
if ($repos.Count -eq 0 -or -not $repos[0]) { throw 'Dime en qué repo guardar los secrets: -Repos mi-libreria' }
Write-Host "Cuenta: $owner   Repos: $($repos -join ', ')"
$namespace = 'io.github.' + $owner.ToLower()

# 2. Llave GPG: usa una existente o crea una nueva
Write-Host "`n== Llave GPG" -ForegroundColor Cyan
$listing = & $gpg --list-secret-keys --with-colons 2>$null
$keys = @()
$current = $null
foreach ($line in $listing) {
    $f = $line.Split(':')
    if ($f[0] -eq 'sec') { $current = @{ Fpr = $null; Uid = $null }; $keys += $current }
    elseif ($f[0] -eq 'fpr' -and $current -and -not $current.Fpr) { $current.Fpr = $f[9] }
    elseif ($f[0] -eq 'uid' -and $current -and -not $current.Uid) { $current.Uid = $f[9] }
}
for ($i = 0; $i -lt $keys.Count; $i++) { Write-Host "  [$($i + 1)] $($keys[$i].Uid)  $($keys[$i].Fpr)" }
$choice = Read-Host 'Número de la llave a usar (Enter para crear una nueva)'
if ($choice) {
    $fpr = $keys[[int]$choice - 1].Fpr
} else {
    $defaultName = if (Get-Command git -ErrorAction SilentlyContinue) { (git config user.name 2>$null | Out-String).Trim() } else { '' }
    $name = Read-Host "Tu nombre para la llave (Enter para '$defaultName')"
    if (-not $name) { $name = $defaultName }
    if (-not $name) { throw 'La llave necesita un nombre.' }
    $email = Read-Host 'Correo para la llave (el mismo de GitHub)'
    Write-Host 'Ahora gpg te pide una frase de paso en una ventanita. Usa solo letras, números y espacios, y anótala.'
    & $gpg --quick-generate-key "$name <$email>" rsa4096 sign 3y
    if ($LASTEXITCODE -ne 0) { throw 'No se pudo crear la llave.' }
    $fpr = ((& $gpg --list-secret-keys --with-colons -- $email) | Where-Object { $_ -like 'fpr:*' } |
            Select-Object -Last 1).Split(':')[9]
}
if (-not $fpr) { throw 'No encontré la huella (fingerprint) de la llave.' }
Write-Host "Llave: $fpr"

Write-Host 'Publicando la llave pública en keyserver.ubuntu.com (Maven Central la busca ahí)...'
& $gpg --keyserver hkps://keyserver.ubuntu.com --send-keys $fpr
if ($LASTEXITCODE -ne 0) { throw 'No se pudo subir la llave pública al keyserver.' }

# Exporting also proves the passphrase is right: gpg refuses with a wrong one. Three tries.
$passFile = Join-Path $tmp 'GPG_PASSPHRASE'
$keyFile = Join-Path $tmp 'GPG_PRIVATE_KEY'
$privateKey = $null
for ($try = 1; $try -le 3 -and -not $privateKey; $try++) {
    $passphrase = Read-Secret 'Frase de paso de la llave GPG'
    if (-not $passphrase) { Write-Host 'La llave necesita una frase de paso.' -ForegroundColor Yellow; continue }
    Write-Exact $passFile $passphrase
    try {
        $out = Invoke-Tool $gpg ('--batch --yes --pinentry-mode loopback --passphrase-file "{0}" --armor --export-secret-keys {1}' -f $passFile, $fpr) -CaptureOutput -what 'exportar la llave'
        if ($out -match 'BEGIN PGP PRIVATE KEY BLOCK') { $privateKey = $out -replace "`r`n", "`n" }
    } catch { }
    if (-not $privateKey) {
        Write-Host "Esa frase de paso no abre la llave (intento $try de 3). Revisa mayúsculas y espacios." -ForegroundColor Yellow
    }
}
if (-not $privateKey) {
    throw 'La frase de paso no coincide con la llave. Si no la recuerdas, vuelve a correr el script y dale Enter para crear una llave nueva.'
}
Write-Exact $keyFile $privateKey
Write-Host 'Frase de paso: OK' -ForegroundColor Green

# 3. Token de Sonatype
Write-Host "`n== Token de Maven Central (central.sonatype.com/usertoken -> Generate User Token)" -ForegroundColor Cyan
$user = Read-Secret 'Usuario del token (Username)'
$pass = Read-Secret 'Contraseña del token (Password)'
if (-not $user -or -not $pass) { throw 'Faltan el usuario o la contraseña del token.' }
$auth = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes("${user}:${pass}"))
try {
    Invoke-RestMethod -ErrorAction Stop -Headers @{ Authorization = "Bearer $auth" } `
        -Uri "https://central.sonatype.com/api/v1/publisher/published?namespace=$namespace&name=check&version=0.0.0" | Out-Null
    Write-Host 'Token de Sonatype: OK' -ForegroundColor Green
} catch {
    $code = $null
    if ($_.Exception.Response) { $code = [int]$_.Exception.Response.StatusCode }
    if ($code -eq 401 -or $code -eq 403) { throw 'Sonatype rechazó el token. Genera uno nuevo y vuelve a correr el script.' }
    Write-Warning "No pude comprobar el token (respuesta $code). Sigo; si está mal, el workflow Release lo dirá."
}
Write-Exact (Join-Path $tmp 'MAVEN_CENTRAL_USERNAME') $user
Write-Exact (Join-Path $tmp 'MAVEN_CENTRAL_PASSWORD') $pass
$user = $pass = $passphrase = $privateKey = $auth = $out = $null

# 4. Secrets en cada repo: cmd.exe hands each file to gh byte for byte
Write-Host "`n== Guardando secrets en GitHub" -ForegroundColor Cyan
try {
    foreach ($repo in $repos) {
        foreach ($name in $secretNames) {
            $file = Join-Path $tmp $name
            $command = '/d /s /c ""{0}" secret set {1} -R {2}/{3} < "{4}""' -f $gh, $name, $owner, $repo, $file
            Invoke-Tool $env:ComSpec $command -what "guardar $name en $repo" | Out-Null
        }
        $saved = & $gh secret list -R "$owner/$repo" --json name --jq '.[].name'
        $missing = $secretNames | Where-Object { $saved -notcontains $_ }
        if ($missing) { throw "En $repo faltan: $($missing -join ', ')" }
        Write-Host "  OK  $repo" -ForegroundColor Green
    }
} finally {
    if (Test-Path $tmp) { Remove-Item -Recurse -Force $tmp }
}

Write-Host "`nListo. Los 4 secrets están en: $($repos -join ', ')." -ForegroundColor Green
Write-Host 'Para publicar: pon la versión en pom.xml y crea el release, por ejemplo:  gh release create v0.1.0 --generate-notes'
