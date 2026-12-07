package cl.fourpeople.aps

import cl.fourpeople.aps.domain.model.DocumentoFuncionario
import cl.fourpeople.aps.domain.model.EstadoDocumento
import cl.fourpeople.aps.domain.rules.DiferenciaDocumental
import cl.fourpeople.aps.domain.rules.ReglasDocumentales
import cl.fourpeople.aps.domain.rules.vigente
import org.junit.Assert.*
import org.junit.Test

class ReglasDocumentalesTest {
    private val aprobada = DocumentoFuncionario(
        "DOC-1", "Curso original", "Capacitación", "01/11/2026",
        EstadoDocumento.APROBADO, horas = 16
    )

    @Test fun propuestaConservaLaVersionAprobada() {
        val propuesta = ReglasDocumentales.proponer(aprobada, aprobada.copy(horas = 20))
        assertEquals(aprobada, propuesta.vigente)
        assertEquals(2, propuesta.version)
        assertEquals(EstadoDocumento.PENDIENTE, propuesta.estado)
    }

    @Test fun rechazoYReenvioConservanLasVersionesYElMotivo() {
        val pendiente = ReglasDocumentales.proponer(aprobada, aprobada.copy(horas = 20))
        val rechazada = ReglasDocumentales.revisar(pendiente, false, "Falta acreditar las horas")
        val reenvio = ReglasDocumentales.proponer(rechazada, rechazada.copy(horas = 18))
        assertEquals(aprobada, reenvio.vigente)
        assertEquals(3, reenvio.version)
        assertEquals(2, reenvio.historial.size)
        assertTrue(reenvio.historial.any { it.motivoRechazo == "Falta acreditar las horas" })
    }

    @Test fun aprobarPublicaLaNuevaVersion() {
        val pendiente = ReglasDocumentales.proponer(aprobada, aprobada.copy(horas = 20))
        val publicada = ReglasDocumentales.revisar(pendiente, true, "")
        assertEquals(2, publicada.vigente?.version)
        assertEquals(20, publicada.vigente?.horas)
        assertEquals(16, publicada.historial.single().horas)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rechazoSinMotivoNoSeAdmite() {
        ReglasDocumentales.revisar(aprobada.copy(estado = EstadoDocumento.PENDIENTE), false, "")
    }

    @Test fun diferenciasIncluyenSoloLosCamposModificados() {
        assertEquals(
            listOf(DiferenciaDocumental("Horas", "16", "20")),
            ReglasDocumentales.diferencias(aprobada, aprobada.copy(horas = 20))
        )
    }

    @Test fun cambiarCategoriaNoDesprotegeUnaVersionSensible() {
        val sensible = aprobada.copy(categoria = "Licencia médica")
        val reclasificada = ReglasDocumentales.proponer(sensible, sensible.copy(categoria = "Otro"))
        assertTrue(ReglasDocumentales.esSensible(reclasificada))
        assertFalse(ReglasDocumentales.esSensible(aprobada))
    }
}
