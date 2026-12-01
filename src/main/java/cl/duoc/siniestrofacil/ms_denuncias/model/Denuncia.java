package cl.duoc.siniestrofacil.ms_denuncias.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Entity
@Table(name = "denuncias")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Denuncia {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String folio;

    @Column(name = "rut_asegurado", nullable = false)
    private String rutAsegurado;

    @Column(name = "patente_vehiculo", nullable = false)
    private String patenteVehiculo;

    @Column(nullable = false, length = 1000)
    private String descripcion;

    @Column(length = 80)
    private String comuna;

    @Column(name = "fecha_registro", nullable = false)
    private LocalDateTime fechaRegistro;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private EstadoDenuncia estado;

    @OneToMany(mappedBy = "denuncia", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Fotografia> fotografias;
}