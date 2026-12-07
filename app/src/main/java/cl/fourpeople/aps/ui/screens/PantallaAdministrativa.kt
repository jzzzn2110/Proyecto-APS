package cl.fourpeople.aps.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.fourpeople.aps.data.local.DatosAdministracion
import cl.fourpeople.aps.data.local.DatosFuncionario
import cl.fourpeople.aps.data.local.DatosSolicitudes
import cl.fourpeople.aps.domain.model.EstadoDocumento
import cl.fourpeople.aps.security.ControlAcceso
import cl.fourpeople.aps.ui.components.AccesoDenegado
import cl.fourpeople.aps.ui.components.BajasAdministrativas
import cl.fourpeople.aps.ui.components.DescargarDocumento
import cl.fourpeople.aps.ui.components.EditorMetadatos
import cl.fourpeople.aps.ui.components.PanelRevisiones
import cl.fourpeople.aps.ui.components.PropuestaExpedienteCard
import cl.fourpeople.aps.ui.components.RegistrarConsulta
import cl.fourpeople.aps.ui.components.VistaPreviaDocumento
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// pantalla: aquí se cambian títulos, botones y distribución visual.
@Composable
fun PantallaAdministrativa(perfil: String, onSalir: () -> Unit) {
    val contextoAcceso = androidx.compose.ui.platform.LocalContext.current
    var mostrandoLog by rememberSaveable { mutableStateOf(false) }
    var menuAbierto by remember { mutableStateOf(false) }
    if (!ControlAcceso.puede(contextoAcceso, "expedientes.leer", expediente = true)) {
        AccesoDenegado(onSalir)
        return
    }

    if (mostrandoLog) { PantallaLogAdministrativo { mostrandoLog = false }; return }
    // Jefatura usa su propia pantalla para revisar solicitudes.
    if (perfil == "Jefatura") {
        PantallaJefatura(
            perfil = perfil,
            onSalir = onSalir
        )
        return
    }

    var viendoHistorial by rememberSaveable { mutableStateOf(false) }
    if (viendoHistorial) { PantallaHistorialDocumental { viendoHistorial = false }; return }
    var revisandoSolicitudes by rememberSaveable { mutableStateOf(false) }
    if (revisandoSolicitudes) { PantallaJefatura(perfil) { revisandoSolicitudes = false }; return }
    var mostrandoCarga by rememberSaveable { mutableStateOf(false) }
    if (mostrandoCarga) {
        PantallaCargaDocumento(onVolver = { mostrandoCarga = false }, onGuardado = { mostrandoCarga = false })
        return
    }
    // Contexto de Android: permite acceder al almacenamiento de la app.
    val contexto = LocalContext.current.applicationContext

    // Permite iniciar tareas de guardado desde los botones.
    val alcance = rememberCoroutineScope()

    // Lo que el usuario escribió en el buscador.
    var busqueda by rememberSaveable { mutableStateOf("") }
    var filtroCategoria by rememberSaveable { mutableStateOf("Todas") }
    var filtroEstado by rememberSaveable { mutableStateOf("Todos") }

    // Documento abierto. null significa que no hay ninguno seleccionado.
    var documentoId by rememberSaveable { mutableStateOf<String?>(null) }

    // Abre o cierra el formulario de antecedentes laborales.
    var editandoExpediente by rememberSaveable { mutableStateOf(false) }

    // Explicación que se guarda cuando se rechaza un documento.
    // Abre la confirmación y pide el motivo de la baja.
    var confirmandoBaja by rememberSaveable { mutableStateOf(false) }
    var editandoMetadatos by rememberSaveable { mutableStateOf(false) }
    var motivo by rememberSaveable { mutableStateOf("") }

    // Mientras guarda, deshabilita los botones principales.
    var ocupado by remember { mutableStateOf(false) }

    // Mensaje para explicar por qué no se pudo guardar.
    var error by remember { mutableStateOf<String?>(null) }

    // Mensaje de confirmación después del guardado.
    var mensaje by remember { mutableStateOf<String?>(null) }

    // Usa los datos compartidos; no crea otra lista de documentos.
    val expediente = DatosAdministracion.estado.expediente
    val documento = DatosFuncionario.documentosActivos.filter { ControlAcceso.puedeVerDocumento(contexto, it) }.firstOrNull { it.id == documentoId }

    // Los botones usan esta función para guardar y mostrar errores.
    fun ejecutar(tarea: suspend () -> Unit) {
        if (ocupado) return
        ocupado = true; error = null; mensaje = null
        alcance.launch {
            try {
                // Completa el guardado aunque se recree la pantalla.
                withContext(NonCancellable) { tarea() }
                documentoId = null; editandoExpediente = false; editandoMetadatos = false; confirmandoBaja = false
                mensaje = "Cambios guardados en este dispositivo."
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) { error = e.message ?: "No se pudo guardar."
            } finally { ocupado = false }
        }
    }

    // inicio de la vista: títulos y contenido de la pantalla principal.
    Scaffold { espacio ->
        Column(Modifier.fillMaxSize().padding(espacio).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Gestión · $perfil", modifier = Modifier.weight(1f), fontSize = 25.sp, fontWeight = FontWeight.Bold)
                Box {
                    IconButton(onClick = { menuAbierto = true }, enabled = !ocupado,
                        modifier = Modifier.semantics { contentDescription = "Opciones de gestión" }) {
                        Text("⋮", fontSize = 28.sp)
                    }
                    DropdownMenu(expanded = menuAbierto, onDismissRequest = { menuAbierto = false }) {
                        DropdownMenuItem(text = { Text("Ver historial / log") }, enabled = !ocupado,
                            onClick = { menuAbierto = false; mostrandoLog = true })
                        DropdownMenuItem(text = { Text("Cerrar sesión") }, enabled = !ocupado,
                            onClick = { menuAbierto = false; onSalir() })
                    }
                }
            }
            Text("Demostración local · un expediente ficticio")
            if (ControlAcceso.puedeCargar(contexto)) {
                OutlinedButton(onClick = { mostrandoCarga = true }) { Text("Cargar documento al expediente") }
            }
            if (puedeConsultarHistorial(contexto)) {
                OutlinedButton(onClick = { viendoHistorial = true }) { Text("Historial documental") }
            }
            if (perfil == "Recursos Humanos") {
                OutlinedButton(onClick = { revisandoSolicitudes = true }) { Text("Revisar solicitudes del personal") }
            }
            PropuestaExpedienteCard(ocupado) { id, aprobar, razon ->
                ejecutar { DatosAdministracion.revisarExpediente(contexto, aprobar, razon, id) }
            }
            if (DatosAdministracion.estado.revisiones.isNotEmpty()) PanelRevisiones()
            // En este primer avance, Jefatura tiene una vista provisional.
            if (perfil == "Jefatura") {
                Text("Solicitudes recibidas: ${DatosSolicitudes.estado.solicitudes.size}")
                Text("La resolución de solicitudes se incorpora en el cuarto avance.")
            } else {
                OutlinedTextField(value = busqueda, onValueChange = { busqueda = it },
                    label = { Text("Buscar expediente por nombre, RUN o centro") }, modifier = Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Todas", "Contrato", "Capacitación", "Anexo").forEach { opcion ->
                        FilterChip(selected = filtroCategoria == opcion, onClick = { filtroCategoria = opcion }, label = { Text(opcion, maxLines = 1) })
                    }
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Todos", "Pendiente", "Aprobado", "Rechazado").forEach { opcion ->
                        FilterChip(selected = filtroEstado == opcion, onClick = { filtroEstado = opcion }, label = { Text(opcion, maxLines = 1) })
                    }
                }
                // Busca por nombre, RUN ficticio o centro.
                val coincide = listOf(expediente.nombre, expediente.run, expediente.centro)
                    .any { it.contains(busqueda.trim(), ignoreCase = true) }
                if (!coincide) Text("No hay expedientes que coincidan.") else {
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(expediente.nombre, fontWeight = FontWeight.Bold)
                            Text("${expediente.run} · ${expediente.centro}")
                            Text("${expediente.cargo} · ${expediente.contrato}")
                            Text("Ingreso: ${expediente.ingreso}")
                            Button(enabled = ControlAcceso.puede(contexto, "expedientes.editar", expediente = true), onClick = { editandoExpediente = true; error = null }) { Text("Editar expediente") }
                        }
                    }
                    // Dibuja una tarjeta por cada documento del funcionario.
                    DatosFuncionario.documentosActivos.filter { ControlAcceso.puedeVerDocumento(contexto, it) }.filter { item ->
                        (filtroCategoria == "Todas" || item.categoria == filtroCategoria) &&
                            (filtroEstado == "Todos" || item.estado.texto == filtroEstado)
                    }.forEach { item ->
                        Card(Modifier.fillMaxWidth().testTag("documento-admin-${item.id}")) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(item.nombre, fontWeight = FontWeight.Bold)
                                Text("${item.categoria} · ${item.estado.texto} · v${item.version}")
                                Button(onClick = { documentoId = item.id; motivo = ""; error = null; editandoMetadatos = false }) { Text("Abrir documento") }
                            }
                        }
                    }
                    if (DatosFuncionario.documentosActivos.filter { ControlAcceso.puedeVerDocumento(contexto, it) }.none { item ->
                            (filtroCategoria == "Todas" || item.categoria == filtroCategoria) &&
                                (filtroEstado == "Todos" || item.estado.texto == filtroEstado)
                        }) Text("No hay documentos con los filtros seleccionados.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (perfil == "Administrativo") {
                BajasAdministrativas()
            }
            mensaje?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
            if (!editandoExpediente && documento == null) error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }

    // formulario: permite editar los campos laborales autorizados.
    if (editandoExpediente) {
        // Estos valores son un borrador: se guardan al pulsar Guardar expediente.
        var nombre by rememberSaveable { mutableStateOf(expediente.nombre) }
        var cargo by rememberSaveable { mutableStateOf(expediente.cargo) }
        var contrato by rememberSaveable { mutableStateOf(expediente.contrato) }
        var ingreso by rememberSaveable { mutableStateOf(expediente.ingreso) }
        AlertDialog(onDismissRequest = { if (!ocupado) editandoExpediente = false },
            title = { Text("Proponer cambios de antecedentes") },
            text = {
                Column(Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("RUN y centro se conservan: ${expediente.run} · ${expediente.centro}")
                    Text("Los cambios se publican después de la revisión de RRHH.")
                    OutlinedTextField(nombre, { nombre = it }, label = { Text("Nombre del funcionario") }, enabled = !ocupado)
                    OutlinedTextField(cargo, { cargo = it }, label = { Text("Cargo") }, enabled = !ocupado)
                    OutlinedTextField(contrato, { contrato = it }, label = { Text("Contrato") }, enabled = !ocupado)
                    OutlinedTextField(ingreso, { ingreso = it }, label = { Text("Ingreso DD/MM/AAAA") }, enabled = !ocupado)
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(onClick = { ejecutar {
                    DatosAdministracion.guardarExpediente(contexto, perfil,
                        expediente.copy(nombre = nombre, cargo = cargo, contrato = contrato, ingreso = ingreso))
                } }, enabled = !ocupado) { Text("Enviar propuesta") }
            },
            dismissButton = { TextButton(onClick = { editandoExpediente = false }, enabled = !ocupado) { Text("Cancelar") } })
    }

    // Detalle: muestra el archivo y permite aprobarlo o rechazarlo.
    documento?.let { original ->
        val puedeRevisar = original.estado == EstadoDocumento.PENDIENTE &&
            ControlAcceso.puede(contexto, "documentos.revisar", expediente = true)
        if (confirmandoBaja) {
            AlertDialog(onDismissRequest = { if (!ocupado) confirmandoBaja = false },
                title = { Text("Dar de baja: ${original.nombre}") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Se ocultará de la vista habitual. Su archivo y sus versiones se conservan.")
                        OutlinedTextField(motivo, { motivo = it }, label = { Text("Motivo de la baja") }, enabled = !ocupado)
                        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    }
                },
                confirmButton = { TextButton(onClick = { ejecutar {
                    DatosAdministracion.darDeBaja(contexto, perfil, original, motivo)
                } }, enabled = !ocupado) { Text("Confirmar baja") } },
                dismissButton = { TextButton(onClick = { confirmandoBaja = false }, enabled = !ocupado) { Text("Cancelar") } })
        } else if (editandoMetadatos) EditorMetadatos(original, ocupado, error,
            onGuardar = { propuesta, razon -> ejecutar {
                DatosAdministracion.corregirMetadatos(contexto, perfil, original, propuesta, razon)
            } }, onVolver = { editandoMetadatos = false })
        else AlertDialog(onDismissRequest = { if (!ocupado) documentoId = null },
            title = { Text(original.nombre) },
            text = {
                Column(Modifier.heightIn(max = 430.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    RegistrarConsulta(original)
                    Text("${original.categoria} · ${original.fecha} · ${original.estado.texto}")
                    if (puedeRevisar) {
                        OutlinedTextField(motivo, { motivo = it }, label = { Text("Motivo del rechazo") },
                            supportingText = { Text("Solo para rechazar: entre 10 y 500 caracteres.") },
                            modifier = Modifier.fillMaxWidth(), enabled = !ocupado)
                    } else if (original.estado == EstadoDocumento.PENDIENTE) {
                        Text("Tu cuenta no tiene permiso para aprobar o rechazar documentos.")
                    }
                    original.horas?.let { Text("Horas: $it") }
                    VistaPreviaDocumento(original.archivoUri)
                    DescargarDocumento(original)
                    // Los botones de revisión solo aparecen para documentos pendientes.
                    OutlinedButton(onClick = { editandoMetadatos = true; error = null }, enabled = !ocupado && ControlAcceso.puede(contexto, "expedientes.editar", expediente = true)) {
                        Text("Corregir metadatos")
                    }
                    OutlinedButton(onClick = { confirmandoBaja = true; motivo = ""; error = null }, enabled = !ocupado && ControlAcceso.puede(contexto, "documentos.baja", expediente = true)) {
                        Text("Dar de baja")
                    }
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    if (ocupado) LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (puedeRevisar) {
                        Button(modifier = Modifier.fillMaxWidth(), enabled = !ocupado,
                            onClick = { ejecutar { DatosAdministracion.revisar(contexto, perfil, original, true, "") } }) {
                            Text("Aprobar")
                        }
                        OutlinedButton(modifier = Modifier.fillMaxWidth(),
                            enabled = !ocupado && motivo.trim().length in 10..500,
                            onClick = { ejecutar { DatosAdministracion.revisar(contexto, perfil, original, false, motivo) } }) {
                            Text("Rechazar")
                        }
                    }
                    TextButton(modifier = Modifier.fillMaxWidth(), onClick = { documentoId = null }, enabled = !ocupado) { Text("Cerrar") }
                }
            })
    }
}
