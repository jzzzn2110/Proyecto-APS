param(
    [Parameter(Mandatory=$true)][string]$Sdk,
    [Parameter(Mandatory=$true)][string]$Java,
    [Parameter(Mandatory=$true)][string]$CarpetaFirma
)
$ErrorActionPreference = 'Stop'
$repositorio = Split-Path $PSScriptRoot -Parent
$env:JAVA_HOME = $Java
$env:ANDROID_HOME = $Sdk
Push-Location $repositorio
try {
    & .\gradlew.bat testDebugUnitTest assembleRelease --max-workers=2 --console=plain
    if ($LASTEXITCODE -ne 0) { throw 'Fallaron compilación o pruebas' }
    $secreto = Import-Clixml (Join-Path $CarpetaFirma 'password-protegida.xml')
    $env:APS_SIGN_PASSWORD = [Net.NetworkCredential]::new('', $secreto).Password
    $firmador = Join-Path $Sdk 'build-tools/36.0.0/apksigner.bat'
    $salida = Join-Path $repositorio 'app/build/outputs/apk/release/aps-release-firmado.apk'
    & $firmador sign --ks (Join-Path $CarpetaFirma 'aps-release.p12') --ks-key-alias aps-release --ks-pass env:APS_SIGN_PASSWORD --key-pass env:APS_SIGN_PASSWORD --out $salida 'app/build/outputs/apk/release/app-release-unsigned.apk'
    if ($LASTEXITCODE -ne 0) { throw 'Falló la firma' }
    & $firmador verify --verbose --print-certs $salida
    if ($LASTEXITCODE -ne 0) { throw 'Falló la verificación de firma' }
    Get-FileHash $salida
} finally {
    Remove-Item Env:APS_SIGN_PASSWORD -ErrorAction SilentlyContinue
    Pop-Location
}
