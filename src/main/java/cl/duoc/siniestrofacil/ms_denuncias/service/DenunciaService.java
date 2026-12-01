package cl.duoc.siniestrofacil.ms_denuncias.service;

import cl.duoc.siniestrofacil.ms_denuncias.dto.DenunciaRequestDTO;
import cl.duoc.siniestrofacil.ms_denuncias.dto.DenunciaResponseDTO;
import cl.duoc.siniestrofacil.ms_denuncias.model.Denuncia;
import cl.duoc.siniestrofacil.ms_denuncias.model.EstadoDenuncia;
import cl.duoc.siniestrofacil.ms_denuncias.model.Fotografia;
import cl.duoc.siniestrofacil.ms_denuncias.repository.DenunciaRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class DenunciaService {

    private final DenunciaRepository denunciaRepository;
    private final DenunciaEventoPublisher eventoPublisher;

    public DenunciaService(DenunciaRepository denunciaRepository, DenunciaEventoPublisher eventoPublisher) {
        this.denunciaRepository = denunciaRepository;
        this.eventoPublisher = eventoPublisher;
    }

    public DenunciaResponseDTO registrarDenuncia(DenunciaRequestDTO requestDTO) {
        Denuncia denuncia = new Denuncia();
        denuncia.setRutAsegurado(requestDTO.getRutAsegurado());
        denuncia.setPatenteVehiculo(requestDTO.getPatenteVehiculo());
        denuncia.setDescripcion(requestDTO.getDescripcion());
        denuncia.setComuna(requestDTO.getComuna());
        denuncia.setFolio(UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        denuncia.setFechaRegistro(LocalDateTime.now());
        denuncia.setEstado(EstadoDenuncia.PENDIENTE_ASIGNACION);

        if (requestDTO.getFotografiasUrls() != null) {
            List<Fotografia> fotos = new ArrayList<>();
            for (String url : requestDTO.getFotografiasUrls()) {
                Fotografia foto = new Fotografia();
                foto.setUrlImagen(url);
                foto.setDenuncia(denuncia);
                fotos.add(foto);
            }
            denuncia.setFotografias(fotos);
        }

        Denuncia denunciaGuardada = denunciaRepository.save(denuncia);
        eventoPublisher.publicarDenunciaRegistrada(denunciaGuardada);
        return mapToDTO(denunciaGuardada);
    }

    @Transactional(readOnly = true)
    public List<DenunciaResponseDTO> obtenerTodas() {
        return denunciaRepository.findAll()
                .stream()
                .map(this::mapToDTO)
                .toList();
    }

    @Transactional(readOnly = true)
    public DenunciaResponseDTO obtenerPorId(Long id) {
        return mapToDTO(buscarDenuncia(id));
    }

    @Transactional
    public DenunciaResponseDTO actualizarEstado(Long id, EstadoDenuncia nuevoEstado) {
        Denuncia denuncia = buscarDenuncia(id);
        denuncia.setEstado(nuevoEstado);
        return mapToDTO(denunciaRepository.save(denuncia));
    }

    @Transactional(readOnly = true)
    public DenunciaResponseDTO obtenerPorFolio(String folio) {
        return mapToDTO(buscarDenunciaPorFolio(folio));
    }

    @Transactional
    public DenunciaResponseDTO actualizarEstadoPorFolio(String folio, EstadoDenuncia nuevoEstado) {
        Denuncia denuncia = buscarDenunciaPorFolio(folio);
        denuncia.setEstado(nuevoEstado);
        return mapToDTO(denunciaRepository.save(denuncia));
    }

    @Transactional
    public void eliminarDenuncia(Long id) {
        denunciaRepository.delete(buscarDenuncia(id));
    }

    private Denuncia buscarDenuncia(Long id) {
        return denunciaRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Denuncia no encontrada con ID: " + id));
    }

    private Denuncia buscarDenunciaPorFolio(String folio) {
        String folioNormalizado = folio.trim().toUpperCase(Locale.ROOT);
        return denunciaRepository.findByFolio(folioNormalizado)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Denuncia no encontrada con folio: " + folioNormalizado));
    }

    private DenunciaResponseDTO mapToDTO(Denuncia denuncia) {
        DenunciaResponseDTO dto = new DenunciaResponseDTO();
        dto.setId(denuncia.getId());
        dto.setFolio(denuncia.getFolio());
        dto.setRutAsegurado(denuncia.getRutAsegurado());
        dto.setPatenteVehiculo(denuncia.getPatenteVehiculo());
        dto.setDescripcion(denuncia.getDescripcion());
        dto.setComuna(denuncia.getComuna());
        dto.setEstado(denuncia.getEstado());
        dto.setFechaRegistro(denuncia.getFechaRegistro());

        if (denuncia.getFotografias() != null) {
            dto.setFotografiasUrls(denuncia.getFotografias()
                    .stream()
                    .map(Fotografia::getUrlImagen)
                    .toList());
        }
        return dto;
    }
}
