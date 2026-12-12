package cl.fourpeople.aps.domain.rules

import cl.fourpeople.aps.domain.model.DocumentoFuncionario
import cl.fourpeople.aps.domain.model.EstadoDocumento

// Una propuesta pendiente o rechazada no sustituye el documento oficial.
val DocumentoFuncionario.vigente: DocumentoFuncionario?
    get() = (listOf(this) + historial)
        .filter { it.estado == EstadoDocumento.APROBADO }
        .maxByOrNull { it.version }

val DocumentoFuncionario.nombreVigente: String
    get() = vigente?.nombre ?: nombre

fun DocumentoFuncionario.etiquetaVersion(numero: Int): String = when {
    vigente?.version == numero -> "v$numero · vigente aprobada"
    version == numero && estado == EstadoDocumento.PENDIENTE -> "v$numero · propuesta pendiente"
    version == numero && estado == EstadoDocumento.RECHAZADO -> "v$numero · propuesta rechazada"
    else -> "v$numero · histórica"
}

data class DiferenciaDocumental(val campo: String, val antes: String, val despues: String)

data class CambioDocumento(
    val id: String,
    val documentoId: String,
    val nombre: String,
    val autor: String,
    val rol: String,
    val fecha: String,
    val accion: String,
    val motivo: String,
    val versionAnterior: Int?,
    val versionNueva: Int,
    val diferencias: List<DiferenciaDocumental>
)

object ReglasDocumentales {
    // Reclasificar un documento no vuelve públicos sus antecedentes sensibles.
    fun esSensible(documento: DocumentoFuncionario): Boolean =
        (listOf(documento) + documento.historial).any {
            it.categoria in setOf("Licencia médica", "Antecedente sensible")
        }

    fun campos(documento: DocumentoFuncionario): Map<String, String> = linkedMapOf(
        "Nombre" to documento.nombre,
        "Categoría" to documento.categoria,
        "Fecha" to documento.fecha,
        "Vencimiento" to documento.vencimiento,
        "Horas" to (documento.horas?.toString() ?: ""),
        "Estado" to documento.estado.texto,
        "Observación" to documento.motivoRechazo,
        "Archivo" to documento.archivoUri.substringAfterLast('/'),
        "Versión" to documento.version.toString()
    )

    fun diferencias(
        anterior: DocumentoFuncionario?,
        nuevo: DocumentoFuncionario
    ): List<DiferenciaDocumental> {
        val antes = anterior?.let(::campos).orEmpty()
        return campos(nuevo).mapNotNull { (campo, valor) ->
            if (anterior != null && antes[campo] == valor) null
            else DiferenciaDocumental(campo, antes[campo].orEmpty(), valor)
        }
    }

    fun proponer(
        original: DocumentoFuncionario,
        propuesta: DocumentoFuncionario
    ): DocumentoFuncionario {
        val versiones = original.historial + original.copy(historial = emptyList())
        return propuesta.copy(
            id = original.id,
            estado = EstadoDocumento.PENDIENTE,
            motivoRechazo = "",
            version = versiones.maxOf { it.version } + 1,
            historial = versiones.distinctBy { it.version }
        )
    }

    fun revisar(
        original: DocumentoFuncionario,
        aprobar: Boolean,
        motivo: String
    ): DocumentoFuncionario {
        require(original.estado == EstadoDocumento.PENDIENTE) { "El documento ya fue revisado." }
        require(aprobar || motivo.trim().length in 10..500) {
            "El rechazo requiere un motivo de 10 a 500 caracteres."
        }
        return original.copy(
            estado = if (aprobar) EstadoDocumento.APROBADO else EstadoDocumento.RECHAZADO,
            motivoRechazo = if (aprobar) "" else motivo.trim()
        )
    }
}
