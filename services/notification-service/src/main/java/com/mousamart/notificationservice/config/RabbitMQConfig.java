package com.mousamart.notificationservice.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.SimpleMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    public static final String EVENTS_EXCHANGE =
            "mousamart.events";

    public static final String NOTIFICATION_QUEUE =
            "notification.events.queue";

    public static final String NOTIFICATION_ROUTING_KEY =
            "notification.#";

    public static final String DEAD_LETTER_EXCHANGE =
            "mousamart.dlx";

    public static final String DEAD_LETTER_QUEUE =
            "notification.events.dlq";

    @Bean
    public TopicExchange eventsExchange() {

        return new TopicExchange(EVENTS_EXCHANGE, true, false);
    }

    @Bean
    public DirectExchange deadLetterExchange() {

        return new DirectExchange(DEAD_LETTER_EXCHANGE, true, false);
    }

    @Bean
    public Queue notificationQueue() {

        return QueueBuilder.durable(NOTIFICATION_QUEUE)
                .deadLetterExchange(DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey("notification.failed")
                .build();
    }

    @Bean
    public Queue deadLetterQueue() {

        return QueueBuilder.durable(DEAD_LETTER_QUEUE)
                .build();
    }

    @Bean
    public Binding notificationBinding() {

        return BindingBuilder
                .bind(notificationQueue())
                .to(eventsExchange())
                .with(NOTIFICATION_ROUTING_KEY);
    }

    @Bean
    public Binding deadLetterBinding() {

        return BindingBuilder
                .bind(deadLetterQueue())
                .to(deadLetterExchange())
                .with("notification.failed");
    }

    @Bean
    public RabbitTemplate rabbitTemplate(
            ConnectionFactory connectionFactory
    ) {

        RabbitTemplate template = new RabbitTemplate(connectionFactory);

        template.setMessageConverter(new SimpleMessageConverter());

        return template;
    }

    @Bean
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(
            ConnectionFactory connectionFactory
    ) {

        SimpleRabbitListenerContainerFactory factory =
                new SimpleRabbitListenerContainerFactory();

        factory.setConnectionFactory(connectionFactory);

        // Failed messages go to the Dead Letter Queue.
        factory.setDefaultRequeueRejected(false);

        return factory;
    }
}