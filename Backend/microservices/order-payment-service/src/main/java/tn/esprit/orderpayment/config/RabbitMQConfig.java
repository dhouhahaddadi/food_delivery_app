package tn.esprit.orderpayment.config;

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

    public static final String QUEUE_DELIVERY_STATUS = "order-payment.delivery-status";
    public static final String QUEUE_DELIVERY_STATUS_DLQ = "order-payment.delivery-status.dlq";
    public static final String DLX_EXCHANGE = "yummygo.events.dlx";
    public static final String ROUTING_KEY_ORDER_CREATED = "order.created";
    public static final String ROUTING_KEY_ORDER_PAID = "order.paid";
    public static final String ROUTING_KEY_ORDER_ITEM_PURCHASED = "order.item.purchased";
    public static final String ROUTING_KEY_PAYMENT_FAILED = "payment.failed";

    @Bean
    public MessageConverter jacksonMessageConverter() {
        return new JacksonJsonMessageConverter();
    }

    @Bean
    public TopicExchange yummygoEventsExchange(
            @Value("${order-payment.rabbitmq.exchange:yummygo.events}") String exchangeName) {
        return new TopicExchange(exchangeName, true, false);
    }

    @Bean
    public DirectExchange deadLetterExchange() {
        return new DirectExchange(DLX_EXCHANGE, true, false);
    }

    @Bean
    public Queue deliveryStatusQueue() {
        return QueueBuilder.durable(QUEUE_DELIVERY_STATUS)
                .deadLetterExchange(DLX_EXCHANGE)
                .deadLetterRoutingKey(QUEUE_DELIVERY_STATUS_DLQ)
                .build();
    }

    @Bean
    public Queue deliveryStatusDlq() {
        return QueueBuilder.durable(QUEUE_DELIVERY_STATUS_DLQ).build();
    }

    @Bean
    public Binding deliveryStatusDlqBinding(Queue deliveryStatusDlq, DirectExchange deadLetterExchange) {
        return BindingBuilder.bind(deliveryStatusDlq).to(deadLetterExchange).with(QUEUE_DELIVERY_STATUS_DLQ);
    }

    @Bean
    public Binding deliveryStatusBinding(Queue deliveryStatusQueue, TopicExchange yummygoEventsExchange) {
        return BindingBuilder.bind(deliveryStatusQueue).to(yummygoEventsExchange).with("delivery.status.changed");
    }
}
