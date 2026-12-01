package cl.fourpeople.aps

import android.content.Context
import androidx.compose.runtime.*
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

// datos iniciales: se usan si no hay un expediente guardado.
// Durante la demostración, se cambiann estos datos desde editar expediente.
data class ExpedienteLaboral(
    val nombre: String = "Camila Rojas Soto",
    val run: String = "DEMO-CAMILA",
    val centro: String = "CESFAM Norte",
    val cargo: String = "Técnico de enfermería",
    val contrato: String = "Plazo fijo",
    val ingreso: String = "15/03/2021",
    val usuario: String = "c.rojas"
)

// Reúne los datos administrativos que se guardan juntos.
data class CambioAdministrativo(
    val id: String, val responsable: String, val fecha: String,
    val entidad: String, val accion: String, val motivo: String,
    val antes: String, val despues: String
)
// Guarda qué documento se dio de baja, quién lo hizo y el motivo.
data class BajaDocumental(
    val documentoId: String,
    val responsable: String,
    val fecha: String,
    val motivo: String
)

data class PropuestaExpediente(
    val datos: ExpedienteLaboral,
    val autor: String,
    val fecha: String,
    val estado: String = "Pendiente",
    val revisor: String = "",
    val revisadaEn: String = "",
    val motivo: String = "",
    val id: String = UUID.randomUUID().toString(),
    val anterior: ExpedienteLaboral? = null
)

data class EstadoAdministracion(
    val revisiones: List<RevisionOficial> = emptyList(),
    val expediente: ExpedienteLaboral = ExpedienteLaboral(),
    val cambios: List<CambioAdministrativo> = emptyList(),
    // Conserva el registro de los documentos dados de baja.
    val bajas: List<BajaDocumental> = emptyList(),
    val propuestaExpediente: PropuestaExpediente? = null,
    val revisionesExpediente: List<PropuestaExpediente> = emptyList()
) {
    fun registrar(entidad: String, accion: String, motivo: String, antes: String, despues: String, responsable: String) =
        copy(cambios = cambios + CambioAdministrativo(UUID.randomUUID().toString(),
            responsable, LocalDateTime.now().toString(), entidad, accion, motivo, antes, despues))
}

// Comparte el mismo expediente entre las pantallas.
object DatosAdministracion {
    // Si cambia este valor, Compose actualiza los textos que lo muestran.
    var estado by mutableStateOf(EstadoAdministracion())
        internal set
    // Evita que dos operaciones de este módulo se ejecuten al mismo tiempo.
    internal val bloqueo = Mutex()
    // Formato de las fechas: día/mes/año. Rechaza fechas que no existen.
    val formato: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/uuuu")
        .withResolverStyle(ResolverStyle.STRICT)

    // Devuelve true si el documento no está dado de baja.
    fun activo(id: String): Boolean {
        return estado.bajas.none { it.documentoId == id }
    }

    // Comprueba que el permiso corresponda al perfil de la sesión.
    private fun autorizar(contexto: Context, perfil: String, permiso: String) {
        val cuenta = ControlAcceso.exigir(contexto, permiso, expediente = true)
        require(AccesoCuentas.rolTexto(cuenta.rol) == perfil) { "El perfil no coincide con la sesión." }
    }

    // Envía los antecedentes a revisión; el expediente oficial todavía no cambia.
    suspend fun guardarExpediente(contexto: Context, perfil: String, nuevo: ExpedienteLaboral) {
        autorizar(contexto, perfil, "expedientes.editar")
        // reglas: comprueba los campos antes de guardar.
        require(nuevo.nombre.trim().length in 3..120) { "Nombre: entre 3 y 120 caracteres." }
        require(nuevo.cargo.trim().length in 3..120) { "Cargo: entre 3 y 120 caracteres." }
        require(nuevo.contrato.trim().length in 3..120) { "Contrato: entre 3 y 120 caracteres." }
        LocalDate.parse(nuevo.ingreso.trim(), formato)
        bloqueo.withLock {
            // RUN y centro no se pueden cambiar con este formulario.
            require(nuevo.run == estado.expediente.run && nuevo.centro == estado.expediente.centro && nuevo.usuario == estado.expediente.usuario) {
                "Este perfil no puede cambiar RUN ni centro."
            }
            require(estado.propuestaExpediente?.estado != "Pendiente") {
                "Ya hay una propuesta pendiente. Espera su revisión antes de enviar otra."
            }
            val datosPropuestos = nuevo.copy(
                nombre = nuevo.nombre.trim(), cargo = nuevo.cargo.trim(),
                contrato = nuevo.contrato.trim(), ingreso = nuevo.ingreso.trim())
            val autor = requireNotNull(ControlAcceso.perfil(contexto)).usuario
            // Archiva la revisión anterior; el expediente oficial todavía no cambia.
            val anteriores = estado.revisionesExpediente + listOfNotNull(estado.propuestaExpediente)
            val siguiente = estado.copy(
                propuestaExpediente = PropuestaExpediente(datosPropuestos, autor,
                    LocalDateTime.now().toString(), anterior = estado.expediente),
                revisionesExpediente = anteriores
            ).registrar(nuevo.run, "PROPONER_EXPEDIENTE", "Pendiente de revisión por RRHH",
                estado.expediente.toString(), datosPropuestos.toString(), autor)
            PersistenciaDocumentos.guardar(contexto, DatosFuncionario.documentos.toList(), siguiente)
            // Actualiza la pantalla después de guardar correctamente.
            estado = siguiente
        }
    }

    suspend fun revisarExpediente(
        contexto: Context,
        aprobar: Boolean,
        motivo: String,
        propuestaId: String? = null
    ) {
        val actor = ControlAcceso.exigir(contexto, "expedientes.validar", expediente = true)
        require(actor.rol == RolUsuario.RRHH) { "Solo RRHH puede revisar antecedentes oficiales." }
        require(aprobar || motivo.trim().length in 10..500) { "El rechazo requiere un motivo de 10 a 500 caracteres." }
        bloqueo.withLock {
            val propuesta = requireNotNull(estado.propuestaExpediente) { "No hay una propuesta." }
            require(propuestaId == null || propuesta.id == propuestaId) { "La propuesta cambió. Vuelve a abrirla." }
            require(propuesta.estado == "Pendiente") { "La propuesta ya fue revisada." }
            require(propuesta.autor != actor.usuario) { "Otro usuario de RRHH debe revisar tu propuesta." }
            if (aprobar) require(propuesta.anterior == null || propuesta.anterior == estado.expediente) {
                "Los antecedentes cambiaron. Rechaza esta propuesta y solicita una nueva."
            }
            val revisada = propuesta.copy(
                estado = if (aprobar) "Aprobada" else "Rechazada",
                revisor = actor.usuario,
                revisadaEn = LocalDateTime.now().toString(),
                motivo = if (aprobar) "Antecedentes aprobados por RRHH." else motivo.trim()
            )
            val siguiente = estado.copy(
                expediente = if (aprobar) propuesta.datos else estado.expediente,
                propuestaExpediente = revisada
            ).registrar(propuesta.datos.run,
                if (aprobar) "APROBAR_EXPEDIENTE" else "RECHAZAR_EXPEDIENTE", revisada.motivo,
                estado.expediente.toString(), propuesta.datos.toString(), actor.usuario)
            PersistenciaDocumentos.guardar(contexto, DatosFuncionario.documentos.toList(), siguiente)
            estado = siguiente
        }
    }

    // Aprobar o rechazar un documento que todavía está pendiente.
    suspend fun revisar(contexto: Context, perfil: String, original: DocumentoFuncionario,
                        aprobar: Boolean, motivo: String) {
        autorizar(contexto, perfil, "documentos.revisar")
        require(ControlAcceso.puedeVerDocumento(contexto, original)) { "Sin autorización para este documento." }
        // El rechazo necesita una explicación de 10 a 500 caracteres.
        require(aprobar || motivo.trim().length in 10..500) { "Motivo: entre 10 y 500 caracteres." }
        bloqueo.withLock {
            // Los documentos dados de baja no se pueden modificar.
            require(activo(original.id)) { "El documento está dado de baja." }
            // Comprueba que nadie haya cambiado el documento abierto.
            val actual = DatosFuncionario.documentos.firstOrNull { it.id == original.id }
            require(actual == original && actual?.estado == EstadoDocumento.PENDIENTE) {
                "El documento cambió o ya fue revisado. Vuelve a abrirlo."
            }
            // Cambia el estado y conserva el archivo y su historial.
            val nuevo = ReglasDocumentales.revisar(original, aprobar, motivo)
            // Reemplaza solo el documento con el mismo identificador.
            val lista = DatosFuncionario.documentos.map { if (it.id == original.id) nuevo else it }
            // Primero guarda en el teléfono y después actualiza la lista visible.
            val siguiente = estado.registrar(original.id,
                if (aprobar) "APROBAR_DOCUMENTO" else "RECHAZAR_DOCUMENTO",
                if (aprobar) "Documento validado" else motivo.trim(), original.toString(), nuevo.toString(), responsable = requireNotNull(ControlAcceso.perfil(contexto)).usuario)
            PersistenciaDocumentos.guardar(contexto, lista, siguiente)
            estado = siguiente
            DatosFuncionario.documentos.clear()
            DatosFuncionario.documentos.addAll(lista)
        }
    }
    suspend fun corregirMetadatos(contexto: Context, perfil: String, original: DocumentoFuncionario,
                                  propuesta: DocumentoFuncionario, motivo: String) {
        autorizar(contexto, perfil, "expedientes.editar")
        require(ControlAcceso.puedeVerDocumento(contexto, original) && ControlAcceso.puedeVerDocumento(contexto, propuesta)) { "Sin autorización para este documento." }
        require(motivo.trim().length in 10..500) { "Motivo: entre 10 y 500 caracteres." }
        require(propuesta.nombre.trim().length in 3..120) { "Nombre: entre 3 y 120 caracteres." }
        require(propuesta.categoria in listOf("Contrato", "Anexo", "Capacitación", "Resolución", "Decreto", "Licencia médica", "Antecedente sensible", "Otro")) {
            "Selecciona una categoría válida."
        }
        val fecha = LocalDate.parse(propuesta.fecha.trim(), formato)
        if (propuesta.vencimiento.isNotBlank()) {
            require(!LocalDate.parse(propuesta.vencimiento.trim(), formato).isBefore(fecha)) {
                "El vencimiento no puede ser anterior al documento."
            }
        }
        require(propuesta.categoria != "Capacitación" || (propuesta.horas ?: 0) in 1..10000) {
            "Las horas de capacitación deben estar entre 1 y 10000."
        }
        bloqueo.withLock {
            // Los documentos dados de baja no se pueden modificar.
            require(activo(original.id)) { "El documento está dado de baja." }
            require(DatosFuncionario.documentos.firstOrNull { it.id == original.id } == original) {
                "El documento cambió. Vuelve a abrirlo."
            }
            val nuevo = ReglasDocumentales.proponer(original, propuesta.copy(nombre = propuesta.nombre.trim(), categoria = propuesta.categoria,
                fecha = fecha.format(formato), vencimiento = propuesta.vencimiento.trim(),
                horas = if (propuesta.categoria == "Capacitación") propuesta.horas else null))
            val lista = DatosFuncionario.documentos.map { if (it.id == original.id) nuevo else it }
            val siguiente = estado.registrar(original.id, "CORREGIR_METADATOS", motivo.trim(),
                original.copy(historial = emptyList()).toString(), nuevo.copy(historial = emptyList()).toString(), responsable = requireNotNull(ControlAcceso.perfil(contexto)).usuario)
            PersistenciaDocumentos.guardar(contexto, lista, siguiente)
            estado = siguiente
            DatosFuncionario.documentos.clear()
            DatosFuncionario.documentos.addAll(lista)
        }
    }

    // Da de baja el documento y conserva su archivo e historial.
    suspend fun darDeBaja(
        contexto: Context,
        perfil: String,
        original: DocumentoFuncionario,
        motivo: String
    ) {
        // La baja también necesita autorización sobre el contenido del documento.
        autorizar(contexto, perfil, "documentos.baja")
        require(ControlAcceso.puedeVerDocumento(contexto, original)) { "Sin autorización para este documento." }
        val motivoLimpio = motivo.trim()
        require(motivoLimpio.length in 10..500) {
            "Motivo: entre 10 y 500 caracteres."
        }

        bloqueo.withLock {
            // Evita dar de baja el mismo documento dos veces.
            require(activo(original.id)) { "El documento ya está dado de baja." }

            // Comprueba que el documento siga siendo el que se abrió.
            val actual = DatosFuncionario.documentos.firstOrNull { it.id == original.id }
            require(actual == original) { "El documento cambió. Vuelve a abrirlo." }

            val baja = BajaDocumental(
                documentoId = original.id,
                responsable = requireNotNull(ControlAcceso.perfil(contexto)).usuario,
                fecha = LocalDateTime.now().toString(),
                motivo = motivoLimpio
            )

            // Agrega la baja y deja constancia en el historial.
            val siguiente = estado.copy(bajas = estado.bajas + baja).registrar(
                entidad = original.id,
                accion = "BAJA_DOCUMENTAL",
                motivo = motivoLimpio,
                antes = "Activo · v${original.version}",
                despues = "Baja lógica · archivo conservado"
            , responsable = requireNotNull(ControlAcceso.perfil(contexto)).usuario)

            // Conserva todos los documentos sin eliminar sus archivos.
            PersistenciaDocumentos.guardar(
                contexto,
                DatosFuncionario.documentos.toList(),
                siguiente
            )
            estado = siguiente
        }
    }
}
