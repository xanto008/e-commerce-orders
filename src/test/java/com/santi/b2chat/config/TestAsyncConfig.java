package com.santi.b2chat.config;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.core.task.SyncTaskExecutor;
import org.springframework.core.task.TaskExecutor;

// Solo para tests: reemplaza el executor de @Async por uno que corre
// sincronico, en el mismo hilo que llama. Spring Boot solo crea su
// applicationTaskExecutor por defecto si no encuentra ningun otro bean
// Executor en el contexto (@ConditionalOnMissingBean) -- al definir este
// bean, AsyncConfig (que devuelve null en getAsyncExecutor(), es decir
// "usa el que haya en el contexto") termina usando este en su lugar.
// No se toca ninguna linea de codigo de produccion.
@TestConfiguration
public class TestAsyncConfig {

    @Bean
    public TaskExecutor taskExecutor() {
        return new SyncTaskExecutor();
    }
}
