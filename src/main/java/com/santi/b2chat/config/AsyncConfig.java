package com.santi.b2chat.config;

import com.santi.b2chat.event.OrderCreationFailedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.AsyncConfigurer;

import java.lang.reflect.Method;
import java.util.concurrent.Executor;

@Slf4j
@Configuration
@RequiredArgsConstructor
public class AsyncConfig implements AsyncConfigurer {

    private final ApplicationEventPublisher eventPublisher;

    @Override
    public Executor getAsyncExecutor() {
        // null = usar el executor por defecto autoconfigurado por Spring
        // Boot (el mismo que usa NotificationService)
        return null;
    }

    @Override
    public AsyncUncaughtExceptionHandler getAsyncUncaughtExceptionHandler() {
        return (Throwable ex, Method method, Object... params) -> {
            log.error("Fallo no capturado en metodo asincrono '{}'", method.getName(), ex);

            // OrderService.create(Long userId, OrderRequest request): el
            // primer parametro de la llamada original es el userId.
            if (params.length > 0 && params[0] instanceof Long userId) {
                eventPublisher.publishEvent(new OrderCreationFailedEvent(userId, ex.getMessage()));
            }
        };
    }
}
