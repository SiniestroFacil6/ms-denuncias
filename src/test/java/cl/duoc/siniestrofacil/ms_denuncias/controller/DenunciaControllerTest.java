package cl.duoc.siniestrofacil.ms_denuncias.controller;

import cl.duoc.siniestrofacil.ms_denuncias.dto.DenunciaResponseDTO;
import cl.duoc.siniestrofacil.ms_denuncias.exception.GlobalExceptionHandler;
import cl.duoc.siniestrofacil.ms_denuncias.model.EstadoDenuncia;
import cl.duoc.siniestrofacil.ms_denuncias.service.DenunciaService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DenunciaControllerTest {

    private static final String BODY_VALIDO = """
            {"rutAsegurado":"19123456-7","patenteVehiculo":"ABCD12","descripcion":"Choque por alcance",
             "comuna":"Providencia","fotografiasUrls":["https://ejemplo.cl/fotos/1.jpg"]}
            """;

    private DenunciaService denunciaService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        denunciaService = mock(DenunciaService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new DenunciaController(denunciaService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    private DenunciaResponseDTO denuncia(EstadoDenuncia estado) {
        DenunciaResponseDTO dto = new DenunciaResponseDTO();
        dto.setId(1L);
        dto.setFolio("A1B2C3D4");
        dto.setRutAsegurado("19123456-7");
        dto.setPatenteVehiculo("ABCD12");
        dto.setDescripcion("Choque por alcance");
        dto.setComuna("Providencia");
        dto.setEstado(estado);
        dto.setFechaRegistro(LocalDateTime.of(2026, 11, 30, 22, 0));
        dto.setFotografiasUrls(List.of("https://ejemplo.cl/fotos/1.jpg"));
        return dto;
    }

    @Test
    void registrarConBodyValidoRetorna201() throws Exception {
        when(denunciaService.registrarDenuncia(any())).thenReturn(denuncia(EstadoDenuncia.PENDIENTE_ASIGNACION));

        mockMvc.perform(post("/api/v1/denuncias").contentType(MediaType.APPLICATION_JSON).content(BODY_VALIDO))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.folio").value("A1B2C3D4"))
                .andExpect(jsonPath("$.estado").value("PENDIENTE_ASIGNACION"));
    }

    @Test
    void registrarConCamposVaciosRetorna400ConDetallePorCampo() throws Exception {
        mockMvc.perform(post("/api/v1/denuncias").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rutAsegurado\":\"\",\"patenteVehiculo\":\"\",\"descripcion\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errores.rutAsegurado").exists())
                .andExpect(jsonPath("$.errores.patenteVehiculo").exists())
                .andExpect(jsonPath("$.errores.descripcion").exists());

        verifyNoInteractions(denunciaService);
    }

    @Test
    void obtenerDenunciaInexistenteRetorna404ConMensaje() throws Exception {
        when(denunciaService.obtenerPorId(99L))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Denuncia no encontrada con ID: 99"));

        mockMvc.perform(get("/api/v1/denuncias/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensaje").value("Denuncia no encontrada con ID: 99"))
                .andExpect(jsonPath("$.path").value("/api/v1/denuncias/99"));
    }

    @Test
    void actualizarEstadoValidoRetorna200() throws Exception {
        when(denunciaService.actualizarEstado(1L, EstadoDenuncia.ASIGNADA)).thenReturn(denuncia(EstadoDenuncia.ASIGNADA));

        mockMvc.perform(put("/api/v1/denuncias/1/estado").param("nuevoEstado", "ASIGNADA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ASIGNADA"));
    }

    @Test
    void actualizarConEstadoInexistenteRetorna400() throws Exception {
        mockMvc.perform(put("/api/v1/denuncias/1/estado").param("nuevoEstado", "EN_REVISION"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        verifyNoInteractions(denunciaService);
    }

    @Test
    void eliminarRetorna204() throws Exception {
        mockMvc.perform(delete("/api/v1/denuncias/1"))
                .andExpect(status().isNoContent());

        verify(denunciaService).eliminarDenuncia(anyLong());
    }
}
