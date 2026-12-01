@echo off
setlocal
set "JAR=%~dp0backend-local\build\libs\aps-documentos-local-1.1.0.jar"
if not exist "%JAR%" (
    echo Genera el JAR desde la raiz con gradlew.bat -p backend-local bootJar.
    pause
    exit /b 1
)
set "JAVA=java.exe"
if defined JAVA_HOME set "JAVA=%JAVA_HOME%\bin\java.exe"
"%JAVA%" -jar "%JAR%"
set "RESULTADO=%ERRORLEVEL%"
if not "%RESULTADO%"=="0" pause
exit /b %RESULTADO%
