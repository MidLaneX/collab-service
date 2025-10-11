package com.midlinex.collab_service.config;

import com.midlinex.collab_service.dto.*;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.*;
import org.springframework.kafka.listener.CommonErrorHandler;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.serializer.ErrorHandlingDeserializer;
import org.springframework.kafka.support.serializer.JsonDeserializer;
import org.springframework.kafka.support.serializer.JsonSerializer;
import org.springframework.util.backoff.FixedBackOff;

import java.util.HashMap;
import java.util.Map;

@Configuration
@EnableKafka
@Slf4j
public class KafkaConfig {

    @Value("${spring.kafka.bootstrap-servers}")
    private String bootstrapServers;

    @Value("${spring.kafka.consumer.group-id}")
    private String groupId;

    @Bean
    public CommonErrorHandler errorHandler() {
        DefaultErrorHandler handler = new DefaultErrorHandler(new FixedBackOff(1000L, 2));
        handler.addNotRetryableExceptions(IllegalArgumentException.class);
        return handler;
    }

    @Bean
    public ProducerFactory<String, Object> producerFactory() {
        Map<String, Object> configProps = new HashMap<>();
        configProps.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        configProps.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        configProps.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, JsonSerializer.class);
        return new DefaultKafkaProducerFactory<>(configProps);
    }

    @Bean
    public KafkaTemplate<String, Object> kafkaTemplate() {
        return new KafkaTemplate<>(producerFactory());
    }

    // Generic consumer factory - creates specific deserializers based on target type
    private <T> ConsumerFactory<String, T> createConsumerFactory(Class<T> targetType) {
        Map<String, Object> props = new HashMap<>();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        props.put(ConsumerConfig.GROUP_ID_CONFIG, groupId);
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, ErrorHandlingDeserializer.class);
        props.put(ErrorHandlingDeserializer.VALUE_DESERIALIZER_CLASS, JsonDeserializer.class.getName());
        props.put(JsonDeserializer.TRUSTED_PACKAGES, 
                "com.midlane.project_management_tool_user_service.dto,com.midlinex.collab_service.dto,*");
        props.put(JsonDeserializer.USE_TYPE_INFO_HEADERS, false);
        props.put(JsonDeserializer.VALUE_DEFAULT_TYPE, targetType.getName());
        
        return new DefaultKafkaConsumerFactory<>(props, new StringDeserializer(),
                new JsonDeserializer<>(targetType, false));
    }

    // Listener factories for each event type
    @Bean(name = "userRegisteredKafkaListenerContainerFactory")
    public ConcurrentKafkaListenerContainerFactory<String, UserRegisteredEvent> userRegisteredKafkaListenerContainerFactory() {
        ConcurrentKafkaListenerContainerFactory<String, UserRegisteredEvent> factory = 
                new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(createConsumerFactory(UserRegisteredEvent.class));
        factory.setCommonErrorHandler(errorHandler());
        return factory;
    }

    @Bean(name = "teamCreatedKafkaListenerContainerFactory")
    public ConcurrentKafkaListenerContainerFactory<String, TeamCreatedEvent> teamCreatedKafkaListenerContainerFactory() {
        ConcurrentKafkaListenerContainerFactory<String, TeamCreatedEvent> factory = 
                new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(createConsumerFactory(TeamCreatedEvent.class));
        factory.setCommonErrorHandler(errorHandler());
        return factory;
    }

    @Bean(name = "memberAddedToTeamKafkaListenerContainerFactory")
    public ConcurrentKafkaListenerContainerFactory<String, MemberAddedToTeamEvent> memberAddedToTeamKafkaListenerContainerFactory() {
        ConcurrentKafkaListenerContainerFactory<String, MemberAddedToTeamEvent> factory = 
                new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(createConsumerFactory(MemberAddedToTeamEvent.class));
        factory.setCommonErrorHandler(errorHandler());
        return factory;
    }

    @Bean(name = "teamMemberRemovedKafkaListenerContainerFactory")
    public ConcurrentKafkaListenerContainerFactory<String, TeamMemberRemovedEvent> teamMemberRemovedKafkaListenerContainerFactory() {
        ConcurrentKafkaListenerContainerFactory<String, TeamMemberRemovedEvent> factory = 
                new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(createConsumerFactory(TeamMemberRemovedEvent.class));
        factory.setCommonErrorHandler(errorHandler());
        return factory;
    }

    @Bean(name = "teamMemberAddedKafkaListenerContainerFactory")
    public ConcurrentKafkaListenerContainerFactory<String, TeamMemberAddedEvent> teamMemberAddedKafkaListenerContainerFactory() {
        ConcurrentKafkaListenerContainerFactory<String, TeamMemberAddedEvent> factory = 
                new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(createConsumerFactory(TeamMemberAddedEvent.class));
        factory.setCommonErrorHandler(errorHandler());
        return factory;
    }
}