# Servicio local de documentos APS

El servicio usa Spring Boot 4.0.0 y genera un JAR compatible con Java 21. Usa un JDK compatible con el Gradle Wrapper del proyecto para compilarlo. La primera compilación puede requerir acceso a Maven Central y al Gradle Plugin Portal.

Ejecuta estos comandos desde la raíz del repositorio en PowerShell:

```powershell
.\gradlew.bat -p backend-local bootJar
.\gradlew.bat -p backend-local bootRun
```

El servidor escucha en `127.0.0.1:8765`. El JAR ejecutable queda en `backend-local/build/libs/aps-documentos-local-1.1.0.jar`. Para detener el servidor, pulsa Ctrl+C en la terminal.

## Consultar la API

Mantén el servidor levantado y ejecuta en otra terminal de PowerShell:

```powershell
Invoke-RestMethod http://127.0.0.1:8765/salud
Invoke-RestMethod http://127.0.0.1:8765/documentos
```

- `GET /salud` devuelve un objeto JSON con `estado: "ok"` y `modo: "local"`.
- `GET /documentos` devuelve un arreglo JSON de cuatro requisitos ficticios. Cada elemento incluye `id` (identificador estable de `REQ-01` a `REQ-04`), `nombre`, `categoria` y `descripcion` como cadenas.
