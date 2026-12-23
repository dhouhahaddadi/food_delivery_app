package com.foodexpress.deliveryservice.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.annotation.EnableRabbit;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableRabbit
@ConditionalOnProperty(name = "spring.rabbitmq.listener.simple.auto-startup", havingValue = "true", matchIfMissing = true)
public class RabbitMQConfig {

    public static final String QUEUE_ORDER_PAID = "delivery.order-paid";
    public static final String QUEUE_ORDER_PAID_DLQ = "delivery.order-paid.dlq";
    public static final String DLX_EXCHANGE = "yummygo.events.dlx";
    public static final String ROUTING_KEY_STATUS_CHANGED = "delivery.status.changed";

    @Bean
    public MessageConverter jacksonMessageConverter() {
        return new JacksonJsonMessageConverter();
    }

    @Bean
    public TopicExchange yummygoEventsExchange(
            @Value("${delivery.rabbitmq.exchange:yummygo.events}") String exchangeName) {
        return new TopicExchange(exchangeName, true, false);
    }

    @Bean
    public DirectExchange deadLetterExchange() {
        return new DirectExchange(DLX_EXCHANGE, true, false);
    }

    @Bean
    public Queue orderPaidQueue() {
        return QueueBuilder.durable(QUEUE_ORDER_PAID)
                .deadLetterExchange(DLX_EXCHANGE)
                .deadLetterRoutingKey(QUEUE_ORDER_PAID_DLQ)
                .build();
    }

    @Bean
    public Queue orderPaidDlq() {
        return QueueBuilder.durable(QUEUE_ORDER_PAID_DLQ).build();
    }

    @Bean
    public Binding orderPaidDlqBinding(Queue orderPaidDlq, DirectExchange deadLetterExchange) {
        return BindingBuilder.bind(orderPaidDlq).to(deadLetterExchange).with(QUEUE_ORDER_PAID_DLQ);
    }

    @Bean
    public Binding orderPaidBinding(Queue orderPaidQueue, TopicExchange yummygoEventsExchange) {
        return BindingBuilder.bind(orderPaidQueue).to(yummygoEventsExchange).with("order.paid");
    }

    @Bean
    public Binding orderReadyBinding(Queue orderPaidQueue, TopicExchange yummygoEventsExchange) {
        return BindingBuilder.bind(orderPaidQueue).to(yummygoEventsExchange).with("restaurant.order.ready");
    }
}
