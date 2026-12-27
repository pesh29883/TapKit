# Run on the Windows signing machine after gradlew.bat assembleRelease.
[CmdletBinding()]
param([switch]$InitializeKey)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$version = (Get-Content -Raw (Join-Path $root 'version.properties') | ConvertFrom-StringData).versionName
if ($version -notmatch '^\d+\.\d+\.\d+$') { throw 'Invalid version.properties' }
$tools = Join-Path $env:ANDROID_HOME 'build-tools\35.0.0'
$keytool = Join-Path $env:JAVA_HOME 'bin\keytool.exe'
$signer = Join-Path $tools 'apksigner.bat'
$unsigned = Join-Path $root 'app\build\outputs\apk\release\app-release-unsigned.apk'
foreach ($file in @($keytool, $signer, $unsigned)) {
    if (!(Test-Path -LiteralPath $file)) { throw "Missing $file" }
}
$store = Join-Path $root '.signing\tapkit.p12'
$secret = Join-Path $root '.signing\pass.dpapi'
$out = Join-Path $root "dist\TapKit-$version.apk"
New-Item -ItemType Directory -Force -Path (Split-Path $out) | Out-Null
try {
    if ($InitializeKey) {
        if ((Test-Path -LiteralPath $store) -or (Test-Path -LiteralPath $secret)) {
            throw 'Existing signing files found. Run without -InitializeKey.'
        }
        New-Item -ItemType Directory -Force -Path (Split-Path $store) | Out-Null
        $bytes = New-Object byte[] 32
        $rng = [Security.Cryptography.RandomNumberGenerator]::Create()
        try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
        $env:TAPKIT_SIGN_PASS = [Convert]::ToBase64String($bytes)
        ConvertTo-SecureString $env:TAPKIT_SIGN_PASS -AsPlainText -Force |
            ConvertFrom-SecureString | Set-Content -Encoding ASCII -LiteralPath $secret
        & $keytool -genkeypair -storetype PKCS12 -keystore $store -alias tapkit -keyalg RSA -keysize 3072 -validity 10000 -dname 'CN=TapKit' -storepass:env TAPKIT_SIGN_PASS -keypass:env TAPKIT_SIGN_PASS
        if ($LASTEXITCODE) { throw 'Release key generation failed' }
    } else {
        $secure = Get-Content -LiteralPath $secret | ConvertTo-SecureString
        $env:TAPKIT_SIGN_PASS = [System.Net.NetworkCredential]::new('', $secure).Password
    }
    & $signer sign --ks $store --ks-key-alias tapkit --ks-pass env:TAPKIT_SIGN_PASS --key-pass env:TAPKIT_SIGN_PASS --v4-signing-enabled false --out $out $unsigned
    if ($LASTEXITCODE) { throw 'Signing failed' }
} finally {
    $env:TAPKIT_SIGN_PASS = $null
}
& $signer verify --verbose --print-certs $out
if ($LASTEXITCODE) { throw 'Signature verification failed' }
& (Join-Path $tools 'zipalign.exe') -c 4 $out
if ($LASTEXITCODE) { throw 'APK alignment verification failed' }
$hash = (Get-FileHash -Algorithm SHA256 -LiteralPath $out).Hash.ToLowerInvariant()
"$hash  $(Split-Path $out -Leaf)" | Set-Content -LiteralPath "$out.sha256" -Encoding ASCII
Write-Output $out
