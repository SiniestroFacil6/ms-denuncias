package cl.duoc.siniestrofacil.ms_denuncias.dto;

public record DenunciaRegistradaEvent(
        String tipo,
        String folio,
        String rutAsegurado,
        String patenteVehiculo,
        String descripcion,
        String comuna,
        String fechaRegistro
) {
}
