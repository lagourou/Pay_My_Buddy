# =====================================================================
# Crée la base PostgreSQL locale et enregistre son mot de passe dans .env
#
#   powershell -ExecutionPolicy Bypass -File database\installer-base-locale.ps1
#
# psql demande le mot de passe du super-utilisateur "postgres" (choisi à l'installation
# de PostgreSQL). Le mot de passe de l'application est généré aléatoirement : il n'est
# affiché nulle part et n'est écrit que dans .env (fichier ignoré par git).
# =====================================================================
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$envFile = Join-Path $root '.env'

# Mot de passe aléatoire (générateur cryptographique), sans caractères spéciaux gênants
$bytes = New-Object byte[] 24
[System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
$password = ([Convert]::ToBase64String($bytes) -replace '[+/=]', '')

Write-Host "Connexion a PostgreSQL : saisissez le mot de passe de l'utilisateur 'postgres'."
& psql -U postgres -h localhost -v ON_ERROR_STOP=1 -v "mdp=$password" -f (Join-Path $PSScriptRoot 'creer-base-locale.sql')
if ($LASTEXITCODE -ne 0) {
    throw "La creation de la base a echoue (mot de passe 'postgres' incorrect ?)."
}

# Ajoute ou remplace DB_PASSWORD dans .env (UTF-8 sans BOM, lisible par Spring et Docker)
$lines = @()
if (Test-Path $envFile) {
    $lines = @(Get-Content $envFile | Where-Object { $_ -notmatch '^DB_PASSWORD=' })
}
$lines += "DB_PASSWORD=$password"
[System.IO.File]::WriteAllLines($envFile, [string[]]$lines, (New-Object System.Text.UTF8Encoding $false))

Write-Host "Base 'paymybuddy' prete. Mot de passe enregistre dans .env (DB_PASSWORD)."
