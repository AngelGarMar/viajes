package com.transporte.viajes.configs;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig { //1 se crea para mandar el mensaje al micro de pagos
    // Deben coincidir con pagos/.../configs/RabbitMQConfig
    public static final String EXCHANGE_NAME = "evento-pago";
    public static final String RK_VIAJE_CREADO = "viaje.creado";      // viajes → pagos
    public static final String RK_VIAJE_PAGADO = "viaje.pagado";      // pagos → viajes
    public static final String RK_VIAJE_CANCELADO = "viaje.cancelado"; // pagos → viajes
    public static final String QUEUE_PAGO_CONFIRMADO = "pago-confirmado-queue";
    public static final String QUEUE_PAGO_CANCELADO = "pago-cancelado-queue";

    @Bean
    public MessageConverter messageConverter() { //1
        return new JacksonJsonMessageConverter();
    } //1

    @Bean
    public TopicExchange pagoEventoExchange() { //1
        return new TopicExchange(EXCHANGE_NAME);
    } //1

    @Bean
    public Queue pagoConfirmadoQueue() {
        return new Queue(QUEUE_PAGO_CONFIRMADO, true);
    } //2 recibe el mensaje de pagos

    @Bean
    public Binding confirmadoBinding(Queue pagoConfirmadoQueue, TopicExchange pagoEventoExchange) {
        return BindingBuilder.bind(pagoConfirmadoQueue).to(pagoEventoExchange).with(RK_VIAJE_PAGADO);
    } //2

    @Bean
    public Queue pagoCanceladoQueue() {
        return new Queue(QUEUE_PAGO_CANCELADO, true);
    } //3 recibe el mensaje de pagos

    @Bean
    public Binding canceladoBinding(Queue pagoCanceladoQueue, TopicExchange pagoEventoExchange) {
        return BindingBuilder.bind(pagoCanceladoQueue).to(pagoEventoExchange).with(RK_VIAJE_CANCELADO);
    } //3
}
