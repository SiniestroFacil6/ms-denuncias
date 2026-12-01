package cl.duoc.siniestrofacil.ms_denuncias;

import cl.duoc.siniestrofacil.ms_denuncias.repository.DenunciaRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "seguridad.jwt.habilitada=false")
@AutoConfigureMockMvc
class DenunciaIntegracionTest {

    private static final String URL = "/api/v2/denuncias";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DenunciaRepository denunciaRepository;

    @BeforeEach
    void limpiarBase() {
        denunciaRepository.deleteAll();
    }

    private long registrarDenuncia() throws Exception {
        String respuesta = mockMvc.perform(post(URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"rutAsegurado":"19123456-7","patenteVehiculo":"ABCD12",
                                 "descripcion":"Choque por alcance","comuna":"Providencia",
                                 "fotografiasUrls":["http://foto.com/1.jpg","http://foto.com/2.jpg"]}
                                """))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(respuesta, "$.id")).longValue();
    }

    @Test
    void listarDenunciasRegistradasIncluyeSusFotografias() throws Exception {
        registrarDenuncia();

        mockMvc.perform(get(URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].fotografiasUrls", hasSize(2)));
    }

    @Test
    void obtenerDenunciaRegistradaPorId() throws Exception {
        long id = registrarDenuncia();

        mockMvc.perform(get(URL + "/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.estado").value("PENDIENTE_ASIGNACION"))
                .andExpect(jsonPath("$.fotografiasUrls", hasSize(2)));
    }

    @Test
    void actualizarEstadoDeDenunciaRegistrada() throws Exception {
        long id = registrarDenuncia();

        mockMvc.perform(put(URL + "/" + id + "/estado").param("nuevoEstado", "ASIGNADA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ASIGNADA"))
                .andExpect(jsonPath("$.fotografiasUrls", hasSize(2)));

        mockMvc.perform(get(URL + "/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ASIGNADA"));
    }

    @Test
    void consultarYActualizarDenunciaRegistradaPorFolio() throws Exception {
        long id = registrarDenuncia();
        String folio = denunciaRepository.findById(id).orElseThrow().getFolio();

        mockMvc.perform(get(URL + "/folio/" + folio.toLowerCase()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.folio").value(folio))
                .andExpect(jsonPath("$.fotografiasUrls", hasSize(2)));

        mockMvc.perform(put(URL + "/folio/" + folio + "/estado").param("nuevoEstado", "RECHAZADA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("RECHAZADA"))
                .andExpect(jsonPath("$.fotografiasUrls", hasSize(2)));

        mockMvc.perform(get(URL + "/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("RECHAZADA"));

        mockMvc.perform(get(URL + "/folio/ZZZZ9999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void eliminarDenunciaRegistrada() throws Exception {
        long id = registrarDenuncia();

        mockMvc.perform(delete(URL + "/" + id))
                .andExpect(status().isNoContent());

        mockMvc.perform(get(URL + "/" + id))
                .andExpect(status().isNotFound());
    }
}
