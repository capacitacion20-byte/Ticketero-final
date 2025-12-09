# Propuesta Técnica: Sistema Ticketero Digital

**Proyecto:** Sistema de Gestión de Tickets para Atención en Sucursales  
**Versión:** 1.0  
**Fecha:** Diciembre 2025  
**Arquitecto:** Senior Java Developer  

---

## 1. Decisión Arquitectónica Principal

### **Monolito Modular con Java 21 + Spring Boot 3.2**

**Justificación:**
- **Simplicidad operacional**: Una sola aplicación para desplegar y monitorear
- **Escala apropiada**: 25K tickets/día es perfectamente manejable por un monolito bien diseñado
- **Desarrollo ágil**: Menos complejidad de red, transacciones distribuidas y debugging
- **Costo-beneficio**: Infraestructura más simple, menos overhead operacional

---

## 2. Módulos del Sistema

### **Estructura Modular**
```
ticketing/          # Gestión de tickets y colas
├── domain/         # Entidades, agregados, value objects
├── application/    # Casos de uso, servicios de aplicación
└── infrastructure/ # Repositorios, adaptadores

notification/       # Integración con Telegram
├── domain/         # Eventos de notificación
├── application/    # Orquestación de mensajes
└── infrastructure/ # Cliente Telegram, templates

monitoring/         # Dashboard y métricas
├── domain/         # Métricas, alertas
├── application/    # Agregación de datos
└── infrastructure/ # WebSocket, cache

audit/             # Trazabilidad y logs
├── domain/        # Eventos de auditoría
└── infrastructure/ # Persistencia de eventos
```

---

## 3. Diseño del Dominio

### **Agregados Principales**

```java
// Agregado Ticket - Raíz del dominio
public class Ticket {
    private TicketId id;
    private CustomerId customerId;
    private QueueType queueType;
    private TicketStatus status;
    private LocalDateTime createdAt;
    private ExecutiveId assignedExecutive;
    private List<TicketEvent> events;
}

// Value Objects esenciales
public record TicketId(String value) {}
public record CustomerId(String rut) {}
public enum QueueType { CAJA, PERSONAL_BANKER, EMPRESAS, GERENCIA }
public enum TicketStatus { WAITING, NOTIFIED, ASSIGNED, COMPLETED, CANCELLED }
```

### **Servicios de Dominio**
```java
@Service
public class QueueCalculatorService {
    public QueuePosition calculatePosition(TicketId ticketId, QueueType queueType);
    public Duration estimateWaitTime(QueuePosition position, QueueType queueType);
}

@Service
public class TicketAssignmentService {
    public Optional<ExecutiveId> findNextAvailableExecutive(QueueType queueType);
    public void assignTicket(TicketId ticketId, ExecutiveId executiveId);
}
```

---

## 4. Estructura del Proyecto Spring Boot 3.2

```
src/main/java/com/bank/ticketing/
├── TicketingApplication.java
├── config/
│   ├── DatabaseConfig.java
│   ├── TelegramConfig.java
│   └── WebSocketConfig.java
├── shared/
│   ├── domain/          # Interfaces, excepciones base
│   ├── infrastructure/  # Configuraciones compartidas
│   └── application/     # DTOs compartidos
├── ticketing/
│   ├── domain/
│   ├── application/
│   │   ├── TicketService.java
│   │   ├── QueueService.java
│   │   └── dto/
│   └── infrastructure/
│       ├── persistence/
│       └── web/
├── notification/
├── monitoring/
└── audit/

src/main/resources/
├── application.yml
├── db/migration/        # Flyway migrations
└── templates/           # Telegram message templates
```

---

## 5. Estrategia de Persistencia PostgreSQL

### **Esquema de Base de Datos**
```sql
-- Tabla principal optimizada para consultas frecuentes
CREATE TABLE tickets (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    customer_id VARCHAR(20) NOT NULL,
    queue_type VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    assigned_executive_id UUID,
    completed_at TIMESTAMP,
    -- Índices para performance
    INDEX idx_queue_status (queue_type, status, created_at),
    INDEX idx_customer_active (customer_id) WHERE status IN ('WAITING', 'NOTIFIED', 'ASSIGNED')
);

CREATE TABLE executives (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(100) NOT NULL,
    queue_types VARCHAR(100)[], -- Array para múltiples colas
    status VARCHAR(20) NOT NULL DEFAULT 'AVAILABLE',
    current_ticket_id UUID REFERENCES tickets(id)
);

-- Event sourcing ligero para auditoría
CREATE TABLE ticket_events (
    id BIGSERIAL PRIMARY KEY,
    ticket_id UUID NOT NULL REFERENCES tickets(id),
    event_type VARCHAR(50) NOT NULL,
    event_data JSONB,
    occurred_at TIMESTAMP NOT NULL DEFAULT NOW()
);
```

### **Migraciones con Flyway**
**¿Por qué Flyway?**
- **Simplicidad**: SQL puro, fácil de entender y revisar
- **Versionado claro**: V1__initial_schema.sql, V2__add_executives.sql
- **Rollback manual**: Más control en entorno financiero

```yaml
# application.yml
spring:
  flyway:
    locations: classpath:db/migration
    baseline-on-migrate: true
    validate-on-migrate: true
```

---

## 6. Integraciones Externas

### **Telegram Bot API**
```java
@Component
public class TelegramNotificationService {
    private final TelegramBotClient telegramClient;
    private final MessageTemplateService templateService;
    
    @Async("notificationExecutor")
    public CompletableFuture<Void> sendNotification(NotificationEvent event) {
        // Retry con exponential backoff
        // Circuit breaker para fallos de Telegram
    }
}
```

### **Configuración de Resilience**
```java
@Configuration
public class ResilienceConfig {
    
    @Bean
    public RetryTemplate telegramRetryTemplate() {
        return RetryTemplate.builder()
            .maxAttempts(3)
            .exponentialBackoff(Duration.ofSeconds(30), 2, Duration.ofMinutes(2))
            .build();
    }
}
```

---

## 7. Stack Tecnológico

### **Dependencias Principales**
```xml
<!-- Spring Boot 3.2 con Java 21 -->
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-web</artifactId>
</dependency>

<!-- JPA con PostgreSQL -->
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-data-jpa</artifactId>
</dependency>

<!-- WebSocket para dashboard en tiempo real -->
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-websocket</artifactId>
</dependency>

<!-- Flyway para migraciones -->
<dependency>
    <groupId>org.flywaydb</groupId>
    <artifactId>flyway-core</artifactId>
</dependency>

<!-- Resilience4j para circuit breaker -->
<dependency>
    <groupId>io.github.resilience4j</groupId>
    <artifactId>resilience4j-spring-boot3</artifactId>
</dependency>
```

---

## 8. Estrategia de Deployment

### **Containerización Simple**
```dockerfile
FROM eclipse-temurin:21-jre-alpine
COPY target/ticketing-system.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app.jar"]
```

### **Docker Compose para Desarrollo**
```yaml
services:
  app:
    build: .
    ports:
      - "8080:8080"
    environment:
      - SPRING_PROFILES_ACTIVE=dev
    depends_on:
      - postgres
      
  postgres:
    image: postgres:16-alpine
    environment:
      POSTGRES_DB: ticketing
      POSTGRES_USER: tickets
      POSTGRES_PASSWORD: dev123
    volumes:
      - postgres_data:/var/lib/postgresql/data
```

---

## 9. Buenas Prácticas Java 21 + Spring Boot 3.2

### **Records para DTOs**
```java
public record CreateTicketRequest(
    String customerId,
    QueueType queueType,
    String telegramChatId
) {}

public record TicketResponse(
    String ticketId,
    int queuePosition,
    Duration estimatedWait,
    LocalDateTime createdAt
) {}
```

### **Virtual Threads para I/O**
```java
@Configuration
public class AsyncConfig {
    
    @Bean("notificationExecutor")
    public Executor notificationExecutor() {
        return Executors.newVirtualThreadPerTaskExecutor();
    }
}
```

### **Pattern Matching (Java 21)**
```java
public String formatNotificationMessage(NotificationEvent event) {
    return switch (event) {
        case TicketCreatedEvent(var ticket) -> 
            "Ticket #%s creado. Posición: %d".formatted(ticket.getId(), ticket.getPosition());
        case TicketAssignedEvent(var ticket, var executive) -> 
            "Su turno está listo. Módulo: %s".formatted(executive.getModule());
        case PreNotificationEvent(var ticket) -> 
            "Quedan 3 personas. Acérquese a sucursal";
    };
}
```

---

## 10. Observabilidad y Monitoreo

### **Métricas con Micrometer**
```java
@Component
public class TicketMetrics {
    private final Counter ticketsCreated;
    private final Timer notificationLatency;
    
    public TicketMetrics(MeterRegistry registry) {
        this.ticketsCreated = Counter.builder("tickets.created")
            .tag("queue.type", "")
            .register(registry);
    }
}
```

### **Health Checks**
```java
@Component
public class TelegramHealthIndicator implements HealthIndicator {
    @Override
    public Health health() {
        return telegramClient.isHealthy() ? 
            Health.up().build() : 
            Health.down().withDetail("telegram", "unreachable").build();
    }
}
```

---

## 11. Seguridad

### **Encriptación de Datos Sensibles**
```java
@Entity
public class Customer {
    @Convert(converter = EncryptedStringConverter.class)
    private String phoneNumber;
    
    @Convert(converter = EncryptedStringConverter.class)
    private String nationalId;
}
```

### **Rate Limiting**
```java
@RestController
@RateLimiter(name = "ticket-creation", fallbackMethod = "rateLimitFallback")
public class TicketController {
    // Limitar creación de tickets por cliente
}
```

---

## 12. Plan de Implementación

### **Fase 1: Core MVP (2-3 semanas)**
- Módulo ticketing básico
- Persistencia PostgreSQL
- API REST para creación de tickets

### **Fase 2: Notificaciones (1-2 semanas)**
- Integración Telegram
- Sistema de eventos
- Retry y circuit breaker

### **Fase 3: Dashboard (1-2 semanas)**
- WebSocket para tiempo real
- Métricas básicas
- Panel de supervisión

### **Fase 4: Optimización (1 semana)**
- Performance tuning
- Observabilidad completa
- Documentación final

---

## Conclusión

Esta arquitectura prioriza **simplicidad, mantenibilidad y deployment eficiente** siguiendo la regla de los 3 minutos. El monolito modular permite:

- **Desarrollo rápido** sin complejidad de microservicios
- **Escalabilidad vertical** suficiente para los requerimientos
- **Operación simple** con una sola aplicación
- **Evolución controlada** hacia microservicios si es necesario

La propuesta evita over-engineering manteniendo todas las capacidades requeridas del sistema.

---

**Preparado por:** Arquitecto Senior Java  
**Tipo:** Propuesta Técnica - Sistema Ticketero Digital  
**Estado:** Aprobado para Implementación