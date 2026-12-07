package cl.fourpeople.aps

import cl.fourpeople.aps.data.remote.DocumentosApiService
import cl.fourpeople.aps.data.repository.CatalogoRepository
import cl.fourpeople.aps.domain.model.PermisosUsuario
import cl.fourpeople.aps.domain.model.RolUsuario
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.*
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class CatalogoRepositoryTest {
    private fun repository(server: MockWebServer) = CatalogoRepository(Retrofit.Builder()
        .baseUrl(server.url("/")).addConverterFactory(GsonConverterFactory.create())
        .build().create(DocumentosApiService::class.java))

    @Test fun getDocumentosConvierteJsonEnEspanol() = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setBody("""[{"id":"7","nombre":"Certificado","categoria":"Laboral","descripcion":"Ejemplo"}]"""))
            val datos = repository(server).cargar()
            assertEquals("Certificado", datos.single().nombre)
            val peticion = server.takeRequest()
            assertEquals("GET", peticion.method)
            assertEquals("/documentos", peticion.path)
        }
    }
    @Test fun respuestaVaciaNoEsError() = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setBody("[]"))
            assertTrue(repository(server).cargar().isEmpty())
        }
    }
    @Test fun errorHttpNoSeConvierteEnDatos() {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setResponseCode(503))
            assertThrows(retrofit2.HttpException::class.java) { runBlocking { repository(server).cargar() } }
        }
    }
    @Test fun administradorYTiNoRecibenAccesoDocumental() {
        assertFalse("expedientes.leer" in PermisosUsuario.disponibles(RolUsuario.ADMIN_SISTEMA))
        assertFalse("documentos.descargar" in PermisosUsuario.disponibles(RolUsuario.TI))
        assertFalse("usuarios.gestionar" in PermisosUsuario.disponibles(RolUsuario.TI))
        assertTrue("documentos.revisar" in PermisosUsuario.disponibles(RolUsuario.RRHH))
    }
}
