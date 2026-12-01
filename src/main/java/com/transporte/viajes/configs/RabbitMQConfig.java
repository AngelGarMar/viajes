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
    public static final String EXCHANGE_NAME = "evento-pago";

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
        return new Queue("pago-confirmado-queue", true);
    } //2 recibe el mensaje de pagos

    @Bean
    public Binding confirmadoBinding(Queue pagoConfirmadoQueue, TopicExchange pagoEventoExchange) {
        return BindingBuilder.bind(pagoConfirmadoQueue).to(pagoEventoExchange).with("viaje.pagado");
    } //2

    @Bean
    public Queue pagoCanceladoQueue() {
        return new Queue("pago-cancelado-queue", true);
    } //3 recibe el mensaje de pagos

    @Bean
    public Binding canceladoBinding(Queue pagoCanceladoQueue, TopicExchange pagoEventoExchange) {
        return BindingBuilder.bind(pagoCanceladoQueue).to(pagoEventoExchange).with("viaje.cancelado");
    } //3
}
