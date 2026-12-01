package cl.duoc.siniestrofacil.ms_denuncias.dto;

import cl.duoc.siniestrofacil.ms_denuncias.model.EstadoDenuncia;
import lombok.Data;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class DenunciaResponseDTO {
    private Long id;
    private String folio;
    private String rutAsegurado;
    private String patenteVehiculo;
    private String descripcion;
    private String comuna;
    private EstadoDenuncia estado;
    private LocalDateTime fechaRegistro;
    private List<String> fotografiasUrls;
}