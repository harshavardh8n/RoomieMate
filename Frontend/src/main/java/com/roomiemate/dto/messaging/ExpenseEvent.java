package com.roomiemate.dto.messaging;

import java.math.BigDecimal;
import java.util.UUID;

public class ExpenseEvent {

    private String eventType;
    private UUID roomId;
    private String actorEmail;
    private BigDecimal amount;
    private String details;

    public ExpenseEvent() {}

    public ExpenseEvent(String eventType, UUID roomId, String actorEmail, BigDecimal amount, String details) {
        this.eventType = eventType;
        this.roomId = roomId;
        this.actorEmail = actorEmail;
        this.amount = amount;
        this.details = details;
    }

    public String getEventType() { return eventType; }
    public void setEventType(String eventType) { this.eventType = eventType; }

    public UUID getRoomId() { return roomId; }
    public void setRoomId(UUID roomId) { this.roomId = roomId; }

    public String getActorEmail() { return actorEmail; }
    public void setActorEmail(String actorEmail) { this.actorEmail = actorEmail; }

    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }

    public String getDetails() { return details; }
    public void setDetails(String details) { this.details = details; }
}
