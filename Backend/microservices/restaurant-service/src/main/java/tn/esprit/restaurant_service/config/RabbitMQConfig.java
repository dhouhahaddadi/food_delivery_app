package tn.esprit.restaurant_service.config;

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

	public static final String QUEUE_ORDER_CREATED = "restaurant.order-created";
	public static final String QUEUE_ORDER_CREATED_DLQ = "restaurant.order-created.dlq";
	public static final String DLX_EXCHANGE = "yummygo.events.dlx";
	public static final String ROUTING_KEY_ORDER_READY = "restaurant.order.ready";
	public static final String ROUTING_KEY_DISH_DELETED = "restaurant.dish.deleted";

	@Bean
	public MessageConverter jacksonMessageConverter() {
		return new JacksonJsonMessageConverter();
	}

	@Bean
	public TopicExchange yummygoEventsExchange(
			@Value("${restaurant.rabbitmq.exchange:yummygo.events}") String exchangeName) {
		return new TopicExchange(exchangeName, true, false);
	}

	@Bean
	public DirectExchange deadLetterExchange() {
		return new DirectExchange(DLX_EXCHANGE, true, false);
	}

	@Bean
	public Queue orderCreatedQueue() {
		return QueueBuilder.durable(QUEUE_ORDER_CREATED)
				.deadLetterExchange(DLX_EXCHANGE)
				.deadLetterRoutingKey(QUEUE_ORDER_CREATED_DLQ)
				.build();
	}

	@Bean
	public Queue orderCreatedDlq() {
		return QueueBuilder.durable(QUEUE_ORDER_CREATED_DLQ).build();
	}

	@Bean
	public Binding orderCreatedDlqBinding(Queue orderCreatedDlq, DirectExchange deadLetterExchange) {
		return BindingBuilder.bind(orderCreatedDlq).to(deadLetterExchange).with(QUEUE_ORDER_CREATED_DLQ);
	}

	@Bean
	public Binding orderCreatedBinding(Queue orderCreatedQueue, TopicExchange yummygoEventsExchange) {
		return BindingBuilder.bind(orderCreatedQueue).to(yummygoEventsExchange).with("order.created");
	}
}
