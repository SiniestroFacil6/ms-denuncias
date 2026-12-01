package cl.duoc.siniestrofacil.ms_denuncias.service;

import cl.duoc.siniestrofacil.ms_denuncias.dto.DenunciaRequestDTO;
import cl.duoc.siniestrofacil.ms_denuncias.dto.DenunciaResponseDTO;
import cl.duoc.siniestrofacil.ms_denuncias.model.Denuncia;
import cl.duoc.siniestrofacil.ms_denuncias.model.EstadoDenuncia;
import cl.duoc.siniestrofacil.ms_denuncias.model.Fotografia;
import cl.duoc.siniestrofacil.ms_denuncias.repository.DenunciaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DenunciaServiceTest {

    @Mock
    private DenunciaRepository denunciaRepository;

    @Mock
    private DenunciaEventoPublisher eventoPublisher;

    @InjectMocks
    private DenunciaService denunciaService;

    private Denuncia denunciaMock;
    private DenunciaRequestDTO requestDTOMock;

    @BeforeEach
    void setUp() {
        denunciaMock = new Denuncia();
        denunciaMock.setId(1L);
        denunciaMock.setFolio("A1B2C3D4");
        denunciaMock.setRutAsegurado("19123456-7");
        denunciaMock.setPatenteVehiculo("AB12CD");
        denunciaMock.setDescripcion("Choque leve");
        denunciaMock.setEstado(EstadoDenuncia.PENDIENTE_ASIGNACION);
        denunciaMock.setFechaRegistro(LocalDateTime.now());

        Fotografia foto = new Fotografia();
        foto.setUrlImagen("http://foto.com/1.jpg");
        denunciaMock.setFotografias(List.of(foto));

        requestDTOMock = new DenunciaRequestDTO();
        requestDTOMock.setRutAsegurado("19123456-7");
        requestDTOMock.setPatenteVehiculo("AB12CD");
        requestDTOMock.setDescripcion("Choque leve");
        requestDTOMock.setComuna("Providencia");
        requestDTOMock.setFotografiasUrls(List.of("http://foto.com/1.jpg"));
    }

    @Test
    void registrarDenunciaGeneraFolioYEstadoInicial() {
        when(denunciaRepository.save(any(Denuncia.class))).thenAnswer(invocation -> invocation.getArgument(0));

        DenunciaResponseDTO response = denunciaService.registrarDenuncia(requestDTOMock);

        assertNotNull(response.getFolio());
        assertEquals(8, response.getFolio().length());
        assertNotNull(response.getFechaRegistro());
        assertEquals(EstadoDenuncia.PENDIENTE_ASIGNACION, response.getEstado());
        assertEquals("19123456-7", response.getRutAsegurado());
        assertEquals("Providencia", response.getComuna());
        assertEquals(1, response.getFotografiasUrls().size());
        verify(denunciaRepository, times(1)).save(any(Denuncia.class));
        verify(eventoPublisher, times(1)).publicarDenunciaRegistrada(any(Denuncia.class));
    }

    @Test
    void obtenerTodasMapeaLasDenuncias() {
        when(denunciaRepository.findAll()).thenReturn(List.of(denunciaMock));

        List<DenunciaResponseDTO> lista = denunciaService.obtenerTodas();

        assertFalse(lista.isEmpty());
        assertEquals(1L, lista.get(0).getId());
        assertEquals("A1B2C3D4", lista.get(0).getFolio());
    }

    @Test
    void obtenerPorIdDevuelveLaDenuncia() {
        when(denunciaRepository.findById(1L)).thenReturn(Optional.of(denunciaMock));

        DenunciaResponseDTO response = denunciaService.obtenerPorId(1L);

        assertEquals(1L, response.getId());
        assertEquals("A1B2C3D4", response.getFolio());
    }

    @Test
    void obtenerPorIdInexistenteLanza404() {
        when(denunciaRepository.findById(99L)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> denunciaService.obtenerPorId(99L));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    @Test
    void actualizarEstadoCambiaElEstado() {
        when(denunciaRepository.findById(1L)).thenReturn(Optional.of(denunciaMock));
        when(denunciaRepository.save(any(Denuncia.class))).thenAnswer(invocation -> invocation.getArgument(0));

        DenunciaResponseDTO response = denunciaService.actualizarEstado(1L, EstadoDenuncia.ASIGNADA);

        assertEquals(EstadoDenuncia.ASIGNADA, response.getEstado());
        verify(denunciaRepository, times(1)).save(any(Denuncia.class));
    }

    @Test
    void actualizarEstadoDeDenunciaInexistenteLanza404() {
        when(denunciaRepository.findById(1L)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> denunciaService.actualizarEstado(1L, EstadoDenuncia.ASIGNADA));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        assertEquals("Denuncia no encontrada con ID: 1", ex.getReason());
        verify(denunciaRepository, never()).save(any(Denuncia.class));
    }

    @Test
    void obtenerPorFolioDevuelveLaDenuncia() {
        when(denunciaRepository.findByFolio("A1B2C3D4")).thenReturn(Optional.of(denunciaMock));

        DenunciaResponseDTO response = denunciaService.obtenerPorFolio("A1B2C3D4");

        assertEquals(1L, response.getId());
        assertEquals("A1B2C3D4", response.getFolio());
    }

    @Test
    void obtenerPorFolioNormalizaAMayusculas() {
        when(denunciaRepository.findByFolio("A1B2C3D4")).thenReturn(Optional.of(denunciaMock));

        DenunciaResponseDTO response = denunciaService.obtenerPorFolio(" a1b2c3d4 ");

        assertEquals("A1B2C3D4", response.getFolio());
        verify(denunciaRepository).findByFolio("A1B2C3D4");
    }

    @Test
    void obtenerPorFolioInexistenteLanza404() {
        when(denunciaRepository.findByFolio("ZZZZ9999")).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> denunciaService.obtenerPorFolio("zzzz9999"));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        assertEquals("Denuncia no encontrada con folio: ZZZZ9999", ex.getReason());
    }

    @Test
    void actualizarEstadoPorFolioCambiaElEstado() {
        when(denunciaRepository.findByFolio("A1B2C3D4")).thenReturn(Optional.of(denunciaMock));
        when(denunciaRepository.save(any(Denuncia.class))).thenAnswer(invocation -> invocation.getArgument(0));

        DenunciaResponseDTO response = denunciaService.actualizarEstadoPorFolio("a1b2c3d4", EstadoDenuncia.RECHAZADA);

        assertEquals(EstadoDenuncia.RECHAZADA, response.getEstado());
        verify(denunciaRepository, times(1)).save(denunciaMock);
    }

    @Test
    void actualizarEstadoPorFolioInexistenteLanza404() {
        when(denunciaRepository.findByFolio("ZZZZ9999")).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> denunciaService.actualizarEstadoPorFolio("ZZZZ9999", EstadoDenuncia.ASIGNADA));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        verify(denunciaRepository, never()).save(any(Denuncia.class));
    }

    @Test
    void eliminarDenunciaExistente() {
        when(denunciaRepository.findById(1L)).thenReturn(Optional.of(denunciaMock));

        denunciaService.eliminarDenuncia(1L);

        verify(denunciaRepository, times(1)).delete(denunciaMock);
    }

    @Test
    void eliminarDenunciaInexistenteLanza404() {
        when(denunciaRepository.findById(1L)).thenReturn(Optional.empty());

        assertThrows(ResponseStatusException.class, () -> denunciaService.eliminarDenuncia(1L));

        verify(denunciaRepository, never()).delete(any(Denuncia.class));
    }
}
