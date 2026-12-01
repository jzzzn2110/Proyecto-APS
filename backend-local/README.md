# Servicio local de documentos APS

El servicio usa Spring Boot 4.0.0 y genera un JAR compatible con Java 21. Usa un JDK compatible con el Gradle Wrapper del proyecto para compilarlo. La primera compilación puede requerir acceso a Maven Central y al Gradle Plugin Portal.

Ejecuta estos comandos desde la raíz del repositorio en PowerShell:

```powershell
.\gradlew.bat -p backend-local bootJar
.\gradlew.bat -p backend-local bootRun
```

El servidor escucha en `127.0.0.1:8765`. El JAR ejecutable queda en `backend-local/build/libs/aps-documentos-local-1.1.0.jar`. Para detener el servidor, pulsa Ctrl+C en la terminal.
