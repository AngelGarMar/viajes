package com.transporte.viajes.entities;

import com.transporte.viajes.enums.PagoStatus;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.math.BigDecimal;
import java.sql.Timestamp;

@Entity
@Table(name = "pagos")
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class Pago {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    @Enumerated(EnumType.STRING)
    private PagoStatus estatus;
    private Timestamp creado;
    @NotNull
    @Column(precision = 10, scale = 2)
    private BigDecimal costo;
    private Timestamp modificado;
    @OneToOne
    @JoinColumn(name = "viajes_id")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Viaje viaje;
}
