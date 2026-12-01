package com.transporte.viajes.models;

import com.transporte.viajes.enums.PagoStatus;

public record EventoViaje(
        Integer viajeId,
        PagoStatus estatus,
        Double costo
) {
}
