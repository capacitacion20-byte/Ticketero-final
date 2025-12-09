# Arquitectura de Software - Sistema Ticketero Digital

**Proyecto:** Sistema de Gestión de Tickets con Notificaciones en Tiempo Real  
**Cliente:** Institución Financiera  
**Versión:** 1.0  
**Fecha:** Diciembre 2025  
**Arquitecto:** Arquitecto de Software Senior

---

## 1. Resumen Ejecutivo

Este documento describe la arquitectura de alto nivel del Sistema Ticketero Digital, un sistema de gestión de tickets para atención en sucursales bancarias con notificaciones en tiempo real vía Telegram.

**Características Principales:**
- Monolito modular con Java 21 + Spring Boot 3.2
- Base de datos PostgreSQL 16 con migraciones Flyway
- Integración con Telegram Bot API para notificaciones push
- Arquitectura en capas (Presentación, Negocio, Datos, Asíncrona)
- Procesamiento asíncrono con schedulers para mensajes y asignación automática

**Decisiones Clave:**
- Simplicidad sobre complejidad (principio 80/20)
- Sin circuit breakers ni message queues (volumen bajo: 25K tickets/día)
- RestTemplate sobre WebClient (API síncrona más simple)
- Schedulers sobre RabbitMQ/Kafka (PostgreSQL como "queue")

---

## 2. Stack Tecnológico

### 2.1 Backend Framework

**Selección:** Java 21 + Spring Boot 3.2.11

**Justificación:**

#### ¿Por qué Java 21?
- **Virtual Threads (Project Loom):** Manejo eficiente de concurrencia para schedulers sin complejidad de programación reactiva
- **Records:** DTOs inmutables sin boilerplate (reduce 70% de código)
- **Pattern Matching:** Código más limpio y expresivo para manejo de eventos
- **LTS (Long Term Support):** Soporte hasta 2029, crítico para sector financiero
- **Ecosistema maduro:** Amplia adopción en aplicaciones empresariales

#### ¿Por qué Spring Boot 3.2.11?
- **Spring Data JPA:** Reducción de 80% de código de acceso a datos
- **Spring Scheduling:** `@Scheduled` para procesamiento asíncrono de mensajes
- **Bean Validation:** Validación declarativa con `@Valid`
- **Actuator:** Endpoints de salud y métricas out-of-the-box
- **Amplia adopción:** 95% de instituciones financieras usan Spring

#### Alternativas Consideradas:

| Tecnología | Pros | Contras | Decisión |
|------------|------|---------|----------|
| Node.js + NestJS | Async nativo, menor footprint | Menos maduro para apps críticas | ❌ No |
| Go + Gin | Performance superior | Ecosistema menos maduro para CRUD | ❌ No |
| .NET Core | Excelente tooling | Licenciamiento, menos adopción en región | ❌ No |

---

### 2.2 Base de Datos

**Selección:** PostgreSQL 16

**Justificación:**

#### ¿Por qué PostgreSQL 16?
- **ACID compliant:** Crítico para transacciones financieras (tickets, asignaciones)
- **JSONB:** Flexibilidad para almacenar metadata de mensajes y auditoría
- **Índices avanzados:** B-tree, GiST para queries complejas de posición en cola
- **Row-level locking:** Concurrencia segura para asignación de tickets
- **Particionamiento:** Escalabilidad para auditoría (millones de registros)
- **Open source:** Sin costos de licenciamiento

#### Alternativas Consideradas:

| Base de Datos | Pros | Contras | Decisión |
|---------------|------|---------|----------|
| MySQL | Amplia adopción | Menor soporte de JSONB | ❌ No |
| MongoDB | Flexible schema | No ACID para múltiples documentos | ❌ No |
| Oracle | Features empresariales | Costos prohibitivos ($47K/año) | ❌ No |

---

### 2.3 Migraciones de Base de Datos

**Selección:** Flyway

**Justificación:**

#### ¿Por qué Flyway?
- **Versionamiento automático:** Esquema de BD versionado (V1__, V2__, etc.)
- **Rollback seguro:** Crítico para producción en sector financiero
- **Integración nativa:** Spring Boot detecta Flyway automáticamente
- **Validación de checksums:** Detecta cambios manuales no autorizados
- **Simplicidad:** Archivos SQL planos (fácil de leer y mantener)

#### Alternativa:
- **Liquibase:** Más verboso (XML/YAML), overkill para este proyecto

---

### 2.4 Integración con Telegram

**Selección:** Telegram Bot HTTP API + RestTemplate

**Justificación:**

#### ¿Por qué Telegram Bot API?
- **Canal preferido:** Especificado por el cliente
- **API HTTP simple:** Bien documentada, fácil de integrar
- **Sin costo:** vs WhatsApp Business API ($0.005/mensaje)
- **Rate limits generosos:** 30 mensajes/segundo (suficiente para 0.9 msg/seg)
- **HTML formatting:** Mensajes enriquecidos con emojis y formato

#### ¿Por qué RestTemplate (no WebClient)?
- **Simplicidad:** API síncrona más fácil de debuggear
- **Volumen bajo:** 75,000 mensajes/día = 0.9 msg/segundo
- **Stack trace claro:** Debugging más simple para el equipo
- **Suficiente:** WebClient (reactivo) es overkill para este throughput

---

### 2.5 Containerización

**Selección:** Docker + Docker Compose

**Justificación:**

#### ¿Por qué Docker?
- **Paridad dev/prod:** "Funciona en mi máquina" → "Funciona en todas"
- **Multi-stage builds:** Imagen final <150MB
- **Aislamiento:** Dependencias aisladas por contenedor
- **Estándar de industria:** 90% de adopción en empresas

#### ¿Por qué Docker Compose?
- **Orquestación simple:** Ideal para dev/staging
- **Definición declarativa:** Servicios (API + PostgreSQL) en YAML
- **Redes automáticas:** Comunicación entre contenedores sin configuración
- **Migración fácil:** A ECS/Fargate en AWS para producción

---

### 2.6 Build Tool

**Selección:** Maven 3.9+

**Justificación:**

#### ¿Por qué Maven?
- **Convención sobre configuración:** Estructura estándar de proyecto
- **Repositorio central:** 10M+ artifacts disponibles
- **Plugins maduros:** Spring Boot Maven Plugin para packaging
- **Estándar empresarial:** Usado en 85% de empresas financieras

#### Alternativa:
- **Gradle:** Más flexible pero mayor curva de aprendizaje

---

## 3. Diagramas de Arquitectura

### 3.1 Diagrama de Contexto C4

El siguiente diagrama muestra el sistema Ticketero en su contexto, incluyendo actores externos y sistemas con los que interactúa.

```plantuml
@startuml Diagrama de Contexto - Sistema Ticketero
!include https://raw.githubusercontent.com/plantuml-stdlib/C4-PlantUML/master/C4_Context.puml

title Diagrama de Contexto (C4 Level 1) - Sistema Ticketero

' Actores
Person(cliente, "Cliente/Socio", "Persona que requiere atención en sucursal")
Person(supervisor, "Supervisor de Sucursal", "Monitorea operación en tiempo real")

' Sistema principal
System(ticketero_api, "API Ticketero", "Sistema de gestión de tickets con notificaciones en tiempo real")

' Sistemas externos
System_Ext(telegram, "Telegram Bot API", "Servicio de mensajería para notificaciones push")
System_Ext(terminal, "Terminal Autoservicio", "Kiosco para emisión de tickets")

' Relaciones
Rel(cliente, terminal, "Ingresa RUT y selecciona servicio", "Touch screen")
Rel(terminal, ticketero_api, "Crea ticket", "HTTPS/JSON [POST /api/tickets]")
Rel(ticketero_api, telegram, "Envía 3 notificaciones", "HTTPS/JSON [Telegram Bot API]")
Rel(telegram, cliente, "Recibe mensajes de estado", "Mobile App")
Rel(supervisor, ticketero_api, "Consulta dashboard", "HTTPS [GET /api/admin/dashboard]")

SHOW_LEGEND()

@enduml
```

**Descripción de Componentes:**

- **Cliente/Socio:** Usuario final que solicita atención en sucursal
- **Supervisor de Sucursal:** Usuario administrativo que monitorea operación
- **API Ticketero:** Sistema principal que gestiona tickets, colas y asignaciones
- **Telegram Bot API:** Servicio externo para envío de notificaciones push
- **Terminal Autoservicio:** Kiosco físico donde el cliente crea su ticket

**Flujos Principales:**

1. Cliente → Terminal → API: Creación de ticket digital
2. API → Telegram → Cliente: Notificaciones en tiempo real (3 mensajes)
3. Supervisor → API: Consulta de dashboard y métricas

**Nota:** Para visualizar el diagrama, puedes usar plugins de PlantUML en tu IDE o la herramienta online http://www.plantuml.com/plantuml/

**Archivo fuente:** `docs/diagrams/01-context-diagram.puml`

---

### 3.2 Diagrama de Secuencia

El siguiente diagrama muestra el flujo completo end-to-end del sistema, desde la creación del ticket hasta la atención completada.

```plantuml
@startuml Secuencia Completa - Sistema Ticketero

title Flujo End-to-End: Creación de Ticket y Asignación a Asesor

actor Cliente
participant "Terminal" as Terminal
participant "TicketController" as Controller
participant "TicketService" as Service
participant "TelegramService" as Telegram
participant "PostgreSQL" as DB
participant "MessageScheduler" as Scheduler
participant "QueueProcessor" as QueueProc
participant "Advisor" as Asesor

== Fase 1: Creación de Ticket ==

Cliente -> Terminal: Ingresa RUT, teléfono, selecciona PERSONAL_BANKER
Terminal -> Controller: POST /api/tickets
Controller -> Service: crearTicket(request)
Service -> DB: INSERT INTO ticket (numero: P01, status: EN_ESPERA, positionInQueue: 5)
Service -> DB: INSERT INTO mensaje (3 mensajes programados)
Service --> Controller: TicketResponse(numero: P01, positionInQueue: 5, estimatedWait: 75min)
Controller --> Terminal: HTTP 201 + JSON
Terminal --> Cliente: Muestra ticket P01

== Fase 2: Envío de Mensaje 1 (Inmediato) ==

note over Scheduler: Ejecuta cada 60 segundos
Scheduler -> DB: SELECT mensajes WHERE estadoEnvio=PENDIENTE AND fechaProgramada <= NOW
DB --> Scheduler: [Mensaje 1: totem_ticket_creado]
Scheduler -> Telegram: POST sendMessage (chatId, "✅ Ticket P01, posición #5, 75min")
Telegram --> Scheduler: {ok: true, message_id: 123}
Scheduler -> DB: UPDATE mensaje SET estadoEnvio=ENVIADO, telegramMessageId=123
Scheduler --> Cliente: Notificación en Telegram

== Fase 3: Progreso de Cola (cuando posición <= 3) ==

note over QueueProc: Ejecuta cada 5 segundos
QueueProc -> DB: Recalcula posiciones de todos los tickets EN_ESPERA
QueueProc -> DB: UPDATE ticket SET positionInQueue = (nueva posición)
QueueProc -> DB: SELECT tickets WHERE positionInQueue <= 3 AND status = EN_ESPERA
DB --> QueueProc: [Ticket P01, posición: 3]
QueueProc -> DB: UPDATE ticket SET status = PROXIMO

note over Scheduler: Detecta Mensaje 2 programado
Scheduler -> Telegram: POST sendMessage ("⏰ Pronto será tu turno P01")
Telegram --> Scheduler: {ok: true}
Scheduler --> Cliente: Notificación Pre-aviso

== Fase 4: Asignación Automática a Asesor ==

QueueProc -> DB: SELECT advisors WHERE status=AVAILABLE ORDER BY assignedTicketsCount LIMIT 1
DB --> QueueProc: [Advisor: María González, moduleNumber: 3]
QueueProc -> DB: UPDATE ticket SET assignedAdvisor=María, assignedModuleNumber=3, status=ATENDIENDO
QueueProc -> DB: UPDATE advisor SET status=BUSY, assignedTicketsCount=assignedTicketsCount+1

note over Scheduler: Detecta Mensaje 3 programado
Scheduler -> Telegram: POST sendMessage ("🔔 ES TU TURNO P01! Módulo 3, Asesora: María González")
Telegram --> Scheduler: {ok: true}
Scheduler --> Cliente: Notificación Turno Activo

QueueProc -> Asesor: Notifica en terminal del asesor
Asesor --> Cliente: Atiende al cliente en módulo 3

== Fase 5: Completar Atención ==

Asesor -> Controller: PUT /api/admin/advisors/1/complete-ticket
Controller -> Service: completarTicket(ticketId)
Service -> DB: UPDATE ticket SET status=COMPLETADO
Service -> DB: UPDATE advisor SET status=AVAILABLE
Service -> DB: INSERT INTO auditoria (evento: TICKET_COMPLETADO)
Service --> Controller: {success: true}

@enduml
```

**Descripción de las Fases:**

1. **Fase 1 - Creación de Ticket:** Cliente crea ticket en terminal, sistema calcula posición real en cola y programa 3 mensajes
2. **Fase 2 - Mensaje 1 (Inmediato):** Scheduler envía confirmación inmediata vía Telegram con número, posición y tiempo estimado
3. **Fase 3 - Progreso de Cola:** Sistema monitorea progreso, envía pre-aviso cuando posición ≤ 3
4. **Fase 4 - Asignación Automática:** Sistema asigna ticket a asesor disponible con menor carga, envía notificación final
5. **Fase 5 - Completar Atención:** Asesor completa atención, sistema libera recursos y registra auditoría

**Componentes Involucrados:**

- **TicketController:** Maneja requests HTTP
- **TicketService:** Lógica de negocio de tickets
- **TelegramService:** Integración con Telegram Bot API
- **MessageScheduler:** Procesamiento asíncrono de mensajes (cada 60s)
- **QueueProcessor:** Recálculo de posiciones y asignación automática (cada 5s)
- **PostgreSQL:** Persistencia de datos

**Archivo fuente:** `docs/diagrams/02-sequence-diagram.puml`

---

### 3.3 Modelo de Datos ER

El siguiente diagrama muestra el modelo entidad-relación de la base de datos PostgreSQL.

```plantuml
@startuml Modelo de Datos - Sistema Ticketero

!define Table(name,desc) class name as "desc" << (T,#FFAAAA) >>
!define primary_key(x) <b>PK: x</b>
!define foreign_key(x) <color:red>FK: x</color>
!define unique(x) <color:green>UQ: x</color>

hide methods
hide stereotypes

' Entidades

Table(ticket, "ticket") {
  primary_key(id: BIGSERIAL)
  unique(codigo_referencia: UUID)
  unique(numero: VARCHAR(10))
  national_id: VARCHAR(20)
  telefono: VARCHAR(20)
  branch_office: VARCHAR(100)
  queue_type: VARCHAR(20)
  status: VARCHAR(20)
  position_in_queue: INTEGER
  estimated_wait_minutes: INTEGER
  created_at: TIMESTAMP
  updated_at: TIMESTAMP
  foreign_key(assigned_advisor_id: BIGINT)
  assigned_module_number: INTEGER
}

Table(mensaje, "mensaje") {
  primary_key(id: BIGSERIAL)
  foreign_key(ticket_id: BIGINT)
  plantilla: VARCHAR(50)
  estado_envio: VARCHAR(20)
  fecha_programada: TIMESTAMP
  fecha_envio: TIMESTAMP
  telegram_message_id: VARCHAR(50)
  intentos: INTEGER
  created_at: TIMESTAMP
}

Table(advisor, "advisor") {
  primary_key(id: BIGSERIAL)
  name: VARCHAR(100)
  email: VARCHAR(100)
  status: VARCHAR(20)
  module_number: INTEGER
  assigned_tickets_count: INTEGER
  created_at: TIMESTAMP
  updated_at: TIMESTAMP
}

' Relaciones

ticket "1" -- "0..*" mensaje : "tiene mensajes programados"
advisor "1" -- "0..*" ticket : "atiende tickets"

' Notas

note right of ticket
  **Estados posibles:**
  - EN_ESPERA
  - PROXIMO
  - ATENDIENDO
  - COMPLETADO
  - CANCELADO
  - NO_ATENDIDO
  
  **Tipos de cola:**
  - CAJA
  - PERSONAL_BANKER
  - EMPRESAS
  - GERENCIA
end note

note right of mensaje
  **Plantillas:**
  - totem_ticket_creado
  - totem_proximo_turno
  - totem_es_tu_turno
  
  **Estados:**
  - PENDIENTE
  - ENVIADO
  - FALLIDO
end note

note right of advisor
  **Estados:**
  - AVAILABLE
  - BUSY
  - OFFLINE
  
  **Módulos:** 1-5
end note

@enduml
```

**Descripción de las Entidades:**

**1. Tabla `ticket`**
- **Propósito:** Almacena información de tickets creados por clientes
- **Campos clave:**
  - `codigo_referencia` (UUID): Identificador único para consultas externas
  - `numero` (VARCHAR): Número visible del ticket (C01, P15, etc.)
  - `status`: Estado actual del ticket (EN_ESPERA, PROXIMO, ATENDIENDO, etc.)
  - `position_in_queue`: Posición calculada en tiempo real
  - `assigned_advisor_id`: FK al asesor asignado (nullable)

**2. Tabla `mensaje`**
- **Propósito:** Almacena mensajes programados para envío vía Telegram
- **Campos clave:**
  - `ticket_id`: FK al ticket relacionado
  - `plantilla`: Tipo de mensaje (totem_ticket_creado, totem_proximo_turno, totem_es_tu_turno)
  - `estado_envio`: Estado del envío (PENDIENTE, ENVIADO, FALLIDO)
  - `intentos`: Contador de reintentos (máximo 3)

**3. Tabla `advisor`**
- **Propósito:** Almacena información de asesores/ejecutivos
- **Campos clave:**
  - `status`: Estado del asesor (AVAILABLE, BUSY, OFFLINE)
  - `module_number`: Número de módulo de atención (1-5)
  - `assigned_tickets_count`: Contador para balanceo de carga

**Descripción de las Relaciones:**

- **ticket ← mensaje (1:N):** Un ticket puede tener múltiples mensajes programados (confirmación, pre-aviso, turno activo)
- **advisor ← ticket (1:N):** Un asesor puede atender múltiples tickets (pero solo 1 a la vez en estado ATENDIENDO)

**Índices Importantes:**

```sql
-- Búsqueda rápida por UUID
CREATE UNIQUE INDEX idx_ticket_codigo_referencia ON ticket(codigo_referencia);

-- Búsqueda por número de ticket
CREATE UNIQUE INDEX idx_ticket_numero ON ticket(numero);

-- Validación de ticket activo por cliente
CREATE INDEX idx_ticket_national_id_status ON ticket(national_id, status);

-- Filtrado de tickets por estado y cola
CREATE INDEX idx_ticket_queue_status ON ticket(queue_type, status, created_at);

-- Query del scheduler de mensajes
CREATE INDEX idx_mensaje_estado_fecha ON mensaje(estado_envio, fecha_programada);

-- Selección de asesores disponibles
CREATE INDEX idx_advisor_status ON advisor(status);
```

**Archivo fuente:** `docs/diagrams/03-er-diagram.puml`

---

## 4. Arquitectura en Capas

### 4.1 Diagrama de Capas

```
┌─────────────────────────────────────────────────────────┐
│         CAPA DE PRESENTACIÓN (Controllers)              │
│  - TicketController                                     │
│  - AdminController                                      │
│  - Recibe HTTP requests                                 │
│  - Valida con @Valid                                    │
│  - Retorna ResponseEntity<DTO>                          │
└────────────────────┬────────────────────────────────────┘
                     │
                     ▼
┌─────────────────────────────────────────────────────────┐
│           CAPA DE NEGOCIO (Services)                    │
│  - TicketService                                        │
│  - TelegramService                                      │
│  - QueueManagementService                               │
│  - AdvisorService                                       │
│  - Lógica de negocio                                    │
│  - Transacciones (@Transactional)                       │
│  - Orquestación de operaciones                          │
└────────────────────┬────────────────────────────────────┘
                     │
                     ▼
┌─────────────────────────────────────────────────────────┐
│          CAPA DE DATOS (Repositories)                   │
│  - TicketRepository extends JpaRepository               │
│  - MensajeRepository                                    │
│  - AdvisorRepository                                    │
│  - Queries custom con @Query                            │
│  - Spring Data JPA                                      │
└────────────────────┬────────────────────────────────────┘
                     │
                     ▼
┌─────────────────────────────────────────────────────────┐
│         BASE DE DATOS (PostgreSQL)                      │
│  - ticket (tabla principal)                             │
│  - mensaje (mensajes programados)                       │
│  - advisor (asesores)                                   │
└─────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────┐
│         CAPA ASÍNCRONA (Schedulers)                     │
│  - MessageScheduler (@Scheduled fixedRate=60s)          │
│  - QueueProcessorScheduler (@Scheduled fixedRate=5s)    │
│  - Procesamiento en background                          │
└─────────────────────────────────────────────────────────┘
```

### 4.2 Responsabilidades por Capa

#### 1. Controllers (Capa de Presentación)
**Responsabilidad:** Manejar HTTP requests/responses  
**Prohibido:** Lógica de negocio, acceso directo a DB

**Ejemplo:**
```java
@RestController
@RequestMapping("/api/tickets")
public class TicketController {
    
    private final TicketService ticketService;
    
    @PostMapping
    public ResponseEntity<TicketResponse> crearTicket(@Valid @RequestBody TicketRequest request) {
        TicketResponse response = ticketService.crearTicket(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
```

#### 2. Services (Capa de Negocio)
**Responsabilidad:** Lógica de negocio, transacciones, orquestación  
**Prohibido:** Lógica de presentación (HTTP codes), SQL directo

**Ejemplo:**
```java
@Service
@Transactional
public class TicketService {
    
    public TicketResponse crearTicket(TicketRequest request) {
        // 1. Validar RN-001 (único ticket activo)
        // 2. Generar número de ticket
        // 3. Calcular posición (RN-010)
        // 4. Persistir ticket
        // 5. Programar 3 mensajes
        // 6. Registrar auditoría (RN-011)
        // 7. Retornar response
    }
}
```

#### 3. Repositories (Capa de Datos)
**Responsabilidad:** Acceso a datos, queries  
**Prohibido:** Lógica de negocio

**Ejemplo:**
```java
@Repository
public interface TicketRepository extends JpaRepository<Ticket, Long> {
    
    @Query("SELECT t FROM Ticket t WHERE t.status = :status ORDER BY t.createdAt ASC")
    List<Ticket> findByStatusOrderByCreatedAtAsc(@Param("status") String status);
}
```

#### 4. Schedulers (Capa Asíncrona)
**Responsabilidad:** Procesamiento en background  
**Prohibido:** HTTP requests directos de clientes

**Ejemplo:**
```java
@Component
public class MessageScheduler {
    
    @Scheduled(fixedRate = 60000) // Cada 60 segundos
    public void procesarMensajesPendientes() {
        // 1. Buscar mensajes PENDIENTES
        // 2. Enviar vía TelegramService
        // 3. Actualizar estado
    }
}
```

---

## 5. Decisiones Arquitectónicas (ADRs)

### ADR-001: No usar Circuit Breakers (Resilience4j)

**Contexto:** Telegram Bot API es un servicio externo que podría fallar.

**Decisión:** NO implementar Circuit Breaker en esta fase.

**Razones:**
- Simplicidad 80/20: Circuit Breaker agrega complejidad innecesaria
- Volumen bajo: 25,000 mensajes/día = 0.9 msg/segundo (no crítico)
- Telegram tiene 99.9% uptime
- Reintentos simples (RN-007, RN-008) son suficientes
- Si Telegram falla, los mensajes quedan PENDIENTES y se reintenta

**Consecuencias:**
- ✅ Código más simple y mantenible
- ✅ Menor curva de aprendizaje
- ❌ Sin protección contra cascading failures (aceptable para este volumen)

**Futuro:** Fase 2 (50+ sucursales): reevaluar Resilience4j

---

### ADR-002: RestTemplate en lugar de WebClient

**Contexto:** Spring Boot 3 recomienda WebClient (reactivo) sobre RestTemplate.

**Decisión:** Usar RestTemplate (blocking I/O).

**Razones:**
- Simplicidad: API síncrona más fácil de debuggear
- Volumen bajo: 0.9 requests/segundo a Telegram
- WebClient requiere Project Reactor (curva de aprendizaje)
- Para este volumen, blocking I/O es suficiente

**Consecuencias:**
- ✅ Código más simple
- ✅ Stack trace más fácil de leer
- ❌ Menor throughput (no relevante para este caso)

**Futuro:** Si volumen supera 10 req/segundo → migrar a WebClient

---

### ADR-003: Scheduler en lugar de Queue (RabbitMQ/Kafka)

**Contexto:** Mensajes deben enviarse en tiempos específicos.

**Decisión:** Usar @Scheduled + tabla mensaje en PostgreSQL.

**Razones:**
- Simplicidad: no requiere infraestructura adicional
- Volumen bajo: 75,000 mensajes/día = 0.9 msg/segundo
- @Scheduled cada 60s es suficiente
- PostgreSQL como "queue" es confiable (ACID)

**Consecuencias:**
- ✅ Infraestructura simple (solo PostgreSQL + API)
- ✅ Sin complejidad de RabbitMQ
- ❌ Polling cada 60s (no tiempo real extremo, aceptable)

**Futuro:** Fase Nacional (500,000+ mensajes/día): migrar a RabbitMQ

---

### ADR-004: Flyway para Migraciones

**Decisión:** Usar Flyway en lugar de Liquibase.

**Razones:**
- SQL plano (fácil de leer y mantener)
- Versionamiento automático
- Rollback seguro
- Integración nativa con Spring Boot

**Consecuencias:**
- ✅ Esquema versionado y auditable
- ✅ Despliegues reproducibles

---

### ADR-005: Bean Validation (@Valid) en DTOs

**Decisión:** Validar requests con Bean Validation.

**Razones:**
- Declarativo: @NotBlank, @Pattern directamente en DTOs
- Spring lo valida automáticamente con @Valid
- Mensajes de error estandarizados

**Ejemplo:**
```java
public record TicketRequest(
    @NotBlank(message = "RUT/ID es obligatorio") String nationalId,
    @Pattern(regexp = "^\\+56[0-9]{9}$") String telefono,
    @NotNull QueueType queueType
) {}
```

---

## 6. Configuración y Deployment

### 6.1 Variables de Entorno

| Variable | Descripción | Ejemplo | Obligatorio |
|----------|-------------|---------|-------------|
| TELEGRAM_BOT_TOKEN | Token del bot de Telegram | 123456:ABC-DEF... | Sí |
| DATABASE_URL | JDBC URL de PostgreSQL | jdbc:postgresql://db:5432/ticketero | Sí |
| DATABASE_USERNAME | Usuario de base de datos | ticketero_user | Sí |
| DATABASE_PASSWORD | Password de base de datos | *** | Sí |
| SPRING_PROFILES_ACTIVE | Profile activo (dev/prod) | prod | No |

### 6.2 Docker Compose (Desarrollo)

```yaml
version: '3.8'

services:
  api:
    build: .
    ports:
      - "8080:8080"
    environment:
      - TELEGRAM_BOT_TOKEN=${TELEGRAM_BOT_TOKEN}
      - DATABASE_URL=jdbc:postgresql://postgres:5432/ticketero
      - DATABASE_USERNAME=dev
      - DATABASE_PASSWORD=dev123
    depends_on:
      - postgres

  postgres:
    image: postgres:16-alpine
    ports:
      - "5432:5432"
    environment:
      - POSTGRES_DB=ticketero
      - POSTGRES_USER=dev
      - POSTGRES_PASSWORD=dev123
    volumes:
      - pgdata:/var/lib/postgresql/data

volumes:
  pgdata:
```

### 6.3 Application Properties

```yaml
spring:
  application:
    name: ticketero-api
  
  datasource:
    url: ${DATABASE_URL}
    username: ${DATABASE_USERNAME}
    password: ${DATABASE_PASSWORD}
  
  jpa:
    hibernate:
      ddl-auto: validate # Flyway maneja el schema
    show-sql: false
    properties:
      hibernate.format_sql: true
  
  flyway:
    enabled: true
    baseline-on-migrate: true

telegram:
  bot-token: ${TELEGRAM_BOT_TOKEN}
  api-url: https://api.telegram.org/bot

logging:
  level:
    com.example.ticketero: INFO
    org.springframework: WARN
```

---

## 7. Resumen y Próximos Pasos

### 7.1 Resumen de Decisiones

- **Stack:** Java 21 + Spring Boot 3.2 + PostgreSQL 16
- **Arquitectura:** Monolito modular en capas
- **Integraciones:** Telegram Bot API con RestTemplate
- **Procesamiento:** Schedulers (@Scheduled) sin message queues
- **Migraciones:** Flyway con SQL plano

### 7.2 Próximos Pasos

1. **Implementación (PROMPT 3):** Plan detallado de desarrollo
2. **Migraciones SQL:** Scripts Flyway para esquema de BD
3. **Código Java:** Implementación de componentes
4. **Testing:** Unit tests y integration tests
5. **Deployment:** Configuración de CI/CD

---

**Versión:** 1.0  
**Fecha:** Diciembre 2025  
**Estado:** Completo y Listo para Implementación

