package cl.duoc.siniestrofacil.ms_denuncias.controller;

import cl.duoc.siniestrofacil.ms_denuncias.dto.DenunciaRequestDTO;
import cl.duoc.siniestrofacil.ms_denuncias.dto.DenunciaResponseDTO;
import cl.duoc.siniestrofacil.ms_denuncias.model.EstadoDenuncia;
import cl.duoc.siniestrofacil.ms_denuncias.service.DenunciaService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/denuncias")
public class DenunciaController {

    private final DenunciaService denunciaService;

    public DenunciaController(DenunciaService denunciaService) {
        this.denunciaService = denunciaService;
    }

    @PostMapping
    public ResponseEntity<DenunciaResponseDTO> registrarDenuncia(@Valid @RequestBody DenunciaRequestDTO requestDTO) {
        return ResponseEntity.status(HttpStatus.CREATED).body(denunciaService.registrarDenuncia(requestDTO));
    }

    @GetMapping
    public ResponseEntity<List<DenunciaResponseDTO>> obtenerTodas() {
        return ResponseEntity.ok(denunciaService.obtenerTodas());
    }

    @GetMapping("/{id}")
    public ResponseEntity<DenunciaResponseDTO> obtenerPorId(@PathVariable Long id) {
        return ResponseEntity.ok(denunciaService.obtenerPorId(id));
    }

    @PutMapping("/{id}/estado")
    @PreAuthorize("hasAuthority('ADMIN')")
    public ResponseEntity<DenunciaResponseDTO> actualizarEstado(@PathVariable Long id,
                                                                @RequestParam EstadoDenuncia nuevoEstado) {
        return ResponseEntity.ok(denunciaService.actualizarEstado(id, nuevoEstado));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('ADMIN')")
    public ResponseEntity<Void> eliminarDenuncia(@PathVariable Long id) {
        denunciaService.eliminarDenuncia(id);
        return ResponseEntity.noContent().build();
    }
}
