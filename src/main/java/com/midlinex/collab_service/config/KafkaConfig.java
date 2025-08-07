package com.midlinex.collab_service.config;

import java.util.HashMap;
import java.util.Map;

import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.config.TopicConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.listener.ContainerProperties;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.serializer.ErrorHandlingDeserializer;
import org.springframework.kafka.support.serializer.JsonDeserializer;
import org.springframework.kafka.support.serializer.JsonSerializer;
import org.springframework.util.backoff.FixedBackOff;

@Configuration
@EnableKafka
public class KafkaConfig {

    @Value("${spring.kafka.bootstrap-servers}")
    private String bootstrapServers;

    @Value("${spring.kafka.consumer.group-id}")
    private String groupId;

    @Value("${kafka.topics.chat-messages}")
    private String chatMessagesTopic;

    @Value("${kafka.topics.file-uploads}")
    private String fileUploadsTopic;

    @Value("${kafka.topics.typing-indicators}")
    private String typingIndicatorsTopic;

    @Value("${kafka.topics.read-receipts}")
    private String readReceiptsTopic;

    @Value("${kafka.topics.user-status}")
    private String userStatusTopic;

    // Producer Configuration with Enhanced Settings
    @Bean
    public ProducerFactory<String, Object> producerFactory() {
        Map<String, Object> configProps = new HashMap<>();
        configProps.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        configProps.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        configProps.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, JsonSerializer.class);
        configProps.put(JsonSerializer.ADD_TYPE_INFO_HEADERS, false);
        
        // Enhanced reliability and performance settings
        configProps.put(ProducerConfig.ACKS_CONFIG, "all"); // Wait for all in-sync replicas
        configProps.put(ProducerConfig.RETRIES_CONFIG, Integer.MAX_VALUE); // Infinite retries
        configProps.put(ProducerConfig.MAX_IN_FLIGHT_REQUESTS_PER_CONNECTION, 1); // Maintain order
        configProps.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, true); // Exactly once semantics
        configProps.put(ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG, 300000); // 5 minutes
        configProps.put(ProducerConfig.REQUEST_TIMEOUT_MS_CONFIG, 30000); // 30 seconds
        configProps.put(ProducerConfig.RETRY_BACKOFF_MS_CONFIG, 1000); // 1 second backoff
        
        // Performance optimizations
        configProps.put(ProducerConfig.BATCH_SIZE_CONFIG, 16384); // 16KB batch size
        configProps.put(ProducerConfig.LINGER_MS_CONFIG, 10); // Wait 10ms for batching
        configProps.put(ProducerConfig.COMPRESSION_TYPE_CONFIG, "snappy"); // Fast compression
        configProps.put(ProducerConfig.BUFFER_MEMORY_CONFIG, 33554432); // 32MB buffer
        
        return new DefaultKafkaProducerFactory<>(configProps);
    }

    @Bean
    public KafkaTemplate<String, Object> kafkaTemplate() {
        KafkaTemplate<String, Object> template = new KafkaTemplate<>(producerFactory());
        // Set default topic for convenience
        template.setDefaultTopic(chatMessagesTopic);
        return template;
    }

    // Enhanced Consumer Configuration with Error Handling
    @Bean
    public ConsumerFactory<String, Object> consumerFactory() {
        Map<String, Object> configProps = new HashMap<>();
        configProps.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        configProps.put(ConsumerConfig.GROUP_ID_CONFIG, groupId);
        
        // Use ErrorHandlingDeserializer to handle serialization exceptions
        configProps.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, ErrorHandlingDeserializer.class);
        configProps.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, ErrorHandlingDeserializer.class);
        
        // Configure the actual deserializers as delegates
        configProps.put(ErrorHandlingDeserializer.KEY_DESERIALIZER_CLASS, StringDeserializer.class);
        configProps.put(ErrorHandlingDeserializer.VALUE_DESERIALIZER_CLASS, JsonDeserializer.class);
        
        // JsonDeserializer configuration
        configProps.put(JsonDeserializer.TRUSTED_PACKAGES, "*");
        configProps.put(JsonDeserializer.USE_TYPE_INFO_HEADERS, false);
        configProps.put(JsonDeserializer.VALUE_DEFAULT_TYPE, Object.class);
        
        // Enhanced consumer settings for reliability and performance
        configProps.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        configProps.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false); // Manual commit for reliability
        configProps.put(ConsumerConfig.SESSION_TIMEOUT_MS_CONFIG, 30000); // 30 seconds
        configProps.put(ConsumerConfig.HEARTBEAT_INTERVAL_MS_CONFIG, 10000); // 10 seconds
        configProps.put(ConsumerConfig.MAX_POLL_RECORDS_CONFIG, 500); // Process 500 records per poll
        configProps.put(ConsumerConfig.MAX_POLL_INTERVAL_MS_CONFIG, 300000); // 5 minutes max poll interval
        configProps.put(ConsumerConfig.FETCH_MIN_BYTES_CONFIG, 1024); // Min 1KB per fetch
        configProps.put(ConsumerConfig.FETCH_MAX_WAIT_MS_CONFIG, 500); // Max 500ms wait
        configProps.put(ConsumerConfig.CONNECTIONS_MAX_IDLE_MS_CONFIG, 540000); // 9 minutes idle timeout
        
        return new DefaultKafkaConsumerFactory<>(configProps);
    }

    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, Object> kafkaListenerContainerFactory() {
        ConcurrentKafkaListenerContainerFactory<String, Object> factory = new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(consumerFactory());
        
        // Enhanced container settings
        factory.setConcurrency(3); // Process with 3 threads per topic
        factory.getContainerProperties().setAckMode(ContainerProperties.AckMode.MANUAL_IMMEDIATE);
        factory.getContainerProperties().setSyncCommits(true); // Synchronous commits for reliability
        
        // Enhanced error handling with custom error handler for deserialization exceptions
        DefaultErrorHandler errorHandler = new DefaultErrorHandler(new FixedBackOff(1000L, 3L)); // 3 retries with 1s delay
        
        // Don't retry for deserialization errors and bad data
        errorHandler.addNotRetryableExceptions(
            IllegalArgumentException.class,
            org.springframework.kafka.support.serializer.DeserializationException.class,
            org.apache.kafka.common.errors.SerializationException.class
        );
        
        // Set a dead letter handler for failed messages (optional)
        errorHandler.setRetryListeners((record, ex, deliveryAttempt) -> {
            System.err.println("Kafka retry attempt " + deliveryAttempt + " for record: " + record + ", exception: " + ex.getMessage());
        });
        
        factory.setCommonErrorHandler(errorHandler);
        
        return factory;
    }

    // Enhanced Topic Creation with Optimized Settings
    @Bean
    public NewTopic chatMessagesTopic() {
        return createOptimizedTopic(chatMessagesTopic, 6, (short) 1, "7 days", true);
    }

    @Bean
    public NewTopic fileUploadsTopic() {
        return createOptimizedTopic(fileUploadsTopic, 3, (short) 1, "30 days", false);
    }

    @Bean
    public NewTopic typingIndicatorsTopic() {
        return createOptimizedTopic(typingIndicatorsTopic, 3, (short) 1, "1 hour", false);
    }

    @Bean
    public NewTopic readReceiptsTopic() {
        return createOptimizedTopic(readReceiptsTopic, 3, (short) 1, "7 days", true);
    }

    @Bean
    public NewTopic userStatusTopic() {
        return createOptimizedTopic(userStatusTopic, 3, (short) 1, "24 hours", false);
    }

    /**
     * Create optimized topic with custom settings
     */
    private NewTopic createOptimizedTopic(String topicName, int partitions, short replicationFactor, 
                                        String retentionPeriod, boolean enableCompaction) {
        NewTopic topic = new NewTopic(topicName, partitions, replicationFactor);
        
        Map<String, String> configs = new HashMap<>();
        
        // Retention settings
        configs.put(TopicConfig.RETENTION_MS_CONFIG, convertRetentionToMs(retentionPeriod));
        configs.put(TopicConfig.RETENTION_BYTES_CONFIG, "1073741824"); // 1GB per partition
        
        // Performance settings
        configs.put(TopicConfig.SEGMENT_MS_CONFIG, "86400000"); // 1 day segments
        configs.put(TopicConfig.SEGMENT_BYTES_CONFIG, "104857600"); // 100MB segments
        configs.put(TopicConfig.MIN_IN_SYNC_REPLICAS_CONFIG, "1"); // At least 1 replica
        
        // Cleanup settings
        if (enableCompaction) {
            configs.put(TopicConfig.CLEANUP_POLICY_CONFIG, "compact,delete");
            configs.put(TopicConfig.MIN_CLEANABLE_DIRTY_RATIO_CONFIG, "0.5");
            configs.put(TopicConfig.DELETE_RETENTION_MS_CONFIG, "86400000"); // 1 day
        } else {
            configs.put(TopicConfig.CLEANUP_POLICY_CONFIG, "delete");
        }
        
        // Compression
        configs.put(TopicConfig.COMPRESSION_TYPE_CONFIG, "snappy");
        
        // Indexing for better performance
        configs.put(TopicConfig.INDEX_INTERVAL_BYTES_CONFIG, "4096"); // 4KB index interval
        
        topic.configs(configs);
        return topic;
    }

    /**
     * Convert human-readable retention period to milliseconds
     */
    private String convertRetentionToMs(String retention) {
        if (retention.endsWith(" days")) {
            int days = Integer.parseInt(retention.replace(" days", ""));
            return String.valueOf(days * 24 * 60 * 60 * 1000L);
        } else if (retention.endsWith(" hours")) {
            int hours = Integer.parseInt(retention.replace(" hours", ""));
            return String.valueOf(hours * 60 * 60 * 1000L);
        } else if (retention.endsWith(" hour")) {
            return String.valueOf(60 * 60 * 1000L);
        }
        return "604800000"; // Default 7 days
    }
}
