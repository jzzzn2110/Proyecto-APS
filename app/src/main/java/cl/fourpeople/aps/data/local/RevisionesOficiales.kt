package cl.fourpeople.aps.data.local

import android.content.Context
import androidx.compose.material3.*
import androidx.compose.runtime.*
import cl.fourpeople.aps.domain.model.EstadoDocumento
import cl.fourpeople.aps.domain.model.RolUsuario
import cl.fourpeople.aps.security.ControlAcceso
import java.time.LocalDateTime
import kotlinx.coroutines.sync.withLock

object RevisionesOficiales {
    private val bloqueo get() = DatosAdministracion.bloqueo
    suspend fun resolver(contexto: Context, id: String, aprobar: Boolean, motivo: String) = bloqueo.withLock {
        val actor = ControlAcceso.exigir(contexto, "documentos.revisar", expediente = true)
        require(actor.rol == RolUsuario.RRHH) { "Solo RRHH puede resolver cambios oficiales." }
        require(motivo.trim().length in 10..500) { "Escribe una observación de 10 a 500 caracteres." }
        val anterior = DatosAdministracion.estado
        val revision = anterior.revisiones.first { it.id == id }
        revision.documento?.let { require(ControlAcceso.puedeVerDocumento(contexto, it)) { "Sin permiso para este documento." } }
        require(revision.estado == "Pendiente") { "La propuesta ya fue resuelta." }
        require(revision.autor != actor.usuario) { "Otro usuario de RRHH debe revisar tu propuesta." }
        var documentos = DatosFuncionario.documentos.toList()
        if (aprobar) {
            revision.expedienteAnterior?.let { require(it == anterior.expediente) { "El expediente cambió. Rechaza y solicita una nueva propuesta." } }
            revision.documentoAnterior?.let { original ->
                require(documentos.firstOrNull { it.id == original.id } == original) { "El documento cambió. Rechaza y solicita una nueva propuesta." }
                documentos = documentos.map { if (it.id == original.id) requireNotNull(revision.documento).copy(estado = EstadoDocumento.APROBADO) else it }
            }
        }
        val resuelta = revision.copy(estado = if (aprobar) "Aprobada" else "Rechazada", revisor = actor.usuario,
            fechaRevision = LocalDateTime.now().toString(), motivo = motivo.trim())
        val siguiente = anterior.copy(
            expediente = if (aprobar) revision.expediente ?: anterior.expediente else anterior.expediente,
            revisiones = anterior.revisiones.map { if (it.id == id) resuelta else it }
        ).registrar(id, resuelta.estado, motivo.trim(), revision.toString(), resuelta.toString(), actor.usuario)
        PersistenciaDocumentos.guardar(contexto, documentos, siguiente)
        DatosAdministracion.estado = siguiente
        DatosFuncionario.documentos.clear()
        DatosFuncionario.documentos.addAll(documentos)
    }
}
