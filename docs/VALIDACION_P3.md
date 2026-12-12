# Validación P3 del 30 de noviembre de 2026

Base: main abb2a12. Cambios en feat/preparacion-p3.

## Resultados comprobados

- testDebugUnitTest: 28 pruebas, 0 fallos. XML en evidencias/p3.
- assembleDebug, assembleRelease y assembleDebugAndroidTest: BUILD SUCCESSFUL.
- lintDebug: 0 errores y 38 advertencias. No se afirma que esté libre de advertencias.
- APK release firmado con clave RSA de 3072 bits; apksigner verifica firmas v2 y v3.
- Instalación de release: adb install devolvió Success en small_phone, Android API 36.1.
- Pruebas instrumentadas contra la release, con APK de pruebas firmado con la misma clave: RevisionOficialTest y ValidacionSolicitudesTest, OK (2 tests).
- Inicio de MainActivity desde la instalación: Status ok, arranque en frío.

SHA256 APK: DFFEEE7C84504CB492B88528DC23998E06AB08F23647547383B2DF574E157B4C

SHA256 certificado: c83d80b587576cc9bf3de9baa464cab2f2b620c63c335093055570e7ffa7ec09

Alias: aps-release. Keystore y contraseña protegida se mantienen fuera del repositorio.

## Alcance y límites

Las pruebas nuevas cubren la solicitud HTTP mediante servidor simulado, JSON válido y vacío, HTTP 503 y permisos separados. La prueba Android cubre RF12 con almacenamiento real: pendiente conserva vigente, rechazo conserva vigente, reenvío, aprobación e historial documental.
La prueba de fechas verifica que entradas persistidas inválidas sean rechazadas.

La primera ejecución unitaria falló porque esperaba el antiguo nombre TI / Admin para el ingreso de d.herrera. Se actualizó para comprobar rechazo del nombre antiguo e ingreso con los roles separados. La ejecución posterior pasó completa.

No se ejecutó toda la suite histórica de interfaz, que requiere adaptación al rol separado. Tampoco se afirma haber validado cámara física, todos los recorridos de respaldo, todas las pantallas o todos los dispositivos. La prueba del HTTP público desde el computador confirmó tres registros, pero las pruebas automatizadas de red usan MockWebServer.

El inicio de release y las pruebas instrumentadas se conservan como logs en evidencias/p3. Esta es una demostración académica con autenticación simulada y datos ficticios, no una entrega de producción.
