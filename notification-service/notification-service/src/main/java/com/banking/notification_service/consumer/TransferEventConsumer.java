package com.banking.notification_service.consumer;

import com.banking.notification_service.dto.TransferEventPayload;
import com.banking.notification_service.service.NotificationService;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
public class TransferEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(TransferEventConsumer.class);

    private final ObjectMapper objectMapper;
    private final NotificationService notificationService;

    public TransferEventConsumer(
            ObjectMapper objectMapper,
            NotificationService notificationService) {
        this.objectMapper = objectMapper;
        this.notificationService = notificationService;
    }

    @KafkaListener(
            topics = "${app.kafka.topic.transactions}",
            groupId = "${spring.kafka.consumer.group-id}"
    )
    public void onTransferEvent(ConsumerRecord<String, String> record) {
        log.info("Received Kafka record topic={} partition={} offset={} key={}",
                record.topic(), record.partition(), record.offset(), record.key());

        TransferEventPayload payload = objectMapper.readValue(record.value(), TransferEventPayload.class);
        notificationService.processTransferEvent(payload);
    }
}