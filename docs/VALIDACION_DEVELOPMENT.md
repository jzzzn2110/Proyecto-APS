# Validación de la integración en development

Fecha: 1 de diciembre de 2026.

Se integraron las mejoras de preparación P3 sobre main (800c095), conservando el catálogo en español del backend local, la separación de perfiles y el flujo RF12 del equipo. La entrega incorpora el menú de encabezado, filtros horizontales, acciones de aprobación accesibles, historial administrativo separado con filtros y eliminación de funcionarios existentes o recién creados. Las revisiones antiguas se conservan por compatibilidad.

## Comprobaciones realizadas

- `testDebugUnitTest`: 38 pruebas, cero fallos y cero errores. Incluye GET `/documentos` con MockWebServer, roles, reglas documentales, solicitudes, usuarios y auditoría.
- `assembleDebug` y `assembleDebugAndroidTest`: compilación correcta.
- Instrumentación en emulator-5554: 5 pruebas correctas (`CrudFuncionariosTest`, `PabloDocumentosTest`, `ValidacionSolicitudesTest`). Se comprobaron CRUD de funcionarios, revisión documental y validación de solicitudes.
- `assembleRelease`: compilación correcta y comprobaciones lint vital superadas.
- APK release firmado: verificación correcta con esquemas v2 y v3, clave RSA de 3072 bits. La clave y su contraseña permanecen fuera del repositorio.

SHA-256 del certificado: `c83d80b587576cc9bf3de9baa464cab2f2b620c63c335093055570e7ffa7ec09`.

SHA-256 del APK generado: `CABA2F198F20F3EB7E6080BE107C460C353B861DD91987378D547DEE03A5C1DF`.

El APK se genera en `app/build/outputs/apk/release/aps-release-firmado.apk` mediante `scripts/firmar-release.ps1`. No se versionan APK ni secretos. La instrumentación se ejecutó sobre la variante debug; la verificación de release acredita compilación y firma, no una prueba manual completa de todas sus pantallas. Las evidencias de `docs/evidencias/p3` corresponden a la validación histórica anterior, no a esta integración. Para usar el catálogo real es necesario iniciar el backend local y configurar su acceso desde el dispositivo según la documentación del proyecto.
