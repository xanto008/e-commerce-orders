package com.santi.b2chat.event;

public record OrderCreationFailedEvent(Long userId, String reason) {
}
