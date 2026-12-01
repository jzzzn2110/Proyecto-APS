# Arquitectura y ejecución local de APS

## Ejecutar la demostración

1. Ejecuta `ABRIR_PROYECTO_LOCAL.cmd` para localizar la raíz del repositorio. En Android Studio, elige **Open** y selecciona esa carpeta. Sincroniza Gradle con el SDK 37 y una JVM 25 para el daemon del proyecto Android.
2. Desde la raíz, genera el JAR actualizado con `.\gradlew.bat -p backend-local bootJar`. Ejecuta `INICIAR_SERVIDOR_LOCAL.cmd` y deja la consola abierta. El JAR requiere Java 21 o superior. Cuando aparezca `Started Aplicacion`, comprueba `http://127.0.0.1:8765/salud` si necesitas confirmar que el servicio responde. Detén el servidor con Ctrl+C.
3. Ejecuta `ABRIR_EMULADOR_LOCAL.cmd` o inicia el AVD desde Device Manager. En el equipo de Benja se usó **Pixel 8 API 37.1**, con nombre de AVD `Pixel_8`. Android asigna el puerto. El script admite otro nombre de AVD como primer argumento. Ambos accesos que usan el SDK lo buscan en `ANDROID_HOME` o en `%LOCALAPPDATA%\Android\Sdk`.
4. Tras el paso de firma de la entrega, genera el APK de release y ejecuta `INSTALAR_APK_LOCAL.cmd`. Por defecto instala `app\build\outputs\apk\release\app-release.apk` en `Pixel_8`. Para probar antes de que esté firmada la release, compila la variante debug con `.\gradlew.bat :app:assembleDebug` y ejecuta `.\INSTALAR_APK_LOCAL.cmd "app\build\outputs\apk\debug\app-debug.apk"`.
5. Abre **APS** (`cl.fourpeople.aps`), entra como Camila con el perfil Funcionario y abre **Historial documental** y **Documentos requeridos**. Si ejecutaste la app desde Android Studio, habilita el puente con `adb -e reverse tcp:8765 tcp:8765` antes de consultar el catálogo. Usa el ADB del SDK si el comando no está disponible en el PATH.

El instalador verifica el nombre del AVD, configura el puente y usa `adb install -r` para conservar sus datos. Si hay varios emuladores, consulta `adb devices` y pasa la ruta del APK, el nombre del AVD y el serial, por ejemplo `emulator-5554` si es el que aparece en la lista. Si las firmas difieren, usa un AVD de pruebas separado. La instalación puede fallar y el script conserva los datos existentes.

## Flujos de datos

- **Catálogo REST.** La pantalla Compose observa el `StateFlow` de `CatalogoViewModel`. `CatalogoRepository` consulta Retrofit, valida los campos y los identificadores, y devuelve los documentos a la pantalla. Spring Boot escucha en `127.0.0.1:8765` y expone `GET /salud` y `GET /documentos`. ADB redirige el puerto del emulador al equipo. La consulta muestra carga, datos o error con opción de reintentar. Los cuatro registros ficticios vienen del servidor y la app los mantiene en memoria.
- **Solicitudes.** Compose invoca `SolicitudesViewModel`. `SolicitudesRepository` valida las operaciones y coordina Room (`aps.sqlite`) con `solicitudes_funcionario.json`, que se usa para el respaldo. El DAO expone un flujo observable. Al restaurar un respaldo, Room se sincroniza con el conjunto restaurado.
- **Documentos e historial.** Los documentos, sus versiones y el historial se guardan juntos mediante `PersistenciaDocumentos`. Los archivos adjuntos quedan en el almacenamiento privado de Android. Una propuesta pendiente o rechazada conserva la última versión aprobada como vigente. El historial filtra los registros según el acceso del perfil y permite abrir las diferencias registradas.
- **Cuentas y alcance.** Las cuentas, incidentes y respaldos se gestionan en la app con datos ficticios. La autenticación y la autorización son locales. El servidor ofrece un catálogo de lectura para la demostración. El MVP opera con un expediente ficticio y almacenamiento por instalación.

## Maquetas

[Menú, historial y catálogo](diseno/navegacion-local.png) · [Versión SVG](diseno/navegacion-local.svg)
