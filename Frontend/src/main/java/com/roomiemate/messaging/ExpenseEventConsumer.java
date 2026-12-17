package com.roomiemate.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.roomiemate.dto.messaging.ExpenseEvent;
import com.roomiemate.entity.AuditLog;
import com.roomiemate.repository.AuditLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.stereotype.Component;

/**
 * Asynchronously consumes expense and settlement events from ActiveMQ
 * and persists corresponding audit log records.
 */
@Component
public class ExpenseEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(ExpenseEventConsumer.class);

    private final AuditLogRepository auditLogRepository;
    private final ObjectMapper objectMapper;

    public ExpenseEventConsumer(AuditLogRepository auditLogRepository, ObjectMapper objectMapper) {
        this.auditLogRepository = auditLogRepository;
        this.objectMapper = objectMapper;
    }

    @JmsListener(destination = ExpenseEventProducer.QUEUE_NAME)
    public void handleExpenseEvent(String payload) {
        try {
            ExpenseEvent event = objectMapper.readValue(payload, ExpenseEvent.class);
            AuditLog auditLog = new AuditLog(
                    event.getEventType(),
                    event.getRoomId(),
                    event.getActorEmail(),
                    event.getAmount(),
                    event.getDetails()
            );
            auditLogRepository.save(auditLog);
            log.info("Recorded audit log [{}] for room {} by {}",
                    event.getEventType(), event.getRoomId(), event.getActorEmail());
        } catch (Exception e) {
            log.error("Failed to process ActiveMQ message: {}", payload, e);
        }
    }
}
