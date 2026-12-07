package cl.fourpeople.aps

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.fourpeople.aps.data.local.DatosAdministracion
import cl.fourpeople.aps.data.local.DatosFuncionario
import cl.fourpeople.aps.data.local.DatosSeguridad
import cl.fourpeople.aps.data.local.DatosSolicitudes
import cl.fourpeople.aps.data.local.DatosUsuarios
import cl.fourpeople.aps.data.local.PersistenciaDocumentos
import cl.fourpeople.aps.data.local.RespaldoLocal
import cl.fourpeople.aps.domain.model.AccesoCuentas
import cl.fourpeople.aps.security.ControlAcceso
import cl.fourpeople.aps.security.SesionLocal
import cl.fourpeople.aps.ui.components.AccesoDenegado
import cl.fourpeople.aps.ui.screens.MenuProyecto
import cl.fourpeople.aps.ui.screens.PantallaAdministrativa
import cl.fourpeople.aps.ui.screens.PantallaAuditoria
import cl.fourpeople.aps.ui.screens.PantallaAvisos
import cl.fourpeople.aps.ui.screens.PantallaCatalogoRemoto
import cl.fourpeople.aps.ui.screens.PantallaDocumentos
import cl.fourpeople.aps.ui.screens.PantallaHistorialDocumental
import cl.fourpeople.aps.ui.screens.PantallaInicio
import cl.fourpeople.aps.ui.screens.PantallaNuevaSolicitud
import cl.fourpeople.aps.ui.screens.PantallaSolicitudEnviada
import cl.fourpeople.aps.ui.screens.PantallaSolicitudes
import kotlinx.coroutines.CancellationException

// coloresS: se pueden cambiar estos valores para ajustar la apariencia.
private val VerdeAps = Color(0xFF115D55)
private val FondoAps = Color(0xFFF5F7F4)

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    primary = VerdeAps,
                    onPrimary = Color.White,
                    background = FondoAps,
                    surface = Color.White
                )
            ) {
                // Indica si se está mostrando una sesión de demostración.
                var sesionIniciada by rememberSaveable {
                    mutableStateOf(false)
                }

                // Recuerda el perfil elegido al ingresar.
                var perfilActual by rememberSaveable { mutableStateOf("Funcionario") }
                var usuarioActual by rememberSaveable { mutableStateOf("") }

                // Indica qué pantalla del funcionario se muestra.
                var pantallaActual by rememberSaveable {
                    mutableStateOf("inicio")
                }

                // Estos identificadores permiten abrir desde un aviso el documento o la solicitud correspondiente.
                var documentoObjetivo by rememberSaveable { mutableStateOf<String?>(null) }
                var solicitudObjetivo by rememberSaveable { mutableStateOf<String?>(null) }
                // Al cambiar de sección, limpia la selección anterior para no abrir un detalle equivocado.
                val navegar: (String) -> Unit = { destino ->
                    documentoObjetivo = null
                    solicitudObjetivo = null
                    pantallaActual = destino
                }

                // Mantiene la vista de carga hasta recuperar los datos; si falla, permite reintentar.
                var preparado by remember {
                    mutableStateOf(false)
                }

                var errorCarga by remember {
                    mutableStateOf<String?>(null)
                }

                var intento by remember {
                    mutableIntStateOf(0)
                }

                // al iniciar carga del teléfono los documentos y las solicitudes.
                LaunchedEffect(intento) {
                    preparado = false
                    errorCarga = null

                    try {
                        RespaldoLocal.recuperarPendiente(applicationContext)
                        DatosUsuarios.cargar(applicationContext)
                        val guardados = PersistenciaDocumentos.cargar(
                            applicationContext,
                            DatosFuncionario.documentos.toList()
                        )

                        DatosFuncionario.documentos.clear()
                        DatosFuncionario.documentos.addAll(guardados)

                        PersistenciaDocumentos.guardar(applicationContext, guardados)
                        DatosSolicitudes.cargar(applicationContext)
                        DatosSeguridad.cargar(applicationContext)
                        preparado = true
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        errorCarga = e.message
                            ?: "No se pudo abrir el expediente."
                    }
                }

                LaunchedEffect(preparado, sesionIniciada, usuarioActual, DatosSeguridad.estado.bloqueadas, DatosUsuarios.estado.usuarios) {
                    if (preparado && sesionIniciada && (usuarioActual in DatosSeguridad.estado.bloqueadas || ControlAcceso.perfil(applicationContext)?.activa != true)) {
                        sesionIniciada = false
                        SesionLocal.limpiar(applicationContext)
                        navegar("inicio")
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = FondoAps
                ) {
                    Column(Modifier.fillMaxSize()) {
                        if (preparado && sesionIniciada) {
                            MenuProyecto(
                                onHistorial = { navegar("historialDocumental") },
                                onCatalogo = { navegar("catalogoRemoto") }
                            )
                        }
                        Box(Modifier.weight(1f).fillMaxWidth()) {
                            if (!preparado) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .safeDrawingPadding()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    val mensaje = errorCarga

                                    if (mensaje == null) {
                                        CircularProgressIndicator()

                                        Spacer(Modifier.height(16.dp))

                                        Text("Cargando expediente…")
                                    } else {
                                        Text(
                                            mensaje,
                                            color = MaterialTheme.colorScheme.error
                                        )

                                        Spacer(Modifier.height(16.dp))

                                        Button(
                                            onClick = { intento++ }
                                        ) {
                                            Text("Reintentar")
                                        }
                                    }
                                }
                            } else if (sesionIniciada && pantallaActual == "historialDocumental") {
                                PantallaHistorialDocumental(onVolver = { navegar("inicio") })
                            } else if (sesionIniciada && pantallaActual == "catalogoRemoto") {
                                PantallaCatalogoRemoto(onVolver = { navegar("inicio") })
                            } else if (sesionIniciada && perfilActual in listOf("Administrador del sistema", "TI / Ciberseguridad")) {
                                // Los permisos del perfil técnico determinan las acciones de auditoría disponibles.
                                PantallaAuditoria(onRestaurado = {
                                    sesionIniciada = false
                                    SesionLocal.limpiar(applicationContext)
                                    preparado = false
                                    intento++
                                    android.widget.Toast.makeText(applicationContext, "Respaldo restaurado. Inicia sesión nuevamente.", android.widget.Toast.LENGTH_LONG).show()
                                }) {
                                    sesionIniciada = false
                                    SesionLocal.limpiar(applicationContext)
                                    navegar("inicio")
                                }
                            } else if (sesionIniciada && perfilActual != "Funcionario") {
                                PantallaAdministrativa(perfilActual) {
                                    sesionIniciada = false
                                    SesionLocal.limpiar(applicationContext)
                                    navegar("inicio")
                                }
                            } else if (sesionIniciada && ControlAcceso.perfil(applicationContext)?.let {
                                    it.usuario != DatosAdministracion.estado.expediente.usuario || it.centro != DatosAdministracion.estado.expediente.centro
                                } == true) {
                                AccesoDenegado {
                                    sesionIniciada = false
                                    SesionLocal.limpiar(applicationContext)
                                    navegar("inicio")
                                }
                            } else if (sesionIniciada) {
                                // Selecciona la pantalla del funcionario y conecta sus botones mediante callbacks.
                                when (pantallaActual) {
                                    "documentos" -> PantallaDocumentos(
                                        onVolver = { navegar("inicio") },
                                        onNavegar = navegar,
                                        documentoInicialId = documentoObjetivo
                                    )
                                    "solicitudes" -> PantallaSolicitudes(
                                        onNavegar = navegar,
                                        onNueva = { navegar("nuevaSolicitud") },
                                        solicitudInicialId = solicitudObjetivo
                                    )
                                    "nuevaSolicitud" -> PantallaNuevaSolicitud(
                                        onVolver = { navegar("solicitudes") },
                                        onEnviada = { id ->
                                            solicitudObjetivo = id
                                            pantallaActual = "solicitudEnviada"
                                        }
                                    )
                                    "solicitudEnviada" -> PantallaSolicitudEnviada(
                                        id = solicitudObjetivo,
                                        onVerSolicitudes = { pantallaActual = "solicitudes" },
                                        onInicio = { navegar("inicio") }
                                    )
                                    "avisos" -> PantallaAvisos(
                                        onNavegar = navegar,
                                        onAbrir = { aviso ->
                                            // El grupo del aviso determina qué sección abrir y qué registro dejar seleccionado.
                                            if (aviso.grupo == "DOCUMENTOS") {
                                                documentoObjetivo = aviso.destinoId
                                                pantallaActual = "documentos"
                                            } else {
                                                solicitudObjetivo = aviso.destinoId
                                                pantallaActual = "solicitudes"
                                            }
                                        }
                                    )
                                    else -> PantallaInicio(
                                        onCerrarSesion = {
                                            sesionIniciada = false
                                            SesionLocal.limpiar(applicationContext)
                                            navegar("inicio")
                                        },
                                        onAbrirDocumentos = { navegar("documentos") },
                                        onNuevaSolicitud = { navegar("nuevaSolicitud") },
                                        onNavegar = navegar
                                    )
                                }
                            } else {
                                PantallaLogin(
                                    // El login devuelve el perfil seleccionado
                                    onIngresar = { perfil, usuario ->
                                        perfilActual = perfil
                                        usuarioActual = usuario
                                        SesionLocal.guardar(applicationContext, usuario = usuario, rol = perfil)
                                        pantallaActual = "inicio"
                                        sesionIniciada = true
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
// login de prueba: aquí están el formulario y la validación de las cuentas ficticias.
private fun PantallaLogin(onIngresar: (String, String) -> Unit) {
    // Conserva lo escrito en el formulario cuando Android recrea la pantalla.
    var usuario by rememberSaveable {
        mutableStateOf("")
    }

    var clave by rememberSaveable {
        mutableStateOf("")
    }

    var rol by rememberSaveable {
        mutableStateOf("Funcionario")
    }

    var error by rememberSaveable {
        mutableStateOf<String?>(null)
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .safeDrawingPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Spacer(Modifier.height(20.dp))

            Box(
                modifier = Modifier
                    .size(60.dp)
                    .background(
                        VerdeAps,
                        RoundedCornerShape(18.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "APS",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                text = "CORPORACIÓN MUNICIPAL DE QUILPUÉ · SALUD",
                color = VerdeAps,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold
            )

            Text(
                text = "Expediente Digital",
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = "Tus documentos laborales en un solo lugar, " +
                        "seguros y siempre disponibles.",
                color = Color(0xFF6E7772)
            )

            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = usuario,
                onValueChange = {
                    usuario = it
                    error = null
                },
                label = { Text("Usuario") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = clave,
                onValueChange = {
                    clave = it
                    error = null
                },
                label = { Text("Contraseña") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = "Rol simulado (solo para el MVP)",
                fontWeight = FontWeight.SemiBold
            )

            // Los nombres deben coincidir con AccesoCuentas.rolTexto: seleccionar un perfil
            // en el login no cambia los permisos guardados de la cuenta.
            listOf(
                listOf("Funcionario", "Administrativo"),
                listOf("Jefatura", "Recursos Humanos"),
                listOf("Administrador del sistema", "TI / Ciberseguridad")
            ).forEach { fila ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    fila.forEach { opcion ->
                        FilterChip(
                            selected = rol == opcion,
                            onClick = {
                                rol = opcion
                                error = null
                            },
                            label = {
                                Text(
                                    text = opcion,
                                    fontSize = 12.sp
                                )
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(24.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = VerdeAps,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
            }

            error?.let { mensaje ->
                Text(
                    text = mensaje,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(Modifier.height(20.dp))

            Button(
                onClick = {
                    val problema = AccesoCuentas.errorIngreso(usuario, clave, rol, DatosSeguridad.estado.bloqueadas)
                    if (problema == null) onIngresar(rol, usuario.trim()) else error = problema
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = "Ingresar",
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                text = "Autenticación simulada. Se utilizan " +
                        "exclusivamente datos ficticios.",
                color = Color(0xFF6E7772),
                fontSize = 12.sp
            )
        }
    }
}
