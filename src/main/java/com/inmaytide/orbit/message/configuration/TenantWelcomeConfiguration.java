package com.inmaytide.orbit.message.configuration;

import com.inmaytide.orbit.framework.core.domain.dto.TenantWelcome;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.listener.ContainerProperties;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

/** Keeps welcome events available during temporary message database outages. */
@Configuration
public class TenantWelcomeConfiguration {

    /** Returns the registration topic shared with IAM. */
    @Bean
    NewTopic tenantWelcomeTopic() {
        return TopicBuilder.name(TenantWelcome.TOPIC).build();
    }

    /** Returns a record-level listener factory using the configured Kafka consumer. */
    @Bean
    ConcurrentKafkaListenerContainerFactory<String, String> tenantWelcomeKafkaListenerContainerFactory(
            ConsumerFactory<String, String> consumerFactory) {
        var factory = new ConcurrentKafkaListenerContainerFactory<String, String>();
        factory.setConsumerFactory(consumerFactory);
        factory.getContainerProperties().setAckMode(ContainerProperties.AckMode.RECORD);
        factory.setCommonErrorHandler(new DefaultErrorHandler(new FixedBackOff(5000, FixedBackOff.UNLIMITED_ATTEMPTS)));
        return factory;
    }
}
