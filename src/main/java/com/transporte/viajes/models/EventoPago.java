package com.transporte.viajes.models;

import com.transporte.viajes.enums.PagoStatus;

import java.math.BigDecimal;

public record EventoPago(
        Integer viajeId,
        Integer clienteId,
        Integer usuarioId,
        BigDecimal costo,
        PagoStatus estatus
) {
}
