package cl.duoc.siniestrofacil.ms_denuncias.repository;

import cl.duoc.siniestrofacil.ms_denuncias.model.Denuncia;
import cl.duoc.siniestrofacil.ms_denuncias.model.EstadoDenuncia;
import cl.duoc.siniestrofacil.ms_denuncias.model.Fotografia;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
class DenunciaRepositoryTest {

    @Autowired
    private DenunciaRepository denunciaRepository;

    @Autowired
    private EntityManager entityManager;

    private Denuncia nuevaDenuncia(String folio, String... urls) {
        Denuncia denuncia = new Denuncia();
        denuncia.setFolio(folio);
        denuncia.setRutAsegurado("19123456-7");
        denuncia.setPatenteVehiculo("ABCD12");
        denuncia.setDescripcion("Choque por alcance");
        denuncia.setComuna("Providencia");
        denuncia.setEstado(EstadoDenuncia.PENDIENTE_ASIGNACION);
        denuncia.setFechaRegistro(LocalDateTime.now());

        List<Fotografia> fotos = new ArrayList<>();
        for (String url : urls) {
            Fotografia foto = new Fotografia();
            foto.setUrlImagen(url);
            foto.setDenuncia(denuncia);
            fotos.add(foto);
        }
        denuncia.setFotografias(fotos);
        return denuncia;
    }

    private long contarFotografias() {
        return entityManager.createQuery("select count(f) from Fotografia f", Long.class).getSingleResult();
    }

    @Test
    void guardaLaDenunciaConSusFotografiasEnCascada() {
        Denuncia guardada = denunciaRepository.saveAndFlush(
                nuevaDenuncia("FOLIO001", "https://ejemplo.cl/1.jpg", "https://ejemplo.cl/2.jpg"));
        entityManager.clear();

        Denuncia encontrada = denunciaRepository.findById(guardada.getId()).orElseThrow();

        assertThat(encontrada.getFotografias()).hasSize(2);
        assertThat(encontrada.getEstado()).isEqualTo(EstadoDenuncia.PENDIENTE_ASIGNACION);
        assertThat(encontrada.getComuna()).isEqualTo("Providencia");
    }

    @Test
    void eliminarLaDenunciaEliminaSusFotografias() {
        Denuncia guardada = denunciaRepository.saveAndFlush(nuevaDenuncia("FOLIO002", "https://ejemplo.cl/1.jpg"));
        assertThat(contarFotografias()).isEqualTo(1);

        denunciaRepository.delete(guardada);
        denunciaRepository.flush();

        assertThat(contarFotografias()).isZero();
    }

    @Test
    void noPermiteDosDenunciasConElMismoFolio() {
        denunciaRepository.saveAndFlush(nuevaDenuncia("FOLIO003"));

        assertThatThrownBy(() -> denunciaRepository.saveAndFlush(nuevaDenuncia("FOLIO003")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
