package com.transporte.viajes.publishers;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Publica eventos en RabbitMQ solo cuando la transacción actual se confirma.
 * Antes el evento viaje.creado salía a media transacción: si el commit fallaba, pagos ya había
 * recibido un viaje que no existía.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class EventoPublisher {
    private final RabbitTemplate rabbitTemplate;

    public void publicarAlConfirmar(String exchange, String routingKey, Object evento) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            log.info("no hay transacción activa, se publica el evento {} de inmediato", routingKey);
            rabbitTemplate.convertAndSend(exchange, routingKey, evento);
            return;
        }
        log.info("se programa el evento {} para después del commit", routingKey);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                log.info("se publica el evento {} tras confirmar la transacción", routingKey);
                rabbitTemplate.convertAndSend(exchange, routingKey, evento);
            }
        });
    }
}
