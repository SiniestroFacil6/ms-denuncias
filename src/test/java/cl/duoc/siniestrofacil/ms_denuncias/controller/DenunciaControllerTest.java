package cl.duoc.siniestrofacil.ms_denuncias.controller;

import cl.duoc.siniestrofacil.ms_denuncias.dto.DenunciaRequestDTO;
import cl.duoc.siniestrofacil.ms_denuncias.dto.DenunciaResponseDTO;
import cl.duoc.siniestrofacil.ms_denuncias.exception.GlobalExceptionHandler;
import cl.duoc.siniestrofacil.ms_denuncias.model.EstadoDenuncia;
import cl.duoc.siniestrofacil.ms_denuncias.service.DenunciaService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class DenunciaControllerTest {

    private static final String URL = "/api/v2/denuncias";

    @Mock
    private DenunciaService denunciaService;

    @InjectMocks
    private DenunciaController denunciaController;

    private MockMvc mockMvc;
    private DenunciaResponseDTO respuesta;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(denunciaController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        respuesta = new DenunciaResponseDTO();
        respuesta.setId(1L);
        respuesta.setFolio("A1B2C3D4");
        respuesta.setRutAsegurado("19123456-7");
        respuesta.setPatenteVehiculo("ABCD12");
        respuesta.setDescripcion("Choque por alcance");
        respuesta.setComuna("Providencia");
        respuesta.setEstado(EstadoDenuncia.PENDIENTE_ASIGNACION);
        respuesta.setFechaRegistro(LocalDateTime.of(2026, 11, 30, 22, 0));
    }

    @Test
    void registrarDenunciaValidaResponde201() throws Exception {
        when(denunciaService.registrarDenuncia(any(DenunciaRequestDTO.class))).thenReturn(respuesta);

        mockMvc.perform(post(URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"rutAsegurado":"19123456-7","patenteVehiculo":"ABCD12",
                                 "descripcion":"Choque por alcance","comuna":"Providencia"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.folio").value("A1B2C3D4"))
                .andExpect(jsonPath("$.estado").value("PENDIENTE_ASIGNACION"));
    }

    @Test
    void registrarDenunciaSinCamposObligatoriosResponde400ConErrores() throws Exception {
        mockMvc.perform(post(URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comuna\":\"Providencia\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.path").value(URL))
                .andExpect(jsonPath("$.errores.rutAsegurado").exists())
                .andExpect(jsonPath("$.errores.patenteVehiculo").exists())
                .andExpect(jsonPath("$.errores.descripcion").exists());

        verify(denunciaService, never()).registrarDenuncia(any(DenunciaRequestDTO.class));
    }

    @Test
    void registrarDenunciaConJsonMalformadoResponde400() throws Exception {
        mockMvc.perform(post(URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rutAsegurado\":"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        verify(denunciaService, never()).registrarDenuncia(any(DenunciaRequestDTO.class));
    }

    @Test
    void obtenerTodasResponde200ConLaLista() throws Exception {
        when(denunciaService.obtenerTodas()).thenReturn(List.of(respuesta));

        mockMvc.perform(get(URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].folio").value("A1B2C3D4"));
    }

    @Test
    void obtenerPorIdResponde200() throws Exception {
        when(denunciaService.obtenerPorId(1L)).thenReturn(respuesta);

        mockMvc.perform(get(URL + "/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.patenteVehiculo").value("ABCD12"));
    }

    @Test
    void obtenerPorIdInexistenteResponde404() throws Exception {
        when(denunciaService.obtenerPorId(99L))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Denuncia no encontrada con ID: 99"));

        mockMvc.perform(get(URL + "/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.mensaje").value("Denuncia no encontrada con ID: 99"))
                .andExpect(jsonPath("$.path").value(URL + "/99"));
    }

    @Test
    void obtenerPorIdNoNumericoResponde400() throws Exception {
        mockMvc.perform(get(URL + "/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void actualizarEstadoResponde200() throws Exception {
        respuesta.setEstado(EstadoDenuncia.ASIGNADA);
        when(denunciaService.actualizarEstado(1L, EstadoDenuncia.ASIGNADA)).thenReturn(respuesta);

        mockMvc.perform(put(URL + "/1/estado").param("nuevoEstado", "ASIGNADA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ASIGNADA"));
    }

    @Test
    void actualizarEstadoConValorInexistenteResponde400() throws Exception {
        mockMvc.perform(put(URL + "/1/estado").param("nuevoEstado", "EN_REVISION"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        verify(denunciaService, never()).actualizarEstado(any(), any());
    }

    @Test
    void actualizarEstadoSinParametroResponde400() throws Exception {
        mockMvc.perform(put(URL + "/1/estado"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("Falta el parámetro obligatorio 'nuevoEstado'"));
    }

    @Test
    void obtenerPorFolioResponde200() throws Exception {
        when(denunciaService.obtenerPorFolio("A1B2C3D4")).thenReturn(respuesta);

        mockMvc.perform(get(URL + "/folio/A1B2C3D4"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.folio").value("A1B2C3D4"));
    }

    @Test
    void obtenerPorFolioInexistenteResponde404() throws Exception {
        when(denunciaService.obtenerPorFolio("ZZZZ9999"))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Denuncia no encontrada con folio: ZZZZ9999"));

        mockMvc.perform(get(URL + "/folio/ZZZZ9999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.mensaje").value("Denuncia no encontrada con folio: ZZZZ9999"))
                .andExpect(jsonPath("$.path").value(URL + "/folio/ZZZZ9999"));
    }

    @Test
    void actualizarEstadoPorFolioResponde200() throws Exception {
        respuesta.setEstado(EstadoDenuncia.ASIGNADA);
        when(denunciaService.actualizarEstadoPorFolio("A1B2C3D4", EstadoDenuncia.ASIGNADA)).thenReturn(respuesta);

        mockMvc.perform(put(URL + "/folio/A1B2C3D4/estado").param("nuevoEstado", "ASIGNADA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.folio").value("A1B2C3D4"))
                .andExpect(jsonPath("$.estado").value("ASIGNADA"));
    }

    @Test
    void actualizarEstadoPorFolioInexistenteResponde404() throws Exception {
        when(denunciaService.actualizarEstadoPorFolio("ZZZZ9999", EstadoDenuncia.RECHAZADA))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Denuncia no encontrada con folio: ZZZZ9999"));

        mockMvc.perform(put(URL + "/folio/ZZZZ9999/estado").param("nuevoEstado", "RECHAZADA"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void actualizarEstadoPorFolioConValorInexistenteResponde400() throws Exception {
        mockMvc.perform(put(URL + "/folio/A1B2C3D4/estado").param("nuevoEstado", "EN_REVISION"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        verify(denunciaService, never()).actualizarEstadoPorFolio(any(), any());
    }

    @Test
    void eliminarDenunciaResponde204() throws Exception {
        mockMvc.perform(delete(URL + "/1"))
                .andExpect(status().isNoContent());

        verify(denunciaService).eliminarDenuncia(1L);
    }

    @Test
    void eliminarDenunciaInexistenteResponde404() throws Exception {
        doThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Denuncia no encontrada con ID: 99"))
                .when(denunciaService).eliminarDenuncia(99L);

        mockMvc.perform(delete(URL + "/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }
}
