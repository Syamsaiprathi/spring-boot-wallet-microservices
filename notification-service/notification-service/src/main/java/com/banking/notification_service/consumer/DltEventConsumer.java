package com.banking.notification_service.consumer;

import java.nio.charset.StandardCharsets;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.stereotype.Component;

@Component
public class DltEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(DltEventConsumer.class);

    @KafkaListener(
            topics = "${app.kafka.topic.transactions-dlt}",
            groupId = "${spring.kafka.consumer.group-id}-dlt"
    )
    public void onDeadLetterEvent(ConsumerRecord<String, String> record) {
        String errorMessage = readHeader(record, KafkaHeaders.DLT_EXCEPTION_MESSAGE);
        log.error("DLT message received [topic={}, partition={}, offset={}, key={}, error={}]: {}",
                record.topic(), record.partition(), record.offset(), record.key(), errorMessage, record.value());
    }

    private String readHeader(ConsumerRecord<String, String> record, String headerName) {
        Header header = record.headers().lastHeader(headerName);
        return header != null ? new String(header.value(), StandardCharsets.UTF_8) : "unknown";
    }
}