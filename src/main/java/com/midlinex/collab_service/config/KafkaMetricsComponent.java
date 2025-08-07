package com.midlinex.collab_service.config;

import java.util.concurrent.atomic.AtomicLong;

import org.springframework.stereotype.Component;

import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;

/**
 * Kafka metrics and monitoring component
 */
@Component
@Slf4j
public class KafkaMetricsComponent {

    private final AtomicLong messagesProduced = new AtomicLong(0);
    private final AtomicLong messagesConsumed = new AtomicLong(0);
    private final AtomicLong processingErrors = new AtomicLong(0);
    
    public KafkaMetricsComponent(MeterRegistry meterRegistry) {
        // Register custom metrics
        meterRegistry.gauge("kafka.messages.produced", messagesProduced);
        meterRegistry.gauge("kafka.messages.consumed", messagesConsumed);
        meterRegistry.gauge("kafka.processing.errors", processingErrors);
    }
    
    public void incrementMessagesProduced() {
        messagesProduced.incrementAndGet();
    }
    
    public void incrementMessagesConsumed() {
        messagesConsumed.incrementAndGet();
    }
    
    public void incrementProcessingErrors() {
        processingErrors.incrementAndGet();
    }
    
    public long getMessagesProduced() {
        return messagesProduced.get();
    }
    
    public long getMessagesConsumed() {
        return messagesConsumed.get();
    }
    
    public long getProcessingErrors() {
        return processingErrors.get();
    }
}
