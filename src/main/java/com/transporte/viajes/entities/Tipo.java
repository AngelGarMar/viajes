package com.transporte.viajes.entities;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.sql.Timestamp;

@Entity
@Table(name = "tipos")
@Data
@AllArgsConstructor
@NoArgsConstructor
public class Tipo {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    @NotBlank
    @Size(min = 1, max = 45)
    private String descripcion;
    private Timestamp creado;
    private Timestamp modificado;
    @NotNull
    private Integer estatus;
    @NotNull
    @Column(precision = 10, scale = 2)
    private BigDecimal costo;
    // Sin colección de boletos: no se usaba y, con cascade ALL + orphanRemoval, borrar un tipo del
    // catálogo borraba todos sus boletos. La relación se navega desde Boleto.tipo.
}
