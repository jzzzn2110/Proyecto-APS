# Preparación P3

## Integración en development del 1 de diciembre

Esta integración conserva el backend local, catálogo en español, roles y RF12 incorporados por el equipo a main (800c095). El GET actual es /documentos desde ServicioLocal.BASE_URL; se abre desde el menú Documentos requeridos. Ya no se usa JSONPlaceholder ni se sustituyen sus títulos en pantalla.
Se añaden el menú de gestión, historial administrativo filtrable, acciones de aprobación visibles y eliminación de cuentas de funcionarios. Las propuestas antiguas guardadas con el formato revisiones se conservan y pueden revisarse en el panel de compatibilidad. Las nuevas usan PropuestaExpediente y ReglasDocumentales.
Las secciones siguientes describen la entrega original de P3; sus referencias a JSONPlaceholder y RevisionOficialTest son históricas. Las pruebas de RF12 actuales están en PabloDocumentosTest y ReglasDocumentalesTest; las de eliminación en CrudFuncionariosTest.

## Integración GET

Inicio muestra un catálogo de documentos ficticios desde JSONPlaceholder. Es una API de prueba pública; no envía expedientes, sesiones ni datos personales.

La interfaz adapta los identificadores de prueba a nombres de ejemplo en español: Contrato laboral, Certificado de capacitación y Solicitud de permiso. No traduce los títulos del servicio ni los presenta como documentos reales. Otros identificadores se muestran como Documento de ejemplo seguido del ID. Se mantiene la consulta GET y los estados de carga, datos y error.

- Base URL: https://jsonplaceholder.typicode.com/
- Petición: GET /posts?_limit=3
- Ejemplo de respuesta: [{"id":1,"title":"Documento de ejemplo","body":"Contenido ficticio"}]
- Modelo: DocumentoRemoto; servicio: DocumentosApiService.
- Flujo: CatalogoRemoto (Compose) → CatalogoViewModel → CatalogoRepository → Retrofit.
- EstadoCatalogo distingue Cargando, Datos y Error. Error ofrece Reintentar; Datos permite actualizar.
- El servicio requiere Internet. La prueba unitaria usa MockWebServer y no necesita el servicio público.

## Perfiles

Se separan Funcionario, Administrativo, Jefatura, Recursos Humanos, Administrador del sistema y TI.
Administrador administra cuentas, configuración y respaldos; TI consulta auditoría y gestiona incidentes. Ninguno recibe permiso de lectura o descarga documental por defecto.
RRHH revisa propuestas oficiales dentro del centro configurado. Esta demo sigue trabajando con un expediente ficticio; no constituye una implementación institucional multiexpediente.

En una instalación nueva: d.herrera es Administrador del sistema; soporte.ti es TI; rrhh es Recursos Humanos.
La contraseña de demostración existente es Contraseña123#. No utilizar datos reales.
Las cuentas guardadas con el rol combinado TI y permiso usuarios.gestionar se migran a Administrador del sistema. Deben iniciar sesión nuevamente seleccionando ese rol.
En instalaciones anteriores, el administrador puede crear las cuentas separadas de RRHH y soporte. No se sobrescriben cuentas existentes.

## RF12

Guardar antecedentes oficiales o corregir metadatos registra una propuesta persistente. El expediente/documento vigente no cambia mientras esté pendiente.
El panel de revisión muestra propuesta, autor, estado y respuesta. Otro usuario de RRHH puede aprobar o rechazar con observación de 10 a 500 caracteres.
La aprobación publica la propuesta y conserva antecedentes anteriores e historial documental. El rechazo mantiene el vigente y permite enviar una nueva propuesta. Las revisiones anteriores permanecen consultables.
La revisión comprueba que los datos no hayan cambiado desde el envío. El autor no puede aprobar su propia propuesta.
El flujo de carga inicial y corrección de documentos rechazados continúa funcionando como antes.

## Pruebas

Ejecutar desde la raíz con JAVA_HOME y ANDROID_HOME configurados:

    .\gradlew.bat testDebugUnitTest assembleRelease assembleDebugAndroidTest --max-workers=2

CatalogoRepositoryTest comprueba GET, límite, conversión JSON, lista vacía, error HTTP y separación de permisos.
RevisionOficialTest verifica en Android persistencia de propuestas, conservación de datos vigentes, rechazo, reenvío, aprobación e historial.
La suite antigua de interfaz contiene referencias a TI / Admin; debe adaptarse al nuevo flujo antes de utilizarla como evidencia completa.

## Firma

La clave se guarda fuera del repositorio en Documents/APS-firma-release/aps-release.p12, alias aps-release.
password-protegida.xml contiene la contraseña protegida mediante Windows DPAPI: solo el mismo usuario en el mismo entorno puede recuperarla. No basta copiar ese XML a otro equipo; exportar y respaldar la credencial mediante un gestor seguro antes de migrar Windows.
No subir ninguno de esos archivos a Git.

scripts/firmar-release.ps1 recibe Sdk, Java y CarpetaFirma, ejecuta pruebas y compilación, firma y verifica el resultado.
La salida es app/build/outputs/apk/release/aps-release-firmado.apk.
No se debe confundir con app-release-unsigned.apk ni app-debug.apk.

## Para defender el trabajo

Explica por qué Room no reemplaza a Retrofit; identifica la base URL, el GET y su data class.
Provoca un error de conexión y demuestra el reintento.
Explica por qué conservar una versión en historial no bastaba para RF12: la versión vigente también debe permanecer sin cambios hasta aprobar.
Demuestra que TI no administra cuentas y que el administrador no puede revisar expedientes.
Muestra una prueba válida, una inválida y qué assert detectaría una regresión.
Explica la diferencia entre debug/release, keystore/alias, y firma/cifrado.
