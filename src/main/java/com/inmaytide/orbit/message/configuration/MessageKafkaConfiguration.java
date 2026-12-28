package com.inmaytide.orbit.message.configuration;

import com.inmaytide.orbit.framework.core.domain.dto.MessageCreateEvent;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.listener.ContainerProperties;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

/** Keeps message events available during temporary message database outages. */
@Configuration
public class MessageKafkaConfiguration {

    /** Returns the creation topic shared with message producers. */
    @Bean
    NewTopic messageCreateTopic() {
        return TopicBuilder.name(MessageCreateEvent.TOPIC).build();
    }

    /** Returns a record-level listener factory using the configured Kafka consumer. */
    @Bean
    ConcurrentKafkaListenerContainerFactory<String, String> messageCreateKafkaListenerContainerFactory(ConsumerFactory<String, String> consumerFactory) {
        var factory = new ConcurrentKafkaListenerContainerFactory<String, String>();
        factory.setConsumerFactory(consumerFactory);
        factory.getContainerProperties().setAckMode(ContainerProperties.AckMode.RECORD);
        var handler = new DefaultErrorHandler(new FixedBackOff(5000, FixedBackOff.UNLIMITED_ATTEMPTS));
        // A malformed envelope cannot recover through database retries.
        handler.addNotRetryableExceptions(tools.jackson.core.JacksonException.class);
        factory.setCommonErrorHandler(handler);
        return factory;
    }
}
