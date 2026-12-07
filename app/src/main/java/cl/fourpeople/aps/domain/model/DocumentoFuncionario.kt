package cl.fourpeople.aps.domain.model

enum class EstadoDocumento(val texto: String) {
    PENDIENTE("Pendiente"),
    APROBADO("Aprobado"),
    RECHAZADO("Rechazado")
}

// Representa un documento del expediente con su archivo, estado y datos de revisión.
data class DocumentoFuncionario(
    val id: String,
    val nombre: String,
    val categoria: String,
    val fecha: String,
    val estado: EstadoDocumento = EstadoDocumento.PENDIENTE,
    val vencimiento: String = "",
    val motivoRechazo: String = "",
    val archivoUri: String = "",
    val horas: Int? = null,
    // Conserva el número de versión y las copias anteriores cuando se envía una corrección.
    val version: Int = 1,
    val historial: List<DocumentoFuncionario> = emptyList()
)
