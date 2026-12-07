package cl.fourpeople.aps

import android.content.ContextWrapper
import androidx.test.platform.app.InstrumentationRegistry
import cl.fourpeople.aps.data.local.DatosUsuarios
import cl.fourpeople.aps.domain.model.AccesoCuentas
import cl.fourpeople.aps.domain.model.PerfilUsuario
import cl.fourpeople.aps.domain.model.PermisosUsuario
import cl.fourpeople.aps.domain.model.RolUsuario
import cl.fourpeople.aps.security.SesionLocal
import java.io.File
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class CrudFuncionariosTest {
    @Test fun crearLeerEditarEliminarYRecargarFuncionarios(): Unit = runBlocking {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        val sufijo = UUID.randomUUID().toString()
        val carpeta = File(base.cacheDir, "crud-$sufijo").apply { mkdirs() }
        val contexto = object : ContextWrapper(base) {
            override fun getFilesDir() = carpeta
            override fun getSharedPreferences(nombre: String, modo: Int) = base.getSharedPreferences("crud-$sufijo-$nombre", modo)
        }
        try {
            DatosUsuarios.cargar(contexto)
            SesionLocal.guardar(contexto, "d.herrera", "Administrador del sistema")
            val nueva = PerfilUsuario("prueba.crud", "Funcionario de prueba", RolUsuario.FUNCIONARIO, "CESFAM Norte",
                permisos = PermisosUsuario.predeterminados(RolUsuario.FUNCIONARIO))
            DatosUsuarios.guardarUsuario(contexto, null, nueva)
            DatosUsuarios.cargar(contexto)
            assertEquals(nueva, DatosUsuarios.estado.usuarios.first { it.usuario == nueva.usuario })
            val editada = nueva.copy(nombre = "Funcionario actualizado")
            DatosUsuarios.guardarUsuario(contexto, nueva, editada)
            DatosUsuarios.cargar(contexto)
            assertEquals(editada, DatosUsuarios.estado.usuarios.first { it.usuario == nueva.usuario })
            DatosUsuarios.eliminarFuncionario(contexto, editada, "Eliminación de prueba nueva")
            val existente = DatosUsuarios.estado.usuarios.first { it.usuario == "c.rojas" }
            DatosUsuarios.eliminarFuncionario(contexto, existente, "Eliminación de prueba existente")
            DatosUsuarios.cargar(contexto)
            assertFalse(DatosUsuarios.estado.usuarios.any { it.usuario in setOf(nueva.usuario, existente.usuario) })
            assertEquals(2, DatosUsuarios.estado.auditoria.count { it.accion == "Eliminó funcionario" })
            assertNotNull(AccesoCuentas.errorIngreso(existente.usuario, "Contraseña123#", "Funcionario", emptySet()))
            assertThrows(IllegalArgumentException::class.java) { runBlocking { DatosUsuarios.guardarUsuario(contexto, null, nueva) } }
            val admin = DatosUsuarios.estado.usuarios.first { it.usuario == "d.herrera" }
            assertThrows(IllegalArgumentException::class.java) { runBlocking { DatosUsuarios.eliminarFuncionario(contexto, admin, "Intento de eliminar administrador") } }
            Unit
        } finally {
            SesionLocal.limpiar(contexto)
            DatosUsuarios.cargar(base)
        }
    }
}
