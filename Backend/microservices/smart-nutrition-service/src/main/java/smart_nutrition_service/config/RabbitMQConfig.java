package smart_nutrition_service.config;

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

    public static final String QUEUE_DISH_DELETED = "nutrition.dish-deleted";
    public static final String QUEUE_DISH_DELETED_DLQ = "nutrition.dish-deleted.dlq";
    public static final String DLX_EXCHANGE = "yummygo.events.dlx";
    public static final String ROUTING_KEY_NUTRITION_UPDATED = "nutrition.info.updated";

    @Bean
    public MessageConverter jacksonMessageConverter() {
        return new JacksonJsonMessageConverter();
    }

    @Bean
    public TopicExchange yummygoEventsExchange(
            @Value("${smart-nutrition.rabbitmq.exchange:yummygo.events}") String exchangeName) {
        return new TopicExchange(exchangeName, true, false);
    }

    @Bean
    public DirectExchange deadLetterExchange() {
        return new DirectExchange(DLX_EXCHANGE, true, false);
    }

    @Bean
    public Queue dishDeletedQueue() {
        return QueueBuilder.durable(QUEUE_DISH_DELETED)
                .deadLetterExchange(DLX_EXCHANGE)
                .deadLetterRoutingKey(QUEUE_DISH_DELETED_DLQ)
                .build();
    }

    @Bean
    public Queue dishDeletedDlq() {
        return QueueBuilder.durable(QUEUE_DISH_DELETED_DLQ).build();
    }

    @Bean
    public Binding dishDeletedDlqBinding(Queue dishDeletedDlq, DirectExchange deadLetterExchange) {
        return BindingBuilder.bind(dishDeletedDlq).to(deadLetterExchange).with(QUEUE_DISH_DELETED_DLQ);
    }

    @Bean
    public Binding dishDeletedBinding(Queue dishDeletedQueue, TopicExchange yummygoEventsExchange) {
        return BindingBuilder.bind(dishDeletedQueue).to(yummygoEventsExchange).with("restaurant.dish.deleted");
    }
}
