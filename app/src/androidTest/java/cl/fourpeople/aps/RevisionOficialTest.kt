package cl.fourpeople.aps

import android.content.ContextWrapper
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.util.UUID

class RevisionOficialTest {
    @Test fun propuestaRechazoReenvioYAprobacionConservanVigenteEHistorial() = runBlocking {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        val carpeta = File(base.cacheDir, "rf12-${UUID.randomUUID()}").apply { mkdirs() }
        val contexto = object : ContextWrapper(base) {
            override fun getFilesDir() = carpeta
            override fun getSharedPreferences(nombre: String, modo: Int) = base.getSharedPreferences("rf12-$nombre", modo)
        }
        val inicial = DatosAdministracion.estado
        val docs = DatosFuncionario.documentos.toList()
        try {
            DatosAdministracion.estado = EstadoAdministracion()
            val vigente = DatosAdministracion.estado.expediente
            SesionLocal.guardar(contexto, "administrativo", "Administrativo")
            DatosAdministracion.guardarExpediente(contexto, "Administrativo", vigente.copy(nombre = "Nombre propuesto"))
            assertEquals(vigente, DatosAdministracion.estado.expediente)
            PersistenciaDocumentos.cargar(contexto, emptyList())
            assertEquals(vigente, DatosAdministracion.estado.expediente)
            val primera = DatosAdministracion.estado.revisiones.single()
            SesionLocal.guardar(contexto, "rrhh", "Recursos Humanos")
            RevisionesOficiales.resolver(contexto, primera.id, false, "Falta antecedente de respaldo")
            assertEquals(vigente, DatosAdministracion.estado.expediente)
            assertEquals("Rechazada", DatosAdministracion.estado.revisiones.single().estado)
            SesionLocal.guardar(contexto, "administrativo", "Administrativo")
            DatosAdministracion.guardarExpediente(contexto, "Administrativo", vigente.copy(nombre = "Nombre corregido"))
            SesionLocal.guardar(contexto, "rrhh", "Recursos Humanos")
            RevisionesOficiales.resolver(contexto, DatosAdministracion.estado.revisiones.last().id, true, "Antecedentes validados por RRHH")
            assertEquals("Nombre corregido", DatosAdministracion.estado.expediente.nombre)
            assertEquals(2, DatosAdministracion.estado.revisiones.size)
            val documento = DocumentoFuncionario("OFICIAL", "Contrato original", "Contrato", "01/11/2026", EstadoDocumento.APROBADO)
            DatosFuncionario.documentos.clear()
            DatosFuncionario.documentos.add(documento)
            SesionLocal.guardar(contexto, "administrativo", "Administrativo")
            DatosAdministracion.corregirMetadatos(contexto, "Administrativo", documento, documento.copy(nombre = "Contrato corregido"), "Corrección del título del contrato")
            assertEquals(documento, DatosFuncionario.documentos.single())
            SesionLocal.guardar(contexto, "rrhh", "Recursos Humanos")
            RevisionesOficiales.resolver(contexto, DatosAdministracion.estado.revisiones.last().id, true, "Título verificado con el original")
            assertEquals("Contrato corregido", DatosFuncionario.documentos.single().nombre)
            assertEquals(documento, DatosFuncionario.documentos.single().historial.single())
        } finally {
            DatosAdministracion.estado = inicial
            DatosFuncionario.documentos.clear(); DatosFuncionario.documentos.addAll(docs)
            SesionLocal.limpiar(contexto)
        }
    }
}
