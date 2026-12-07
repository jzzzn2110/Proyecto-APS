package cl.fourpeople.aps

import cl.fourpeople.aps.data.local.PerfilesCompartidos
import cl.fourpeople.aps.domain.model.PerfilUsuario
import cl.fourpeople.aps.domain.model.PermisosUsuario
import cl.fourpeople.aps.domain.model.RolUsuario
import org.junit.Assert.*
import org.junit.Test
class SeparacionPerfilesTest {
    @Test fun administrarCuentasNoOtorgaAccesoDocumental() {
        val permisos=PermisosUsuario.predeterminados(RolUsuario.ADMIN_SISTEMA)
        assertTrue("usuarios.gestionar" in permisos);assertFalse("expedientes.leer" in permisos);assertFalse("documentos.historial" in permisos)
    }
    @Test fun soporteNoAdministraCuentasPorDefecto() {
        val permisos=PermisosUsuario.predeterminados(RolUsuario.TI)
        assertTrue("incidentes.gestionar" in permisos);assertFalse("usuarios.gestionar" in permisos);assertFalse("expedientes.leer" in permisos)
    }
    @Test fun rrhhTieneAlcanceAutorizadoYFuncionarioSigueRestringido() {
        val rrhh=PerfilUsuario("rrhh","Recursos Humanos",RolUsuario.RRHH,"Nivel central",permisos=PermisosUsuario.predeterminados(RolUsuario.RRHH))
        assertTrue(PermisosUsuario.permite(rrhh,"expedientes.leer",emptySet(),"CESFAM Sur"))
        val funcionario=PerfilesCompartidos.iniciales.first {it.rol==RolUsuario.FUNCIONARIO}
        assertFalse(PermisosUsuario.permite(funcionario,"documentos.propios",emptySet(),"CESFAM Sur","otro.usuario"))
    }
    @Test fun datosSensiblesRequierenAsignacionExpresa() {
        assertTrue("documentos.sensibles" in PermisosUsuario.disponibles(RolUsuario.RRHH))
        assertFalse("documentos.sensibles" in PermisosUsuario.predeterminados(RolUsuario.RRHH))
        assertFalse("documentos.sensibles" in PermisosUsuario.disponibles(RolUsuario.ADMINISTRATIVO))
    }
}
