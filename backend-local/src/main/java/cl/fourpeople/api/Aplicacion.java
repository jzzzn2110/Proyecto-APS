package cl.fourpeople.api;

import java.util.List;
import java.util.Map;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@SpringBootApplication
public class Aplicacion {

    public static void main(String[] args) {
        SpringApplication.run(Aplicacion.class, args);
    }
}

record DocumentoDto(String id, String nombre, String categoria, String descripcion) {
}

@RestController
class DocumentosController {

    private static final List<DocumentoDto> DOCUMENTOS = List.of(
        new DocumentoDto("REQ-01", "Contrato y anexos", "Laboral",
            "Contrato de trabajo y sus anexos."),
        new DocumentoDto("REQ-02", "Certificados de capacitación", "Capacitación",
            "Certificados de cursos y actividades de capacitación."),
        new DocumentoDto("REQ-03", "Resoluciones y decretos", "Administrativo",
            "Actos administrativos asociados al expediente."),
        new DocumentoDto("REQ-04", "Permisos y solicitudes", "Solicitudes",
            "Documentos de respaldo de permisos y solicitudes.")
    );

    @GetMapping("/salud")
    public Map<String, String> salud() {
        return Map.of("estado", "ok", "modo", "local");
    }

    @GetMapping("/documentos")
    public List<DocumentoDto> documentos() {
        return DOCUMENTOS;
    }
}
