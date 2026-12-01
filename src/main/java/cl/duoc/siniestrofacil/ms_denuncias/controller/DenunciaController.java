package cl.duoc.siniestrofacil.ms_denuncias.controller;

import cl.duoc.siniestrofacil.ms_denuncias.dto.DenunciaRequestDTO;
import cl.duoc.siniestrofacil.ms_denuncias.dto.DenunciaResponseDTO;
import cl.duoc.siniestrofacil.ms_denuncias.dto.ErrorResponse;
import cl.duoc.siniestrofacil.ms_denuncias.model.EstadoDenuncia;
import cl.duoc.siniestrofacil.ms_denuncias.service.DenunciaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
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

    @GetMapping("/folio/{folio}")
    @Operation(summary = "Consulta una denuncia por su folio")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Denuncia encontrada"),
            @ApiResponse(responseCode = "404", description = "No existe una denuncia con ese folio",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ResponseEntity<DenunciaResponseDTO> obtenerPorFolio(
            @Parameter(description = "Folio de la denuncia", example = "A1B2C3D4") @PathVariable String folio) {
        return ResponseEntity.ok(denunciaService.obtenerPorFolio(folio));
    }

    @PutMapping("/folio/{folio}/estado")
    @PreAuthorize("hasAuthority('ADMIN')")
    @Operation(summary = "Actualiza el estado de una denuncia identificada por su folio")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Estado actualizado"),
            @ApiResponse(responseCode = "400", description = "Estado inexistente o sin informar",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "No existe una denuncia con ese folio",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ResponseEntity<DenunciaResponseDTO> actualizarEstadoPorFolio(
            @Parameter(description = "Folio de la denuncia", example = "A1B2C3D4") @PathVariable String folio,
            @Parameter(description = "Nuevo estado de la denuncia") @RequestParam EstadoDenuncia nuevoEstado) {
        return ResponseEntity.ok(denunciaService.actualizarEstadoPorFolio(folio, nuevoEstado));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('ADMIN')")
    public ResponseEntity<Void> eliminarDenuncia(@PathVariable Long id) {
        denunciaService.eliminarDenuncia(id);
        return ResponseEntity.noContent().build();
    }
}
