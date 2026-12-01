package cl.duoc.siniestrofacil.ms_denuncias.repository;

import cl.duoc.siniestrofacil.ms_denuncias.model.Denuncia;
import cl.duoc.siniestrofacil.ms_denuncias.model.EstadoDenuncia;
import cl.duoc.siniestrofacil.ms_denuncias.model.Fotografia;
import jakarta.persistence.PersistenceException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest
class DenunciaRepositoryTest {

    @Autowired
    private DenunciaRepository denunciaRepository;

    @Autowired
    private TestEntityManager entityManager;

    private Denuncia nuevaDenuncia(String folio, String... urlsFotos) {
        Denuncia denuncia = Denuncia.builder()
                .folio(folio)
                .rutAsegurado("19123456-7")
                .patenteVehiculo("ABCD12")
                .descripcion("Choque por alcance")
                .comuna("Providencia")
                .fechaRegistro(LocalDateTime.of(2026, 11, 30, 22, 0))
                .estado(EstadoDenuncia.PENDIENTE_ASIGNACION)
                .build();

        List<Fotografia> fotos = new ArrayList<>();
        for (String url : urlsFotos) {
            Fotografia foto = new Fotografia();
            foto.setUrlImagen(url);
            foto.setDenuncia(denuncia);
            fotos.add(foto);
        }
        denuncia.setFotografias(fotos);
        return denuncia;
    }

    @Test
    void guardarAsignaIdYPersisteLasFotografiasEnCascada() {
        Denuncia guardada = denunciaRepository.save(nuevaDenuncia("A1B2C3D4", "http://foto.com/1.jpg", "http://foto.com/2.jpg"));
        entityManager.flush();
        entityManager.clear();

        Optional<Denuncia> encontrada = denunciaRepository.findById(guardada.getId());

        assertNotNull(guardada.getId());
        assertTrue(encontrada.isPresent());
        assertEquals("A1B2C3D4", encontrada.get().getFolio());
        assertEquals(EstadoDenuncia.PENDIENTE_ASIGNACION, encontrada.get().getEstado());
        assertEquals(2, encontrada.get().getFotografias().size());
    }

    @Test
    void findAllDevuelveTodasLasDenuncias() {
        denunciaRepository.save(nuevaDenuncia("AAAA1111"));
        denunciaRepository.save(nuevaDenuncia("BBBB2222"));

        assertEquals(2, denunciaRepository.findAll().size());
    }

    @Test
    void findByIdInexistenteDevuelveVacio() {
        assertTrue(denunciaRepository.findById(999L).isEmpty());
    }

    @Test
    void findByFolioDevuelveLaDenuncia() {
        Denuncia guardada = entityManager.persistAndFlush(nuevaDenuncia("G7G7G7G7"));
        entityManager.clear();

        Optional<Denuncia> encontrada = denunciaRepository.findByFolio("G7G7G7G7");

        assertTrue(encontrada.isPresent());
        assertEquals(guardada.getId(), encontrada.get().getId());
    }

    @Test
    void findByFolioInexistenteDevuelveVacio() {
        assertTrue(denunciaRepository.findByFolio("ZZZZ9999").isEmpty());
    }

    @Test
    void elEstadoSeGuardaComoTexto() {
        Denuncia guardada = entityManager.persistAndFlush(nuevaDenuncia("C3C3C3C3"));

        Object estado = entityManager.getEntityManager()
                .createNativeQuery("SELECT estado FROM denuncias WHERE id = :id")
                .setParameter("id", guardada.getId())
                .getSingleResult();

        assertEquals("PENDIENTE_ASIGNACION", estado);
    }

    @Test
    void actualizarEstadoPersisteElCambio() {
        Denuncia guardada = entityManager.persistAndFlush(nuevaDenuncia("D4D4D4D4"));
        entityManager.clear();

        Denuncia denuncia = denunciaRepository.findById(guardada.getId()).orElseThrow();
        denuncia.setEstado(EstadoDenuncia.ASIGNADA);
        denunciaRepository.saveAndFlush(denuncia);
        entityManager.clear();

        assertEquals(EstadoDenuncia.ASIGNADA, denunciaRepository.findById(guardada.getId()).orElseThrow().getEstado());
    }

    @Test
    void eliminarDenunciaEliminaTambienSusFotografias() {
        Denuncia guardada = entityManager.persistAndFlush(nuevaDenuncia("E5E5E5E5", "http://foto.com/1.jpg"));
        Long idFoto = guardada.getFotografias().get(0).getId();
        entityManager.clear();

        denunciaRepository.delete(denunciaRepository.findById(guardada.getId()).orElseThrow());
        entityManager.flush();
        entityManager.clear();

        assertTrue(denunciaRepository.findById(guardada.getId()).isEmpty());
        assertNull(entityManager.find(Fotografia.class, idFoto));
    }

    @Test
    void elFolioDebeSerUnico() {
        entityManager.persistAndFlush(nuevaDenuncia("F6F6F6F6"));

        assertThrows(PersistenceException.class,
                () -> entityManager.persistAndFlush(nuevaDenuncia("F6F6F6F6")));
    }
}
