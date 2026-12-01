package com.transporte.viajes.listeners;

import com.transporte.viajes.models.EventoViaje;
import com.transporte.viajes.services.ViajeService;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PagoEventListener { //2 se crea para recibir el pago del micro de pagos
    private final ViajeService viajeService;

    @RabbitListener(queues = "pago-confirmado-queue")
    public void handlePagoConfirmado(EventoViaje viaje) {
        viajeService.actualizaViaje(viaje);
    } //2

    @RabbitListener(queues = "pago-cancelado-queue")
    public void handlePagoCancelado(EventoViaje viaje) {
        viajeService.actualizaViaje(viaje);
    } //2
}
