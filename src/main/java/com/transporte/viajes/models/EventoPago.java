package com.transporte.viajes.models;

import com.transporte.viajes.enums.PagoStatus;

public record EventoPago(
        Integer viajeId,
        Integer clienteId,
        Integer usuarioId,
        Double costo,
        PagoStatus estatus
) {
}
