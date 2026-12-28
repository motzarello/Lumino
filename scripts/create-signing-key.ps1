# Creates the key that signs the releases, outside the repository. Run it once, in a terminal.
#
# Whoever has the key and its password can publish updates of Lumino. If they are lost, nobody can.
param([string]$Folder = (Join-Path $HOME ".lumino"))

$ErrorActionPreference = "Stop"
$store = Join-Path $Folder "lumino.p12"
$properties = Join-Path $Folder "signing.properties"

foreach ($file in $store, $properties) {
    if (Test-Path -LiteralPath $file) { throw "$file already exists. Nothing was changed." }
}

$keytool = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME "bin\keytool.exe" } else { "keytool" }

function Read-Password([string]$Prompt) {
    [System.Net.NetworkCredential]::new("", (Read-Host $Prompt -AsSecureString)).Password
}

$password = Read-Password "New password, at least 12 characters"
if ($password -cnotmatch '^[!-~]{12,}$') { throw "Use at least 12 characters, without spaces or accented letters." }
if ($password -cne (Read-Password "Repeat the password")) { throw "The two passwords are different." }

New-Item -ItemType Directory -Force $Folder | Out-Null
try {
    # Through the environment: arguments can be seen by other programs.
    $env:LUMINO_NEW_PASSWORD = $password
    & $keytool -genkeypair -keystore $store -storetype PKCS12 -storepass:env LUMINO_NEW_PASSWORD `
        -alias lumino -keyalg RSA -keysize 4096 -validity 36500 -dname "CN=Lumino"
    if ($LASTEXITCODE -ne 0) { throw "keytool could not create the key." }
} finally {
    Remove-Item Env:LUMINO_NEW_PASSWORD
}

# In this format, the backslash is a special character.
$lines = "storeFile=lumino.p12", "keyAlias=lumino", "password=$($password.Replace('\', '\\'))"
[System.IO.File]::WriteAllLines($properties, [string[]]$lines)

Write-Host ""
Write-Host "Key created in $Folder"
Write-Host "Copy lumino.p12 to a safe place outside this computer, and save the password in a password manager."
