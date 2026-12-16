package com.transporte.viajes.entities;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.sql.Timestamp;
import java.util.List;

@Entity
@Table(name = "viajes")
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class Viaje {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    @NotNull
    private Integer origenId;
    @NotNull
    private Integer destinoId;
    @NotNull
    private Integer lugares;
    private Timestamp creado;
    private Timestamp modificado;
    @NotNull
    private Integer estatus;
    @NotNull
    private Integer usuarioId;
    @NotNull
    private Integer clienteId;
    @NotNull
    private Integer conductorId;
    // Relaciones bidireccionales: fuera de toString/equals/hashCode para no entrar en recursión infinita
    @OneToOne(mappedBy = "viaje", cascade = CascadeType.ALL, orphanRemoval = true)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Pago pago;
    @OneToMany(mappedBy = "viaje", cascade = CascadeType.ALL, orphanRemoval = true)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private List<Boleto> boletos;
}
