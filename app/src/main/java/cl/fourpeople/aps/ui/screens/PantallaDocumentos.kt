package cl.fourpeople.aps.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.fourpeople.aps.data.local.DatosAdministracion
import cl.fourpeople.aps.data.local.DatosFuncionario
import cl.fourpeople.aps.domain.model.EstadoDocumento
import cl.fourpeople.aps.domain.rules.etiquetaVersion
import cl.fourpeople.aps.domain.rules.nombreVigente
import cl.fourpeople.aps.domain.rules.vigente
import cl.fourpeople.aps.security.ControlAcceso
import cl.fourpeople.aps.ui.components.AccesoDenegado
import cl.fourpeople.aps.ui.components.DescargarDocumento
import cl.fourpeople.aps.ui.components.RegistrarConsulta
import cl.fourpeople.aps.ui.components.VistaPreviaDocumento
import cl.fourpeople.aps.ui.navigation.NavegacionFuncionario

private val VerdeDocumentos = Color(0xFF115D55)

@Composable
// Vista del funcionario: consulta documentos y sus versiones.
fun PantallaDocumentos(
    onVolver: () -> Unit,
    onNavegar: (String) -> Unit,
    documentoInicialId: String? = null
) {
    val contextoAcceso = androidx.compose.ui.platform.LocalContext.current
    if (!ControlAcceso.puede(contextoAcceso, "documentos.propios", propio = true)) {
        AccesoDenegado(onVolver)
        return
    }

    var mostrarCarga by rememberSaveable {
        mutableStateOf(false)
    }

    // Un ID de edición distingue una corrección de la carga de un documento nuevo.
    var editandoId by rememberSaveable {
        mutableStateOf<String?>(null)
    }

    var busqueda by rememberSaveable {
        mutableStateOf("")
    }

    var categoria by rememberSaveable {
        mutableStateOf("Todos")
    }

    var seleccionadoId by rememberSaveable(documentoInicialId) {
        mutableStateOf(documentoInicialId)
    }

    val seleccionado = DatosFuncionario.documentosActivos.firstOrNull {
        it.id == seleccionadoId
    }

    // Combina categoría y texto para filtrar la lista.
    val visibles = DatosFuncionario.documentosActivos.filter {
        (categoria == "Todos" || it.categoria == categoria) &&
                it.nombre.contains(
                    busqueda.trim(),
                    ignoreCase = true
                )
    }

    // Abre el formulario y, al guardar, restablece los filtros para mostrar el resultado.
    if (mostrarCarga) {
        PantallaCargaDocumento(
            onVolver = {
                mostrarCarga = false
                editandoId = null
            },
            onGuardado = {
                mostrarCarga = false
                busqueda = ""
                categoria = "Todos"
                seleccionadoId = editandoId
                editandoId = null
            },
            documentoId = editandoId
        )
        return
    }

    BackHandler(onBack = onVolver)

    Scaffold(
        containerColor = Color(0xFFF5F7F4),
        bottomBar = { NavegacionFuncionario("documentos", onNavegar) }
    ) { espacio ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(espacio)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Mis documentos",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )

                Button(
                    onClick = {
                        editandoId = null
                        mostrarCarga = true
                    }
                ) {
                    Text(
                        text = "+",
                        fontSize = 24.sp
                    )
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = Color.White
                ),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        // Muestra el nombre que guardó Administrativo.
                        text = DatosAdministracion.estado.expediente.nombre,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        // Identificador ficticio compartido con el expediente.
                        text = "RUN ${DatosAdministracion.estado.expediente.run} · ficticio",
                        color = Color.Gray,
                        fontSize = 12.sp
                    )

                    HorizontalDivider()

                    Text(
                        // Estos datos vienen del expediente compartido.
                        text = "Centro: ${DatosAdministracion.estado.expediente.centro}",
                        color = VerdeDocumentos
                    )

                    Text(
                        text = "Cargo: ${DatosAdministracion.estado.expediente.cargo}",
                        fontSize = 13.sp
                    )

                    Text(
                        text = "Contrato: ${DatosAdministracion.estado.expediente.contrato}",
                        fontSize = 13.sp
                    )

                    Text(
                        text = "Ingreso: ${DatosAdministracion.estado.expediente.ingreso}",
                        fontSize = 13.sp
                    )
                }
            }

            OutlinedTextField(
                value = busqueda,
                onValueChange = {
                    busqueda = it
                },
                label = {
                    Text("Buscar documento")
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "Todos",
                    "Contrato",
                    "Anexo",
                    "Capacitación",
                    "Resolución",
                    "Decreto",
                    "Otro"
                ).forEach { opcion ->
                    FilterChip(
                        selected = categoria == opcion,
                        onClick = {
                            categoria = opcion
                        },
                        label = {
                            Text(opcion)
                        },
                        shape = RoundedCornerShape(24.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VerdeDocumentos,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            if (visibles.isEmpty()) {
                Text(
                    text = "No hay documentos que coincidan con la búsqueda.",
                    color = Color.Gray
                )
            }

            visibles.forEach { documento ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            seleccionadoId = documento.id
                        },
                    colors = CardDefaults.cardColors(
                        containerColor = Color.White
                    ),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = documento.nombre,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp
                            )

                            Text(
                                text = "${documento.fecha} · ${documento.categoria} · v${documento.version}",
                                color = Color.Gray,
                                fontSize = 12.sp
                            )
                        }

                        EtiquetaEstado(documento.estado)
                    }
                }
            }
        }
    }

    // Al abrir un documento, muestra su detalle y versiones anteriores.
    seleccionado?.let { documento ->
        // Permite consultar versiones anteriores sin reemplazar la versión vigente del documento.
        var versionVista by rememberSaveable(documento.id, documento.version) {
            mutableIntStateOf(documento.vigente?.version ?: documento.version)
        }
        val vista = if (versionVista == documento.version) {
            documento
        } else {
            documento.historial.firstOrNull { it.version == versionVista } ?: documento
        }

        AlertDialog(
            onDismissRequest = { seleccionadoId = null },
            title = { Text(documento.nombreVigente) },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 440.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    RegistrarConsulta(vista)
                    Text("Identificador: ${documento.id}", fontSize = 12.sp)
                    Text(
                        documento.etiquetaVersion(vista.version),
                        fontWeight = FontWeight.Bold
                    )

                    if (documento.historial.isNotEmpty()) {
                        Text("Propuesta: ${documento.etiquetaVersion(documento.version)}")
                        Text("Historial de versiones", fontWeight = FontWeight.SemiBold)
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            (listOf(documento) + documento.historial
                                .sortedByDescending { it.version }).forEach { version ->
                                FilterChip(
                                    selected = versionVista == version.version,
                                    onClick = { versionVista = version.version },
                                    label = {
                                        Text(
                                            documento.etiquetaVersion(version.version)
                                        )
                                    }
                                )
                            }
                        }
                    }

                    EtiquetaEstado(vista.estado)
                    key(vista.version) {
                        // La vista previa muestra el archivo de la versión seleccionada.
                        VistaPreviaDocumento(uri = vista.archivoUri)
                        DescargarDocumento(vista)
                    }
                    Text("Nombre: ${vista.nombre}")
                    Text("Categoría: ${vista.categoria}")
                    Text("Fecha: ${vista.fecha}")
                    if (vista.vencimiento.isNotBlank()) {
                        Text("Vencimiento: ${vista.vencimiento}")
                    }
                    vista.horas?.let { Text("Horas de capacitación: $it") }
                    if (vista.estado == EstadoDocumento.RECHAZADO) {
                        Text("Motivo del rechazo", fontWeight = FontWeight.Bold)
                        Text(vista.motivoRechazo, color = Color(0xFFA52D26))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { seleccionadoId = null }) {
                    Text("Cerrar")
                }
            },
            dismissButton = {
                // Solo ofrece reenviar una corrección cuando la versión vigente está rechazada.
                if (documento.estado == EstadoDocumento.RECHAZADO) {
                    TextButton(
                        onClick = {
                            editandoId = documento.id
                            seleccionadoId = null
                            mostrarCarga = true
                        }
                    ) {
                        Text("Corregir documento")
                    }
                }
            }
        )
    }
}

@Composable
private fun EtiquetaEstado(estado: EstadoDocumento) {
    val (fondo, texto) = when (estado) {
        EstadoDocumento.PENDIENTE ->
            Color(0xFFFFEED0) to Color(0xFF8B5200)

        EstadoDocumento.APROBADO ->
            Color(0xFFDDEFE6) to VerdeDocumentos

        EstadoDocumento.RECHAZADO ->
            Color(0xFFF9E1DD) to Color(0xFFA52D26)
    }

    Text(
        text = estado.texto,
        color = texto,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .background(
                fondo,
                RoundedCornerShape(20.dp)
            )
            .padding(
                horizontal = 9.dp,
                vertical = 5.dp
            )
    )
}
