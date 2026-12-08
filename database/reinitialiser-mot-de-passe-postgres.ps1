# Réinitialise le mot de passe de l'utilisateur "postgres" quand on l'a oublié.
# À lancer dans un PowerShell ouvert EN ADMINISTRATEUR :
#   powershell -ExecutionPolicy Bypass -File database\reinitialiser-mot-de-passe-postgres.ps1
#
# Principe :
#   1. sauvegarde pg_hba.conf (le fichier qui dit qui peut se connecter et comment)
#   2. autorise temporairement les connexions SANS mot de passe, uniquement depuis ce PC (127.0.0.1)
#   3. redémarre PostgreSQL et change le mot de passe de "postgres"
#   4. remet TOUJOURS le fichier d'origine et redémarre (même si une étape a échoué)

param(
    [string]$PgDir = "C:\Program Files\PostgreSQL\18",
    [string]$Service = "postgresql-x64-18"
)
$ErrorActionPreference = "Stop"

$isAdmin = ([Security.Principal.WindowsPrincipal][Security.Principal.WindowsIdentity]::GetCurrent()).IsInRole(
    [Security.Principal.WindowsBuiltInRole]::Administrator)
if (-not $isAdmin) {
    Write-Host "Ce script doit être lancé dans un PowerShell ouvert en administrateur (clic droit > Exécuter en tant qu'administrateur)." -ForegroundColor Red
    exit 1
}

$hba = Join-Path $PgDir "data\pg_hba.conf"
$psql = Join-Path $PgDir "bin\psql.exe"
$backup = "$hba.sauvegarde"

# Nouveau mot de passe, saisi deux fois sans s'afficher à l'écran
function Read-Secret([string]$prompt) {
    $secure = Read-Host -Prompt $prompt -AsSecureString
    $ptr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
    try { [Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr) } finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr) }
}
$new = Read-Secret "Nouveau mot de passe pour postgres"
$confirm = Read-Secret "Confirmez le mot de passe"
if ($new -ne $confirm) { Write-Host "Les deux mots de passe sont différents." -ForegroundColor Red; exit 1 }
if ($new.Length -lt 8) { Write-Host "Choisissez au moins 8 caractères." -ForegroundColor Red; exit 1 }

Copy-Item $hba $backup -Force
try {
    # Seule la ligne IPv4 locale passe en "trust" : personne d'autre que ce PC n'en profite
    $content = Get-Content $hba -Raw
    $modified = $content -replace '(?m)^(host\s+all\s+all\s+127\.0\.0\.1/32\s+)\S+', '${1}trust'
    [IO.File]::WriteAllText($hba, $modified, (New-Object Text.UTF8Encoding $false))
    Restart-Service $Service
    Start-Sleep -Seconds 3

    # Le mot de passe passe par l'entrée standard : il n'apparaît pas dans la liste des processus
    $escaped = $new -replace "'", "''"
    "ALTER USER postgres PASSWORD '$escaped';" | & $psql -h 127.0.0.1 -U postgres -d postgres -q -v ON_ERROR_STOP=1
    if ($LASTEXITCODE -ne 0) { throw "La modification du mot de passe a échoué." }
    Write-Host "Mot de passe de postgres modifié." -ForegroundColor Green
}
finally {
    Copy-Item $backup $hba -Force
    Remove-Item $backup -Force
    Restart-Service $Service
    Write-Host "Configuration de sécurité d'origine restaurée."
}
