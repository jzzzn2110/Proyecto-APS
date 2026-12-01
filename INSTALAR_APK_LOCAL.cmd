@echo off
setlocal
set "SDK=%ANDROID_HOME%"
if not defined SDK set "SDK=%LOCALAPPDATA%\Android\Sdk"
set "ADB=%SDK%\platform-tools\adb.exe"
set "APK=%~dp0app\build\outputs\apk\release\app-release.apk"
set "AVD=Pixel_8"
if not "%~1"=="" set "APK=%~f1"
if not "%~2"=="" set "AVD=%~2"
set "DESTINO=-e"
if not "%~3"=="" set "DESTINO=-s %~3"
if not exist "%ADB%" (
    echo No se encontro ADB en "%SDK%". Revisa ANDROID_HOME.
    exit /b 1
)
if not exist "%APK%" (
    echo No se encontro "%APK%". Genera el APK o indica su ruta como primer argumento.
    exit /b 1
)
"%ADB%" %DESTINO% emu avd name | findstr /l /x /c:"%AVD%" >nul
if errorlevel 1 (
    echo No se pudo confirmar el AVD "%AVD%". Abre ese AVD o indica su nombre y serial.
    exit /b 1
)
"%ADB%" %DESTINO% reverse tcp:8765 tcp:8765
if errorlevel 1 exit /b 1
"%ADB%" %DESTINO% install -r "%APK%"
if errorlevel 1 (
    echo Fallo la instalacion. Revisa el mensaje de ADB y la firma del APK instalado.
    exit /b 1
)
