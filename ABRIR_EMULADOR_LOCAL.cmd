@echo off
setlocal
set "SDK=%ANDROID_HOME%"
if not defined SDK set "SDK=%LOCALAPPDATA%\Android\Sdk"
set "EMULADOR=%SDK%\emulator\emulator.exe"
set "AVD=Pixel_8"
if not "%~1"=="" set "AVD=%~1"
if not exist "%EMULADOR%" (
    echo No se encontro el emulador en "%SDK%". Revisa ANDROID_HOME.
    exit /b 1
)
"%EMULADOR%" -list-avds | findstr /l /x /c:"%AVD%" >nul
if errorlevel 1 (
    echo No se encontro el AVD "%AVD%". AVD disponibles:
    "%EMULADOR%" -list-avds
    exit /b 1
)
start "" "%EMULADOR%" -avd "%AVD%"
