package food_waste_service.config;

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

    public static final String QUEUE_ORDER_PAID = "food-waste.order-paid";
    public static final String QUEUE_ORDER_PAID_DLQ = "food-waste.order-paid.dlq";
    public static final String QUEUE_PAYMENT_FAILED = "food-waste.payment-failed";
    public static final String QUEUE_PAYMENT_FAILED_DLQ = "food-waste.payment-failed.dlq";
    public static final String DLX_EXCHANGE = "yummygo.events.dlx";

    @Bean
    public MessageConverter jacksonMessageConverter() {
        return new JacksonJsonMessageConverter();
    }

    @Bean
    public TopicExchange yummygoEventsExchange(
            @Value("${food-waste.rabbitmq.exchange:yummygo.events}") String exchangeName) {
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
    public Queue paymentFailedQueue() {
        return QueueBuilder.durable(QUEUE_PAYMENT_FAILED)
                .deadLetterExchange(DLX_EXCHANGE)
                .deadLetterRoutingKey(QUEUE_PAYMENT_FAILED_DLQ)
                .build();
    }

    @Bean
    public Queue paymentFailedDlq() {
        return QueueBuilder.durable(QUEUE_PAYMENT_FAILED_DLQ).build();
    }

    @Bean
    public Binding paymentFailedDlqBinding(Queue paymentFailedDlq, DirectExchange deadLetterExchange) {
        return BindingBuilder.bind(paymentFailedDlq).to(deadLetterExchange).with(QUEUE_PAYMENT_FAILED_DLQ);
    }

    @Bean
    public Binding orderPaidBinding(Queue orderPaidQueue, TopicExchange yummygoEventsExchange) {
        return BindingBuilder.bind(orderPaidQueue).to(yummygoEventsExchange).with("order.paid");
    }

    @Bean
    public Binding orderItemPurchasedBinding(Queue orderPaidQueue, TopicExchange yummygoEventsExchange) {
        return BindingBuilder.bind(orderPaidQueue).to(yummygoEventsExchange).with("order.item.purchased");
    }

    @Bean
    public Binding paymentFailedBinding(Queue paymentFailedQueue, TopicExchange yummygoEventsExchange) {
        return BindingBuilder.bind(paymentFailedQueue).to(yummygoEventsExchange).with("payment.failed");
    }
}
