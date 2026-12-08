package com.banking.transaction_service.service;

import com.banking.transaction_service.entity.OutboxEvent;
import com.banking.transaction_service.repository.OutboxEventRepository;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    private final OutboxEventRepository outboxEventRepository;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final String transactionsTopic;
    private final int batchSize;

    public OutboxRelay(
            OutboxEventRepository outboxEventRepository,
            KafkaTemplate<String, String> kafkaTemplate,
            @Value("${app.kafka.topic.transactions}") String transactionsTopic,
            @Value("${app.outbox.batch-size:20}") int batchSize) {
        this.outboxEventRepository = outboxEventRepository;
        this.kafkaTemplate = kafkaTemplate;
        this.transactionsTopic = transactionsTopic;
        this.batchSize = batchSize;
    }

    @Scheduled(fixedDelayString = "${app.outbox.poll-interval-ms:2000}")
    @Transactional
    public void publishPendingEvents() {
        List<OutboxEvent> pendingEvents = outboxEventRepository.findPendingBatchForUpdate(batchSize);
        if (pendingEvents.isEmpty()) {
            return;
        }

        for (OutboxEvent event : pendingEvents) {
            try {
                ProducerRecord<String, String> record = new ProducerRecord<>(
                        transactionsTopic,
                        event.getAggregateId().toString(),
                        event.getPayload()
                );
                record.headers().add("eventId", event.getId().toString().getBytes(StandardCharsets.UTF_8));
                record.headers().add("eventType", event.getEventType().getBytes(StandardCharsets.UTF_8));

                kafkaTemplate.send(record).get(5, TimeUnit.SECONDS);

                event.markSent();
                log.info("Published outbox event {} ({}) for transaction {}",
                        event.getId(), event.getEventType(), event.getAggregateId());
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                log.warn("Outbox relay interrupted while publishing event {}", event.getId());
                break;
            } catch (Exception ex) {
                event.incrementRetry();
                log.warn("Failed to publish outbox event {} (attempt {}): {}",
                        event.getId(), event.getRetryCount(), ex.getMessage());
                break;
            }
        }
    }
}