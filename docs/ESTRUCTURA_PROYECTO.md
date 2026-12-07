# Dónde está cada parte del proyecto

La organización sigue las responsabilidades de las actividades IT3/IT4 y de la aclaración P3: Compose, ViewModel, Repository, Retrofit, persistencia y pruebas. Las guías describen ese flujo, pero no imponen nombres de carpetas: los siguientes son una convención del equipo para localizar el código.

## Carpetas del repositorio

| Carpeta | Contenido |
| --- | --- |
| `app/` | Aplicación Android. Es el módulo que se ejecuta desde Android Studio. |
| `backend-local/` | Servicio opcional Spring Boot para el GET del catálogo. Las operaciones locales de la app no requieren iniciarlo. |
| `docs/` | Arquitectura, preparación de la defensa, validaciones y evidencias históricas. |
| `scripts/` | Herramientas de firma. Los accesos `.cmd` de la raíz mantienen su ubicación para no romper sus rutas. |
| `gradle/` | Configuración del Wrapper y JVM. |

Las carpetas `build`, `.gradle`, `.kotlin` y las configuraciones locales del IDE son generadas. No representan capas del código ni deben copiarse para instalar la app en otro PC.

## Código Kotlin

Dentro de `app/src/main/java/cl/fourpeople/aps/`:

```text
MainActivity.kt          Entrada, sesión y navegación principal
data/
  local/                 JSON, Room, archivos, auditoría y respaldos
  remote/                DTO, DocumentosApiService y ServicioLocal (Retrofit)
  repository/            CatalogoRepository y SolicitudesRepository
domain/
  model/                 Datos compartidos: usuarios, documentos y administración
  rules/                 Reglas de documentos y solicitudes
security/                Sesión, control de acceso y bloqueo compartido
ui/
  screens/               Pantallas Compose de los distintos perfiles
  components/            Formularios, acciones y vistas reutilizables
  navigation/            Barra de navegación del funcionario
  state/                 EstadoCatalogo: Cargando, Datos y Error
  viewmodel/             ViewModels y creación del ViewModel de solicitudes
  theme/                 Colores, tipografía y tema
```

Los paquetes Kotlin corresponden a sus carpetas. `MainActivity` conserva su nombre completo y el identificador de aplicación sigue siendo `cl.fourpeople.aps`.

## Recorridos para estudiar

- **GET:** `ui/screens/PantallaCatalogoRemoto.kt` → `ui/viewmodel/CatalogoViewModel.kt` → `data/repository/CatalogoRepository.kt` → `data/remote/DocumentosApiService.kt`. La URL está en `data/remote/ServicioLocal.kt`; el JSON se convierte en `DocumentoRemotoDto`. La pantalla observa `ui/state/EstadoCatalogo.kt`.
- **CRUD de solicitudes:** pantallas y `ui/components/AccionesSolicitud.kt` → `ui/viewmodel/SolicitudesViewModel.kt` → `data/repository/SolicitudesRepository.kt` → `data/local/SolicitudesRoom.kt`. Este último contiene entidad, DAO y base Room; `DatosSolicitudes.kt` conserva el JSON para respaldos.
- **Permisos:** `security/ControlAcceso.kt`, `domain/model/ModelosUsuarios.kt` y `ModelosIncidentes.kt` contienen las comprobaciones y contratos existentes.
- **RF12:** `data/local/Administracion.kt`, `domain/rules/ReglasDocumentales.kt` y las pantallas de gestión. `RevisionesOficiales.kt` mantiene la compatibilidad con propuestas antiguas.
- **Funcionarios:** `ui/screens/PantallaUsuarios.kt` y `data/local/DatosUsuarios.kt` implementan la gestión de cuentas y eliminación.

Es una reorganización del MVP, no una conversión completa a una arquitectura nueva. Los flujos antiguos aún usan almacenes compartidos `Datos*`; no todos pasan por ViewModel/Repository. Los dos flujos del temario (catálogo y solicitudes) sí tienen sus capas en archivos separados.

## Por qué existen main, test y androidTest

Estas tres carpetas son conjuntos de fuentes estándar de Android, no tres copias de la aplicación:

- `app/src/main`: código y recursos de la app instalada.
- `app/src/test`: pruebas JUnit que se ejecutan en el PC, sin dispositivo.
- `app/src/androidTest`: pruebas que necesitan Android, un emulador o teléfono.

Se conservan los paquetes de las pruebas para mantener sus identificadores de ejecución; sus imports apuntan a la nueva estructura. Los nombres de archivos JSON, las tablas y versión de Room y el formato de respaldo no se modifican.

## Verificación

Desde la raíz: `./gradlew testDebugUnitTest assembleDebug assembleDebugAndroidTest` (en Windows, `./gradlew.bat`). Para ejecutar pruebas de dispositivo: `./gradlew connectedDebugAndroidTest`, con un dispositivo de pruebas disponible. Los informes históricos conservan los nombres y rutas de su momento; para localizar código actual, usar este índice.

Validación de esta reorganización, 7 de diciembre de 2026: compilaciones debug y androidTest correctas; 38 pruebas unitarias aprobadas. Tras instalar ambos APK actualizados en `small_phone`, pasaron 7 pruebas de instrumentación: `CrudFuncionariosTest`, `PabloDocumentosTest`, `ValidacionSolicitudesTest` y `UsuariosRespaldoTest`. Estas últimas incluyen restauración de JSON/adjuntos y sincronización de Room. No se ejecutó la suite completa de interfaz ni se generó una nueva release firmada en esta revisión.
