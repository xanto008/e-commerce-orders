package com.santi.b2chat.service;

import com.santi.b2chat.event.OrderCompletedEvent;
import com.santi.b2chat.event.OrderCreatedEvent;
import com.santi.b2chat.event.OrderCreationFailedEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Service
public class NotificationService {

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onOrderCreated(OrderCreatedEvent event) {
        log.info("Notificacion enviada: orden recibida - orderId={} (hilo={})",
                event.orderId(), Thread.currentThread().getName());
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onOrderCompleted(OrderCompletedEvent event) {
        log.info("Notificacion enviada: orden completada - orderId={} (hilo={})",
                event.orderId(), Thread.currentThread().getName());
    }

    // Evento plano (no @TransactionalEventListener): se publica desde el
    // AsyncUncaughtExceptionHandler despues de que la transaccion de la orden
    // ya hizo rollback y se cerro, asi que no hay transaccion activa a la cual
    // engancharse (AFTER_COMMIT nunca dispararia).
    @Async
    @EventListener
    public void onOrderCreationFailed(OrderCreationFailedEvent event) {
        log.warn("Notificacion enviada: fallo en creacion de orden - userId={}, motivo={} (hilo={})",
                event.userId(), event.reason(), Thread.currentThread().getName());
    }
}
