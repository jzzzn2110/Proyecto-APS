package cl.fourpeople.aps

import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.platform.app.InstrumentationRegistry
import cl.fourpeople.aps.data.local.AuditoriaLocal
import cl.fourpeople.aps.data.local.DatosAdministracion
import cl.fourpeople.aps.data.local.DatosFuncionario
import cl.fourpeople.aps.data.local.DatosSeguridad
import cl.fourpeople.aps.data.local.DatosUsuarios
import cl.fourpeople.aps.data.local.HistorialDocumental
import cl.fourpeople.aps.data.local.PersistenciaDocumentos
import cl.fourpeople.aps.domain.model.BajaDocumental
import cl.fourpeople.aps.domain.model.CambioAdministrativo
import cl.fourpeople.aps.domain.model.DocumentoFuncionario
import cl.fourpeople.aps.domain.model.EstadoAdministracion
import cl.fourpeople.aps.domain.model.EstadoDocumento
import cl.fourpeople.aps.domain.rules.vigente
import cl.fourpeople.aps.security.ControlAcceso
import cl.fourpeople.aps.security.SesionLocal
import cl.fourpeople.aps.ui.components.BajasAdministrativas
import cl.fourpeople.aps.ui.components.HistorialAdministrativo
import cl.fourpeople.aps.ui.components.PropuestaExpedienteCard
import java.io.File
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class PabloDocumentosTest {
    @get:Rule val interfaz = createComposeRule()

    // Cada caso usa archivos y preferencias propios, sin alterar una demostración existente.
    private fun aislado(tarea: suspend (Context) -> Unit) = runBlocking {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        val id = UUID.randomUUID().toString()
        val carpeta = File(base.cacheDir, "pablo-$id").apply { mkdirs() }
        val contexto = object : ContextWrapper(base) {
            override fun getFilesDir() = carpeta
            override fun getSharedPreferences(nombre: String, modo: Int) =
                base.getSharedPreferences("$id-$nombre", modo)
        }
        val documentos = DatosFuncionario.documentos.toList()
        val administracion = DatosAdministracion.estado
        val historial = HistorialDocumental.cambios
        val eventos = AuditoriaLocal.eventosDocumentales
        try {
            DatosUsuarios.cargar(contexto)
            DatosSeguridad.cargar(contexto)
            DatosAdministracion.estado = EstadoAdministracion()
            DatosFuncionario.documentos.clear()
            HistorialDocumental.cambios = emptyList()
            AuditoriaLocal.eventosDocumentales = emptyList()
            tarea(contexto)
        } finally {
            DatosUsuarios.cargar(base)
            DatosSeguridad.cargar(base)
            DatosFuncionario.documentos.clear()
            DatosFuncionario.documentos.addAll(documentos)
            DatosAdministracion.estado = administracion
            HistorialDocumental.cambios = historial
            AuditoriaLocal.eventosDocumentales = eventos
        }
    }

    @Test fun correccionConservaVigenciaYElHistorialPersiste() = aislado { contexto ->
        val original = DocumentoFuncionario("PAB-DOC", "Curso autorizado", "Capacitación",
            "01/11/2026", EstadoDocumento.APROBADO, horas = 16)
        SesionLocal.guardar(contexto, "c.rojas", "Funcionario")
        PersistenciaDocumentos.guardar(contexto, listOf(original))
        DatosFuncionario.documentos.add(original)
        SesionLocal.guardar(contexto, "administrativo", "Administrativo")
        DatosAdministracion.corregirMetadatos(contexto, "Administrativo", original,
            original.copy(horas = 20), "Corrección de horas acreditadas")
        val pendiente = DatosFuncionario.documentos.single()
        assertEquals(16, pendiente.vigente?.horas)
        DatosAdministracion.revisar(contexto, "Administrativo", pendiente, false, "Falta acreditar las horas")
        val rechazado = PersistenciaDocumentos.cargar(contexto, emptyList()).single()
        assertEquals(16, rechazado.vigente?.horas)
        assertTrue(HistorialDocumental.cambios.any { c -> c.diferencias.any {
            it.campo == "Horas" && it.antes == "16" && it.despues == "20"
        } })
        DatosAdministracion.corregirMetadatos(contexto, "Administrativo", rechazado,
            rechazado.copy(horas = 18), "Se acredita la duración correcta")
        DatosAdministracion.revisar(contexto, "Administrativo", DatosFuncionario.documentos.single(), true, "")
        assertEquals(18, PersistenciaDocumentos.cargar(contexto, emptyList()).single().vigente?.horas)
    }

    @Test fun rrhhResuelveYConservaRevisionesAnteriores() = aislado { contexto ->
        val original = DatosAdministracion.estado.expediente
        SesionLocal.guardar(contexto, "administrativo", "Administrativo")
        DatosAdministracion.guardarExpediente(contexto, "Administrativo", original.copy(cargo = "Cargo propuesto"))
        val primera = requireNotNull(DatosAdministracion.estado.propuestaExpediente)
        assertEquals(original, DatosAdministracion.estado.expediente)
        try {
            DatosAdministracion.guardarExpediente(contexto, "Administrativo", original.copy(cargo = "Otro cargo"))
            fail("No debe reemplazarse una propuesta pendiente")
        } catch (_: IllegalArgumentException) { }
        assertEquals(primera.id, DatosAdministracion.estado.propuestaExpediente?.id)
        SesionLocal.guardar(contexto, "rrhh", "Recursos Humanos")
        DatosAdministracion.revisarExpediente(contexto, false, "Falta antecedente del cargo", primera.id)
        assertEquals(original, DatosAdministracion.estado.expediente)
        SesionLocal.guardar(contexto, "administrativo", "Administrativo")
        DatosAdministracion.guardarExpediente(contexto, "Administrativo", original.copy(cargo = "Cargo autorizado"))
        SesionLocal.guardar(contexto, "rrhh", "Recursos Humanos")
        DatosAdministracion.revisarExpediente(contexto, true, "")
        PersistenciaDocumentos.cargar(contexto, emptyList())
        assertEquals("Cargo autorizado", DatosAdministracion.estado.expediente.cargo)
        assertEquals("Rechazada", DatosAdministracion.estado.revisionesExpediente.single().estado)
        assertEquals("Aprobada", DatosAdministracion.estado.propuestaExpediente?.estado)
        assertEquals("Falta antecedente del cargo", DatosAdministracion.estado.revisionesExpediente.single().motivo)
        SesionLocal.guardar(contexto, "administrativo", "Administrativo")
        interfaz.setContent {
            CompositionLocalProvider(LocalContext provides contexto) {
                MaterialTheme { Column { PropuestaExpedienteCard(false) { _, _, _ -> } } }
            }
        }
        interfaz.onNodeWithText("Aviso de revisión: Aprobada").assertExists()
        interfaz.onNodeWithText("Aviso de revisión: Rechazada").assertExists()
    }

    @Test fun administrativoNoVeDatosSensiblesDesdeBajasNiHistorial() = aislado { contexto ->
        val sensible = DocumentoFuncionario("PAB-SENSIBLE", "LICENCIA-PRIVADA", "Licencia médica", "01/11/2026")
        DatosFuncionario.documentos.add(sensible)
        DatosAdministracion.estado = EstadoAdministracion(
            bajas = listOf(BajaDocumental(sensible.id, "rrhh", "2026-11-30T10:00:00", "MOTIVO-PRIVADO")),
            cambios = listOf(CambioAdministrativo("C-1", "rrhh", "2026-11-30T10:00:00",
                sensible.id, "RECHAZAR_DOCUMENTO", "MOTIVO-PRIVADO", "DATO-PRIVADO", "DATO-NUEVO"))
        )
        SesionLocal.guardar(contexto, "administrativo", "Administrativo")
        assertFalse(ControlAcceso.puedeVerDocumento(contexto, sensible))
        interfaz.setContent {
            CompositionLocalProvider(LocalContext provides contexto) {
                MaterialTheme { Column { BajasAdministrativas(); HistorialAdministrativo() } }
            }
        }
        interfaz.onNodeWithText("LICENCIA-PRIVADA").assertDoesNotExist()
        interfaz.onNodeWithText("MOTIVO-PRIVADO").assertDoesNotExist()
        interfaz.onNodeWithText("Antes: DATO-PRIVADO").assertDoesNotExist()
    }
}
