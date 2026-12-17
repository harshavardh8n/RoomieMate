package com.roomiemate.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.roomiemate.dto.messaging.ExpenseEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.stereotype.Component;

/**
 * Publishes expense and settlement events to the ActiveMQ queue
 * so audit logging runs asynchronously outside the ledger transaction.
 */
@Component
public class ExpenseEventProducer {

    public static final String QUEUE_NAME = "roomiemate.expense.events";
    private static final Logger log = LoggerFactory.getLogger(ExpenseEventProducer.class);

    private final JmsTemplate jmsTemplate;
    private final ObjectMapper objectMapper;

    public ExpenseEventProducer(JmsTemplate jmsTemplate, ObjectMapper objectMapper) {
        this.jmsTemplate = jmsTemplate;
        this.objectMapper = objectMapper;
    }

    public void publish(ExpenseEvent event) {
        try {
            String payload = objectMapper.writeValueAsString(event);
            jmsTemplate.convertAndSend(QUEUE_NAME, payload);
            log.debug("Published {} event for room {}", event.getEventType(), event.getRoomId());
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize ExpenseEvent for room {}", event.getRoomId(), e);
        } catch (Exception e) {
            // Do not fail the core ledger write if the broker is temporarily unavailable
            log.warn("Failed to publish {} event to ActiveMQ: {}", event.getEventType(), e.getMessage());
        }
    }
}
