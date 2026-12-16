package com.transporte.viajes.models;

import com.transporte.viajes.enums.PagoStatus;

import java.math.BigDecimal;

public record EventoViaje(
        Integer viajeId,
        PagoStatus estatus,
        BigDecimal costo
) {
}
