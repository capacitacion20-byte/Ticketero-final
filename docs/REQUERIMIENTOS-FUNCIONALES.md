# Requerimientos Funcionales - Sistema Ticketero Digital

**Proyecto:** Sistema de Gestión de Tickets con Notificaciones en Tiempo Real  
**Cliente:** Institución Financiera  
**Versión:** 1.0  
**Fecha:** Diciembre 2025  
**Analista:** Analista de Negocio Senior

---

## 1. Introducción

### 1.1 Propósito

Este documento especifica los requerimientos funcionales del Sistema Ticketero Digital, diseñado para modernizar la experiencia de atención en sucursales mediante:
- Digitalización completa del proceso de tickets
- Notificaciones automáticas en tiempo real vía Telegram
- Movilidad del cliente durante la espera
- Asignación inteligente de clientes a ejecutivos
- Panel de monitoreo para supervisión operacional

### 1.2 Alcance

Este documento cubre:
- ✅ 8 Requerimientos Funcionales (RF-001 a RF-008)
- ✅ 13 Reglas de Negocio (RN-001 a RN-013)
- ✅ Criterios de aceptación en formato Gherkin
- ✅ Modelo de datos funcional
- ✅ Matriz de trazabilidad

Este documento NO cubre:
- ❌ Arquitectura técnica (ver documento project-propose.md)
- ❌ Tecnologías de implementación
- ❌ Diseño de interfaces de usuario

### 1.3 Definiciones

| Término | Definición |
|---------|------------|
| Ticket | Turno digital asignado a un cliente para ser atendido |
| Cola | Fila virtual de tickets esperando atención |
| Asesor | Ejecutivo bancario que atiende clientes |
| Módulo | Estación de trabajo de un asesor (numerados 1-5) |
| Chat ID | Identificador único de usuario en Telegram |
| UUID | Identificador único universal para tickets |

---

## 2. Reglas de Negocio

Las siguientes reglas de negocio aplican transversalmente a todos los requerimientos funcionales:

**RN-001: Unicidad de Ticket Activo**  
Un cliente solo puede tener 1 ticket activo a la vez. Los estados activos son: EN_ESPERA, PROXIMO, ATENDIENDO. Si un cliente intenta crear un nuevo ticket teniendo uno activo, el sistema debe rechazar la solicitud con error HTTP 409 Conflict.

**RN-002: Prioridad de Colas**  
Las colas tienen prioridades numéricas para asignación automática:
- GERENCIA: prioridad 4 (máxima)
- EMPRESAS: prioridad 3
- PERSONAL_BANKER: prioridad 2
- CAJA: prioridad 1 (mínima)

Cuando un asesor se libera, el sistema asigna primero tickets de colas con mayor prioridad.

**RN-003: Orden FIFO Dentro de Cola**  
Dentro de una misma cola, los tickets se procesan en orden FIFO (First In, First Out). El ticket más antiguo (createdAt menor) se asigna primero.

**RN-004: Balanceo de Carga Entre Asesores**  
Al asignar un ticket, el sistema selecciona el asesor AVAILABLE con menor valor de assignedTicketsCount, distribuyendo equitativamente la carga de trabajo.

**RN-005: Formato de Número de Ticket**  
El número de ticket sigue el formato: [Prefijo][Número secuencial 01-99]
- Prefijo: 1 letra según el tipo de cola
- Número: 2 dígitos, del 01 al 99, reseteado diariamente

Ejemplos: C01, P15, E03, G02

**RN-006: Prefijos por Tipo de Cola**  
- CAJA → C
- PERSONAL_BANKER → P
- EMPRESAS → E
- GERENCIA → G

**RN-007: Reintentos Automáticos de Mensajes**  
Si el envío de un mensaje a Telegram falla, el sistema reintenta automáticamente hasta 3 veces antes de marcarlo como FALLIDO.

**RN-008: Backoff Exponencial en Reintentos**  
Los reintentos de mensajes usan backoff exponencial:
- Intento 1: inmediato
- Intento 2: después de 30 segundos
- Intento 3: después de 60 segundos
- Intento 4: después de 120 segundos

**RN-009: Estados de Ticket**  
Un ticket puede estar en uno de estos estados:
- EN_ESPERA: esperando asignación a asesor
- PROXIMO: próximo a ser atendido (posición ≤ 3)
- ATENDIENDO: siendo atendido por un asesor
- COMPLETADO: atención finalizada exitosamente
- CANCELADO: cancelado por cliente o sistema
- NO_ATENDIDO: cliente no se presentó cuando fue llamado

**RN-010: Cálculo de Tiempo Estimado**  
El tiempo estimado de espera se calcula como:

```
tiempoEstimado = posiciónEnCola × tiempoPromedioCola
```

Donde tiempoPromedioCola varía por tipo:
- CAJA: 5 minutos
- PERSONAL_BANKER: 15 minutos
- EMPRESAS: 20 minutos
- GERENCIA: 30 minutos

**RN-011: Auditoría Obligatoria**  
Todos los eventos críticos del sistema deben registrarse en auditoría con: timestamp, tipo de evento, actor involucrado, entityId afectado, y cambios de estado.

**RN-012: Umbral de Pre-aviso**  
El sistema envía el Mensaje 2 (pre-aviso) cuando la posición del ticket es ≤ 3, indicando que el cliente debe acercarse a la sucursal.

**RN-013: Estados de Asesor**  
Un asesor puede estar en uno de estos estados:
- AVAILABLE: disponible para recibir asignaciones
- BUSY: atendiendo un cliente (no recibe nuevas asignaciones)
- OFFLINE: no disponible (almuerzo, capacitación, etc.)

---

## 3. Enumeraciones

### 3.1 QueueType

Tipos de cola disponibles en el sistema:

| Valor | Display Name | Tiempo Promedio | Prioridad | Prefijo |
|-------|--------------|-----------------|-----------|---------|
| CAJA | Caja | 5 min | 1 | C |
| PERSONAL_BANKER | Personal Banker | 15 min | 2 | P |
| EMPRESAS | Empresas | 20 min | 3 | E |
| GERENCIA | Gerencia | 30 min | 4 | G |

### 3.2 TicketStatus

Estados posibles de un ticket:

| Valor | Descripción | Es Activo? |
|-------|-------------|------------|
| EN_ESPERA | Esperando asignación | Sí |
| PROXIMO | Próximo a ser atendido | Sí |
| ATENDIENDO | Siendo atendido | Sí |
| COMPLETADO | Atención finalizada | No |
| CANCELADO | Cancelado | No |
| NO_ATENDIDO | Cliente no se presentó | No |

### 3.3 AdvisorStatus

Estados posibles de un asesor:

| Valor | Descripción | Recibe Asignaciones? |
|-------|-------------|----------------------|
| AVAILABLE | Disponible | Sí |
| BUSY | Atendiendo cliente | No |
| OFFLINE | No disponible | No |

### 3.4 MessageTemplate

Plantillas de mensajes para Telegram:

| Valor | Descripción | Momento de Envío |
|-------|-------------|------------------|
| totem_ticket_creado | Confirmación de creación | Inmediato al crear ticket |
| totem_proximo_turno | Pre-aviso | Cuando posición ≤ 3 |
| totem_es_tu_turno | Turno activo | Al asignar a asesor |

---

## 4. Requerimientos Funcionales

### RF-001: Crear Ticket Digital

**Descripción:**  
El sistema debe permitir al cliente crear un ticket digital para ser atendido en sucursal, ingresando su identificación nacional (RUT/ID), número de teléfono y seleccionando el tipo de atención requerida. El sistema generará un número único de ticket, calculará la posición actual en cola y el tiempo estimado de espera basado en datos reales de la operación.

**Prioridad:** Alta

**Actor Principal:** Cliente

**Precondiciones:**
- Terminal de autoservicio disponible y funcional
- Sistema de gestión de colas operativo
- Conexión a base de datos activa

**Modelo de Datos (Campos del Ticket):**

| Campo | Tipo | Descripción | Ejemplo |
|-------|------|-------------|---------|
| codigoReferencia | UUID | Identificador único del ticket | a1b2c3d4-e5f6-7g8h-9i0j-k1l2m3n4o5p6 |
| numero | String | Número de ticket formato [Prefijo][01-99] | C01, P15, E03, G02 |
| nationalId | String | Identificación nacional del cliente | 12345678-9 |
| telefono | String | Número de teléfono para Telegram | +56912345678 |
| branchOffice | String | Nombre de la sucursal | Sucursal Centro |
| queueType | Enum | Tipo de cola (CAJA, PERSONAL_BANKER, EMPRESAS, GERENCIA) | CAJA |
| status | Enum | Estado del ticket | EN_ESPERA |
| positionInQueue | Integer | Posición actual en cola (calculada en tiempo real) | 5 |
| estimatedWaitMinutes | Integer | Minutos estimados de espera | 25 |
| createdAt | Timestamp | Fecha/hora de creación | 2025-12-15T10:30:00Z |
| assignedAdvisor | Relación | Relación a entidad Advisor (null inicialmente) | null |
| assignedModuleNumber | Integer | Número de módulo 1-5 (null inicialmente) | null |

**Reglas de Negocio Aplicables:**
- RN-001: Un cliente solo puede tener 1 ticket activo a la vez
- RN-005: Número de ticket formato: [Prefijo][Número secuencial 01-99]
- RN-006: Prefijos por cola: C=Caja, P=Personal Banker, E=Empresas, G=Gerencia
- RN-010: Cálculo de tiempo estimado: posiciónEnCola × tiempoPromedioCola

**Criterios de Aceptación (Gherkin):**

**Escenario 1: Creación exitosa de ticket para cola de Caja**
```gherkin
Given el cliente con nationalId "12345678-9" no tiene tickets activos
And el terminal está en pantalla de selección de servicio
When el cliente ingresa:
  | Campo        | Valor           |
  | nationalId   | 12345678-9      |
  | telefono     | +56912345678    |
  | branchOffice | Sucursal Centro |
  | queueType    | CAJA            |
Then el sistema genera un ticket con:
  | Campo                 | Valor Esperado                    |
  | codigoReferencia      | UUID válido                       |
  | numero                | "C[01-99]"                        |
  | status                | EN_ESPERA                         |
  | positionInQueue       | Número > 0                        |
  | estimatedWaitMinutes  | positionInQueue × 5               |
  | assignedAdvisor       | null                              |
  | assignedModuleNumber  | null                              |
And el sistema almacena el ticket en base de datos
And el sistema programa 3 mensajes de Telegram
And el sistema retorna HTTP 201 con JSON:
```json
{
  "identificador": "a1b2c3d4-e5f6-7g8h-9i0j-k1l2m3n4o5p6",
  "numero": "C01",
  "positionInQueue": 5,
  "estimatedWaitMinutes": 25,
  "queueType": "CAJA"
}
```

**Escenario 2: Error - Cliente ya tiene ticket activo**
```gherkin
Given el cliente con nationalId "12345678-9" tiene un ticket activo:
  | numero | status     | queueType       |
  | P05    | EN_ESPERA  | PERSONAL_BANKER |
When el cliente intenta crear un nuevo ticket con queueType CAJA
Then el sistema rechaza la creación
And el sistema retorna HTTP 409 Conflict con JSON:
```json
{
  "error": "TICKET_ACTIVO_EXISTENTE",
  "mensaje": "Ya tienes un ticket activo: P05",
  "ticketActivo": {
    "numero": "P05",
    "positionInQueue": 3,
    "estimatedWaitMinutes": 45
  }
}
```
And el sistema NO crea un nuevo ticket
```

**Escenario 3: Validación - RUT/ID inválido**
```gherkin
Given el terminal está en pantalla de ingreso de datos
When el cliente ingresa nationalId vacío
Then el sistema retorna HTTP 400 Bad Request con JSON:
```json
{
  "error": "VALIDACION_FALLIDA",
  "campos": {
    "nationalId": "El RUT/ID es obligatorio"
  }
}
```
And el sistema NO crea el ticket
```

**Escenario 4: Validación - Teléfono en formato inválido**
```gherkin
Given el terminal está en pantalla de ingreso de datos
When el cliente ingresa telefono "123"
Then el sistema retorna HTTP 400 Bad Request con JSON:
```json
{
  "error": "VALIDACION_FALLIDA",
  "campos": {
    "telefono": "Formato requerido: +56XXXXXXXXX"
  }
}
```
And el sistema NO crea el ticket
```

**Escenario 5: Cálculo de posición - Primera persona en cola**
```gherkin
Given la cola de tipo PERSONAL_BANKER está vacía
When el cliente crea un ticket para PERSONAL_BANKER
Then el sistema calcula positionInQueue = 1
And estimatedWaitMinutes = 15
And el número de ticket es "P01"
```

**Escenario 6: Cálculo de posición - Cola con tickets existentes**
```gherkin
Given la cola de tipo EMPRESAS tiene 4 tickets EN_ESPERA
When el cliente crea un nuevo ticket para EMPRESAS
Then el sistema calcula positionInQueue = 5
And estimatedWaitMinutes = 100
And el cálculo es: 5 × 20min = 100min
```

**Escenario 7: Creación sin teléfono (cliente no quiere notificaciones)**
```gherkin
Given el cliente no proporciona número de teléfono
When el cliente crea un ticket con:
  | Campo        | Valor           |
  | nationalId   | 12345678-9      |
  | telefono     | null            |
  | branchOffice | Sucursal Centro |
  | queueType    | GERENCIA        |
Then el sistema crea el ticket exitosamente
And el sistema NO programa mensajes de Telegram
And el sistema retorna HTTP 201 con JSON:
```json
{
  "identificador": "b2c3d4e5-f6g7-8h9i-0j1k-l2m3n4o5p6q7",
  "numero": "G01",
  "positionInQueue": 1,
  "estimatedWaitMinutes": 30,
  "queueType": "GERENCIA"
}
```
```

**Postcondiciones:**
- Ticket almacenado en base de datos con estado EN_ESPERA
- 3 mensajes programados (si hay teléfono)
- Evento de auditoría registrado: "TICKET_CREADO"

**Endpoints HTTP:**
- `POST /api/tickets` - Crear nuevo ticket

---

### RF-002: Enviar Notificaciones Automáticas vía Telegram

**Descripción:**  
El sistema debe enviar automáticamente tres mensajes vía Telegram al cliente durante el ciclo de vida de su ticket: (1) Confirmación inmediata al crear el ticket con número, posición y tiempo estimado; (2) Pre-aviso cuando quedan 3 personas adelante solicitando acercarse a sucursal; (3) Notificación de turno activo al asignar a un ejecutivo, indicando módulo y nombre del asesor. El sistema debe garantizar la entrega mediante reintentos automáticos con backoff exponencial.

**Prioridad:** Alta

**Actor Principal:** Sistema (automatizado)

**Precondiciones:**
- Ticket creado con teléfono válido
- Telegram Bot configurado y activo
- Cliente tiene cuenta de Telegram asociada al teléfono

**Modelo de Datos (Entidad Mensaje):**

| Campo | Tipo | Descripción | Ejemplo |
|-------|------|-------------|---------|
| id | BIGSERIAL | Identificador único del mensaje | 1001 |
| ticketId | UUID | Foreign key al ticket relacionado | a1b2c3d4-e5f6-7g8h-9i0j-k1l2m3n4o5p6 |
| plantilla | String | Nombre de la plantilla de mensaje | totem_ticket_creado |
| estadoEnvio | Enum | Estado del envío (PENDIENTE, ENVIADO, FALLIDO) | ENVIADO |
| fechaProgramada | Timestamp | Fecha/hora programada para envío | 2025-12-15T10:30:00Z |
| fechaEnvio | Timestamp | Fecha/hora real de envío exitoso (nullable) | 2025-12-15T10:30:05Z |
| telegramMessageId | String | ID retornado por Telegram API (nullable) | 12345 |
| intentos | Integer | Contador de reintentos (default 0) | 2 |

**Plantillas de Mensajes:**

**1. totem_ticket_creado (Mensaje 1 - Confirmación):**
```
✅ <b>Ticket Creado</b>

Tu número de turno: <b>{numero}</b>
Posición en cola: <b>#{posicion}</b>
Tiempo estimado: <b>{tiempo} minutos</b>

Te notificaremos cuando estés próximo.
```

**2. totem_proximo_turno (Mensaje 2 - Pre-aviso):**
```
⏰ <b>¡Pronto será tu turno!</b>

Turno: <b>{numero}</b>
Faltan aproximadamente 3 turnos.

Por favor, acércate a la sucursal.
```

**3. totem_es_tu_turno (Mensaje 3 - Turno Activo):**
```
🔔 <b>¡ES TU TURNO {numero}!</b>

Dirígete al módulo: <b>{modulo}</b>
Asesor: <b>{nombreAsesor}</b>
```

**Reglas de Negocio Aplicables:**
- RN-007: 3 reintentos automáticos antes de marcar como FALLIDO
- RN-008: Backoff exponencial (30s, 60s, 120s)
- RN-011: Auditoría obligatoria de envíos
- RN-012: Mensaje 2 se envía cuando posición ≤ 3

**Criterios de Aceptación (Gherkin):**

**Escenario 1: Envío exitoso del Mensaje 1 (Confirmación)**
```gherkin
Given un ticket fue creado con:
  | codigoReferencia | numero | positionInQueue | estimatedWaitMinutes | telefono     |
  | uuid-123         | C05    | 5               | 25                   | +56912345678 |
And el sistema programó 3 mensajes para el ticket
When el scheduler ejecuta el envío del Mensaje 1
Then el sistema envía mensaje a Telegram con plantilla "totem_ticket_creado"
And el contenido del mensaje es:
  """
  ✅ Ticket Creado
  
  Tu número de turno: C05
  Posición en cola: #5
  Tiempo estimado: 25 minutos
  
  Te notificaremos cuando estés próximo.
  """
And Telegram API retorna telegramMessageId "12345"
And el sistema actualiza el mensaje con:
  | estadoEnvio       | ENVIADO              |
  | fechaEnvio        | timestamp actual     |
  | telegramMessageId | 12345                |
  | intentos          | 1                    |
And el sistema registra evento de auditoría "MENSAJE_ENVIADO"
```

**Escenario 2: Envío exitoso del Mensaje 2 (Pre-aviso)**
```gherkin
Given un ticket tiene positionInQueue = 3
And el ticket tiene estado EN_ESPERA
And el Mensaje 2 está programado pero no enviado
When el sistema detecta que positionInQueue ≤ 3
Then el sistema envía mensaje a Telegram con plantilla "totem_proximo_turno"
And el contenido del mensaje es:
  """
  ⏰ ¡Pronto será tu turno!
  
  Turno: P08
  Faltan aproximadamente 3 turnos.
  
  Por favor, acércate a la sucursal.
  """
And el sistema actualiza estadoEnvio = ENVIADO
And el sistema actualiza el estado del ticket a PROXIMO
```

**Escenario 3: Envío exitoso del Mensaje 3 (Turno Activo)**
```gherkin
Given un ticket fue asignado a un asesor:
  | numero | assignedAdvisor | assignedModuleNumber |
  | E02    | Juan Pérez      | 3                    |
And el Mensaje 3 está programado
When el sistema ejecuta el envío del Mensaje 3
Then el sistema envía mensaje a Telegram con plantilla "totem_es_tu_turno"
And el contenido del mensaje es:
  """
  🔔 ¡ES TU TURNO E02!
  
  Dirígete al módulo: 3
  Asesor: Juan Pérez
  """
And el sistema actualiza estadoEnvio = ENVIADO
```

**Escenario 4: Fallo de red en primer intento, éxito en segundo**
```gherkin
Given un mensaje está programado con estadoEnvio = PENDIENTE
And intentos = 0
When el sistema intenta enviar el mensaje
And Telegram API retorna error de red (timeout)
Then el sistema incrementa intentos = 1
And el sistema mantiene estadoEnvio = PENDIENTE
And el sistema programa reintento después de 30 segundos
When el sistema reintenta después de 30 segundos
And Telegram API retorna éxito con telegramMessageId "67890"
Then el sistema actualiza:
  | estadoEnvio       | ENVIADO |
  | fechaEnvio        | timestamp actual |
  | telegramMessageId | 67890   |
  | intentos          | 2       |
```

**Escenario 5: 3 reintentos fallidos → estado FALLIDO**
```gherkin
Given un mensaje está programado con estadoEnvio = PENDIENTE
And intentos = 0
When el sistema intenta enviar el mensaje
And Telegram API retorna error
Then el sistema incrementa intentos = 1
And el sistema programa reintento después de 30 segundos
When el sistema reintenta (intento 2)
And Telegram API retorna error
Then el sistema incrementa intentos = 2
And el sistema programa reintento después de 60 segundos
When el sistema reintenta (intento 3)
And Telegram API retorna error
Then el sistema incrementa intentos = 3
And el sistema programa reintento después de 120 segundos
When el sistema reintenta (intento 4)
And Telegram API retorna error
Then el sistema actualiza estadoEnvio = FALLIDO
And el sistema incrementa intentos = 4
And el sistema NO programa más reintentos
And el sistema registra evento de auditoría "MENSAJE_FALLIDO"
```

**Escenario 6: Backoff exponencial entre reintentos**
```gherkin
Given un mensaje falló en el primer intento
And intentos = 1
When el sistema programa el reintento
Then el delay es 30 segundos
Given el mensaje falló en el segundo intento
And intentos = 2
When el sistema programa el reintento
Then el delay es 60 segundos
Given el mensaje falló en el tercer intento
And intentos = 3
When el sistema programa el reintento
Then el delay es 120 segundos
```

**Escenario 7: Cliente sin teléfono - No se programan mensajes**
```gherkin
Given un ticket fue creado sin teléfono:
  | codigoReferencia | numero | telefono |
  | uuid-456         | G01    | null     |
When el sistema intenta programar mensajes
Then el sistema NO crea registros en tabla mensajes
And el sistema NO intenta enviar notificaciones
And el ticket funciona normalmente sin notificaciones
```

**Postcondiciones:**
- Mensaje insertado en BD con estado según resultado (ENVIADO o FALLIDO)
- telegramMessageId almacenado si envío exitoso
- Contador de intentos incrementado en cada reintento
- Evento de auditoría registrado (MENSAJE_ENVIADO o MENSAJE_FALLIDO)

**Endpoints HTTP:**
- Ninguno (proceso interno automatizado por scheduler)

---

### RF-003: Calcular Posición y Tiempo Estimado

**Descripción:**  
El sistema debe calcular en tiempo real la posición exacta del cliente en cola y estimar el tiempo de espera basado en: posición actual en la cola, tiempo promedio de atención por tipo de cola, y cantidad de ejecutivos disponibles. El cálculo debe actualizarse automáticamente cuando cambia el estado de otros tickets o la disponibilidad de asesores.

**Prioridad:** Alta

**Actor Principal:** Sistema (automatizado)

**Precondiciones:**
- Ticket existe en el sistema con estado EN_ESPERA o PROXIMO
- Base de datos con información actualizada de tickets y asesores

**Algoritmos de Cálculo:**

**Algoritmo 1: Cálculo de Posición en Cola**
```
posición = COUNT(tickets con mismo queueType 
                 AND status IN (EN_ESPERA, PROXIMO, ATENDIENDO)
                 AND createdAt < createdAt_del_ticket_actual) + 1
```

**Algoritmo 2: Cálculo de Tiempo Estimado**
```
tiempoEstimado = posiciónEnCola × tiempoPromedioCola

Donde tiempoPromedioCola por tipo:
- CAJA: 5 minutos
- PERSONAL_BANKER: 15 minutos
- EMPRESAS: 20 minutos
- GERENCIA: 30 minutos
```

**Tiempos Promedio por Cola:**

| QueueType | Tiempo Promedio | Uso en Cálculo |
|-----------|-----------------|----------------|
| CAJA | 5 minutos | posición × 5 |
| PERSONAL_BANKER | 15 minutos | posición × 15 |
| EMPRESAS | 20 minutos | posición × 20 |
| GERENCIA | 30 minutos | posición × 30 |

**Reglas de Negocio Aplicables:**
- RN-003: Orden FIFO dentro de cola (createdAt determina orden)
- RN-010: Fórmula de cálculo de tiempo estimado
- RN-012: Cambio a estado PROXIMO cuando posición ≤ 3

**Criterios de Aceptación (Gherkin):**

**Escenario 1: Cálculo de posición - Primera persona en cola**
```gherkin
Given la cola de tipo CAJA está vacía
When un cliente crea un ticket para CAJA
Then el sistema calcula positionInQueue = 1
And estimatedWaitMinutes = 5
And el cálculo es: 1 × 5min = 5min
```

**Escenario 2: Cálculo de posición - Cola con múltiples tickets**
```gherkin
Given la cola de tipo PERSONAL_BANKER tiene tickets:
  | numero | status     | createdAt           |
  | P01    | ATENDIENDO | 2025-12-15T10:00:00 |
  | P02    | EN_ESPERA  | 2025-12-15T10:05:00 |
  | P03    | EN_ESPERA  | 2025-12-15T10:10:00 |
  | P04    | EN_ESPERA  | 2025-12-15T10:15:00 |
When un cliente crea ticket P05 a las 2025-12-15T10:20:00
Then el sistema calcula positionInQueue = 5
And estimatedWaitMinutes = 75
And el cálculo es: 5 × 15min = 75min
```

**Escenario 3: Recálculo automático cuando ticket anterior se completa**
```gherkin
Given un ticket tiene:
  | numero | positionInQueue | estimatedWaitMinutes | queueType |
  | E05    | 5               | 100                  | EMPRESAS  |
When el ticket E01 (primero en cola) cambia a estado COMPLETADO
Then el sistema recalcula automáticamente para E05:
  | positionInQueue      | 4   |
  | estimatedWaitMinutes | 80  |
And el cálculo es: 4 × 20min = 80min
```

**Escenario 4: Cambio a estado PROXIMO cuando posición ≤ 3**
```gherkin
Given un ticket tiene:
  | numero | positionInQueue | status     |
  | C10    | 4               | EN_ESPERA  |
When un ticket anterior se completa
And el sistema recalcula positionInQueue = 3
Then el sistema actualiza status = PROXIMO
And el sistema programa envío del Mensaje 2 (pre-aviso)
```

**Escenario 5: Consulta de posición en tiempo real vía API**
```gherkin
Given un ticket existe con:
  | numero | queueType       | createdAt           |
  | P08    | PERSONAL_BANKER | 2025-12-15T10:30:00 |
And hay 6 tickets activos antes de P08 en la misma cola
When un cliente consulta GET /api/tickets/P08/position
Then el sistema retorna HTTP 200 con JSON:
```json
{
  "numero": "P08",
  "positionInQueue": 7,
  "estimatedWaitMinutes": 105,
  "queueType": "PERSONAL_BANKER",
  "status": "EN_ESPERA",
  "calculatedAt": "2025-12-15T10:35:00Z"
}
```
```

**Escenario 6: Cálculo para cola de GERENCIA (tiempo más largo)**
```gherkin
Given la cola de tipo GERENCIA tiene 2 tickets EN_ESPERA
When un cliente crea un nuevo ticket para GERENCIA
Then el sistema calcula positionInQueue = 3
And estimatedWaitMinutes = 90
And el cálculo es: 3 × 30min = 90min
```

**Escenario 7: Ticket en estado ATENDIENDO no afecta posición de siguientes**
```gherkin
Given la cola CAJA tiene tickets:
  | numero | status     | createdAt           |
  | C01    | ATENDIENDO | 2025-12-15T10:00:00 |
  | C02    | EN_ESPERA  | 2025-12-15T10:05:00 |
  | C03    | EN_ESPERA  | 2025-12-15T10:10:00 |
When el sistema calcula posición para C02
Then positionInQueue = 2
And el ticket C01 (ATENDIENDO) se cuenta en la posición
When el sistema calcula posición para C03
Then positionInQueue = 3
```

**Postcondiciones:**
- Posición calculada correctamente según orden FIFO
- Tiempo estimado calculado según fórmula RN-010
- Estado actualizado a PROXIMO si posición ≤ 3
- Cálculo disponible en tiempo real vía API

**Endpoints HTTP:**
- `GET /api/tickets/{numero}/position` - Consultar posición y tiempo estimado de un ticket

**Ejemplo de Respuesta API:**
```json
{
  "numero": "P08",
  "positionInQueue": 7,
  "estimatedWaitMinutes": 105,
  "queueType": "PERSONAL_BANKER",
  "status": "EN_ESPERA",
  "ticketsAhead": 6,
  "calculatedAt": "2025-12-15T10:35:00Z"
}
```

---

### RF-004: Asignar Ticket a Ejecutivo Automáticamente

**Descripción:**  
El sistema debe asignar automáticamente el siguiente ticket en cola cuando un ejecutivo se libere, considerando: prioridad de colas (GERENCIA > EMPRESAS > PERSONAL_BANKER > CAJA), balanceo de carga entre ejecutivos disponibles, y orden FIFO dentro de cada cola. La asignación debe ser instantánea y notificar tanto al cliente como al ejecutivo.

**Prioridad:** Alta

**Actor Principal:** Sistema (automatizado)

**Precondiciones:**
- Al menos un ejecutivo con estado AVAILABLE
- Al menos un ticket con estado EN_ESPERA o PROXIMO
- Sistema de notificaciones operativo

**Modelo de Datos (Entidad Advisor):**

| Campo | Tipo | Descripción | Ejemplo |
|-------|------|-------------|---------|
| id | UUID | Identificador único del asesor | b1c2d3e4-f5g6-7h8i-9j0k-l1m2n3o4p5q6 |
| name | String | Nombre completo del asesor | Juan Pérez |
| email | String | Email corporativo | juan.perez@banco.com |
| status | Enum | Estado (AVAILABLE, BUSY, OFFLINE) | AVAILABLE |
| moduleNumber | Integer | Número de módulo (1-5) | 3 |
| queueTypes | Array | Tipos de cola que puede atender | [CAJA, PERSONAL_BANKER] |
| assignedTicketsCount | Integer | Contador de tickets asignados hoy | 12 |
| currentTicketId | UUID | Ticket actualmente atendiendo (nullable) | null |

**Algoritmo de Asignación:**

```
1. Buscar tickets pendientes ordenados por:
   - Prioridad de cola (GERENCIA=4, EMPRESAS=3, PERSONAL_BANKER=2, CAJA=1) DESC
   - createdAt ASC (FIFO dentro de cada cola)

2. Para el primer ticket encontrado:
   - Buscar asesores con:
     * status = AVAILABLE
     * queueType del ticket está en queueTypes del asesor
   - Ordenar por assignedTicketsCount ASC (balanceo de carga)
   - Seleccionar el primero

3. Asignar ticket al asesor:
   - ticket.assignedAdvisor = asesor.id
   - ticket.assignedModuleNumber = asesor.moduleNumber
   - ticket.status = ATENDIENDO
   - asesor.status = BUSY
   - asesor.currentTicketId = ticket.id
   - asesor.assignedTicketsCount += 1

4. Notificar:
   - Enviar Mensaje 3 al cliente (Telegram)
   - Notificar al asesor en su terminal
```

**Prioridades de Cola:**

| QueueType | Prioridad Numérica | Orden de Asignación |
|-----------|-------------------|---------------------|
| GERENCIA | 4 | 1° (máxima prioridad) |
| EMPRESAS | 3 | 2° |
| PERSONAL_BANKER | 2 | 3° |
| CAJA | 1 | 4° (mínima prioridad) |

**Reglas de Negocio Aplicables:**
- RN-002: Prioridad de colas (GERENCIA > EMPRESAS > PERSONAL_BANKER > CAJA)
- RN-003: Orden FIFO dentro de cada cola
- RN-004: Balanceo de carga (seleccionar asesor con menor assignedTicketsCount)
- RN-013: Estados de asesor (AVAILABLE, BUSY, OFFLINE)

**Criterios de Aceptación (Gherkin):**

**Escenario 1: Asignación exitosa con un solo asesor disponible**
```gherkin
Given existe un ticket en cola:
  | numero | queueType | status     | createdAt           |
  | C05    | CAJA      | EN_ESPERA  | 2025-12-15T10:30:00 |
And existe un asesor disponible:
  | name       | status    | moduleNumber | queueTypes | assignedTicketsCount |
  | Ana López  | AVAILABLE | 2            | [CAJA]     | 5                    |
When el sistema ejecuta el proceso de asignación automática
Then el sistema asigna el ticket C05 a Ana López
And el ticket se actualiza con:
  | assignedAdvisor      | Ana López |
  | assignedModuleNumber | 2         |
  | status               | ATENDIENDO|
And el asesor se actualiza con:
  | status               | BUSY      |
  | currentTicketId      | uuid-C05  |
  | assignedTicketsCount | 6         |
And el sistema envía Mensaje 3 al cliente vía Telegram
And el sistema notifica al asesor en su terminal
```

**Escenario 2: Balanceo de carga - Seleccionar asesor con menos tickets**
```gherkin
Given existe un ticket en cola:
  | numero | queueType       | status     |
  | P10    | PERSONAL_BANKER | EN_ESPERA  |
And existen múltiples asesores disponibles:
  | name         | status    | moduleNumber | queueTypes          | assignedTicketsCount |
  | Carlos Ruiz  | AVAILABLE | 1            | [PERSONAL_BANKER]   | 8                    |
  | María Silva  | AVAILABLE | 3            | [PERSONAL_BANKER]   | 5                    |
  | Pedro Gómez  | AVAILABLE | 4            | [PERSONAL_BANKER]   | 10                   |
When el sistema ejecuta el proceso de asignación
Then el sistema selecciona a María Silva (menor assignedTicketsCount = 5)
And el ticket P10 se asigna a María Silva en módulo 3
```

**Escenario 3: Prioridad de colas - GERENCIA antes que CAJA**
```gherkin
Given existen tickets en diferentes colas:
  | numero | queueType | status     | createdAt           |
  | C01    | CAJA      | EN_ESPERA  | 2025-12-15T10:00:00 |
  | G01    | GERENCIA  | EN_ESPERA  | 2025-12-15T10:05:00 |
And existe un asesor que puede atender ambas colas:
  | name        | status    | queueTypes         |
  | Luis Torres | AVAILABLE | [CAJA, GERENCIA]   |
When el sistema ejecuta el proceso de asignación
Then el sistema asigna G01 primero (prioridad 4 > prioridad 1)
And el ticket C01 permanece EN_ESPERA
```

**Escenario 4: FIFO dentro de la misma cola**
```gherkin
Given existen múltiples tickets en cola EMPRESAS:
  | numero | queueType | status     | createdAt           |
  | E01    | EMPRESAS  | EN_ESPERA  | 2025-12-15T10:00:00 |
  | E02    | EMPRESAS  | EN_ESPERA  | 2025-12-15T10:05:00 |
  | E03    | EMPRESAS  | EN_ESPERA  | 2025-12-15T10:10:00 |
And existe un asesor disponible para EMPRESAS
When el sistema ejecuta el proceso de asignación
Then el sistema asigna E01 (createdAt más antiguo)
And E02 y E03 permanecen EN_ESPERA
```

**Escenario 5: No hay asesores disponibles - Ticket permanece en espera**
```gherkin
Given existe un ticket en cola:
  | numero | queueType | status     |
  | P05    | PERSONAL_BANKER | EN_ESPERA |
And todos los asesores están ocupados:
  | name        | status  | queueTypes          |
  | Ana López   | BUSY    | [PERSONAL_BANKER]   |
  | Carlos Ruiz | BUSY    | [PERSONAL_BANKER]   |
  | María Silva | OFFLINE | [PERSONAL_BANKER]   |
When el sistema ejecuta el proceso de asignación
Then el ticket P05 permanece con status = EN_ESPERA
And NO se realiza ninguna asignación
And el sistema reintenta en el próximo ciclo
```

**Escenario 6: Asesor no calificado para el tipo de cola**
```gherkin
Given existe un ticket en cola:
  | numero | queueType | status     |
  | G02    | GERENCIA  | EN_ESPERA  |
And existen asesores disponibles:
  | name        | status    | queueTypes     |
  | Ana López   | AVAILABLE | [CAJA]         |
  | Carlos Ruiz | AVAILABLE | [EMPRESAS]     |
When el sistema ejecuta el proceso de asignación
Then el ticket G02 NO se asigna (ningún asesor calificado)
And el ticket permanece EN_ESPERA
And el sistema espera a que un asesor calificado esté disponible
```

**Escenario 7: Liberación de asesor al completar ticket**
```gherkin
Given un asesor está atendiendo un ticket:
  | name       | status | currentTicketId | assignedTicketsCount |
  | Ana López  | BUSY   | uuid-C05        | 6                    |
When el asesor marca el ticket C05 como COMPLETADO
Then el sistema actualiza el asesor:
  | status          | AVAILABLE |
  | currentTicketId | null      |
And el sistema ejecuta automáticamente el proceso de asignación
And si hay tickets EN_ESPERA, asigna el siguiente según prioridad
```

**Postcondiciones:**
- Ticket asignado con estado ATENDIENDO
- Asesor actualizado con estado BUSY
- Mensaje 3 enviado al cliente vía Telegram
- Asesor notificado en su terminal
- Evento de auditoría registrado: "TICKET_ASIGNADO"

**Endpoints HTTP:**
- Ninguno (proceso interno automatizado)
- `PUT /api/admin/advisors/{id}/status` - Cambiar estado de asesor manualmente (para casos especiales)

---

### RF-005: Gestionar Múltiples Colas

**Descripción:**  
El sistema debe gestionar cuatro tipos de cola independientes con diferentes características operacionales: CAJA (transacciones básicas, 5 min promedio, prioridad baja), PERSONAL_BANKER (productos financieros, 15 min promedio, prioridad media), EMPRESAS (clientes corporativos, 20 min promedio, prioridad media), y GERENCIA (casos especiales, 30 min promedio, prioridad máxima). Cada cola opera de forma independiente con sus propias métricas y estadísticas.

**Prioridad:** Alta

**Actor Principal:** Sistema

**Precondiciones:**
- Sistema operativo con base de datos activa
- Al menos un asesor configurado por tipo de cola

**Características de las Colas:**

| Cola | Tipo de Atención | Tiempo Promedio | Prioridad | Prefijo | Casos de Uso |
|------|------------------|-----------------|-----------|---------|--------------|
| CAJA | Transacciones básicas | 5 min | 1 (baja) | C | Depósitos, retiros, pagos |
| PERSONAL_BANKER | Productos financieros | 15 min | 2 (media) | P | Créditos, inversiones, seguros |
| EMPRESAS | Clientes corporativos | 20 min | 3 (media) | E | Cuentas empresariales, nóminas |
| GERENCIA | Casos especiales | 30 min | 4 (máxima) | G | Reclamos, casos complejos |

**Reglas de Negocio Aplicables:**
- RN-002: Prioridad de colas para asignación
- RN-003: Orden FIFO dentro de cada cola
- RN-006: Prefijos por tipo de cola
- RN-010: Tiempo estimado según tipo de cola

**Criterios de Aceptación (Gherkin):**

**Escenario 1: Consultar estado de cola específica**
```gherkin
Given existen tickets en cola CAJA:
  | numero | status     | createdAt           |
  | C01    | ATENDIENDO | 2025-12-15T10:00:00 |
  | C02    | EN_ESPERA  | 2025-12-15T10:05:00 |
  | C03    | EN_ESPERA  | 2025-12-15T10:10:00 |
  | C04    | PROXIMO    | 2025-12-15T10:15:00 |
When un supervisor consulta GET /api/admin/queues/CAJA
Then el sistema retorna HTTP 200 con JSON:
```json
{
  "queueType": "CAJA",
  "displayName": "Caja",
  "averageWaitMinutes": 5,
  "priority": 1,
  "prefix": "C",
  "totalTickets": 4,
  "ticketsWaiting": 2,
  "ticketsInProgress": 1,
  "ticketsProximo": 1,
  "oldestTicketWaitMinutes": 20
}
```
```

**Escenario 2: Estadísticas detalladas de cola PERSONAL_BANKER**
```gherkin
Given la cola PERSONAL_BANKER tiene:
  | Métrica | Valor |
  | Tickets EN_ESPERA | 8 |
  | Tickets ATENDIENDO | 3 |
  | Tickets PROXIMO | 2 |
  | Tiempo espera más antiguo | 45 minutos |
When un supervisor consulta GET /api/admin/queues/PERSONAL_BANKER/stats
Then el sistema retorna HTTP 200 con JSON:
```json
{
  "queueType": "PERSONAL_BANKER",
  "statistics": {
    "totalActive": 13,
    "waiting": 8,
    "inProgress": 3,
    "proximo": 2,
    "averageWaitTime": 15,
    "longestWaitMinutes": 45,
    "availableAdvisors": 2,
    "busyAdvisors": 3
  },
  "timestamp": "2025-12-15T10:30:00Z"
}
```
```

**Escenario 3: Cola GERENCIA con prioridad máxima**
```gherkin
Given existen tickets en múltiples colas:
  | numero | queueType | status     | createdAt           |
  | C05    | CAJA      | EN_ESPERA  | 2025-12-15T10:00:00 |
  | P10    | PERSONAL_BANKER | EN_ESPERA | 2025-12-15T10:05:00 |
  | G01    | GERENCIA  | EN_ESPERA  | 2025-12-15T10:10:00 |
And un asesor se libera que puede atender las 3 colas
When el sistema ejecuta asignación automática
Then el sistema asigna G01 primero (prioridad 4)
And las colas CAJA y PERSONAL_BANKER esperan
```

**Escenario 4: Operación independiente de colas**
```gherkin
Given la cola EMPRESAS tiene 10 tickets EN_ESPERA
And la cola CAJA tiene 2 tickets EN_ESPERA
When un asesor de CAJA se libera
Then el sistema asigna un ticket de CAJA
And la cola EMPRESAS NO se ve afectada
And cada cola mantiene su propio orden FIFO
```

**Escenario 5: Consultar todas las colas simultáneamente**
```gherkin
Given el sistema tiene las 4 colas operativas
When un supervisor consulta GET /api/admin/queues
Then el sistema retorna HTTP 200 con JSON:
```json
{
  "queues": [
    {
      "queueType": "CAJA",
      "totalWaiting": 5,
      "averageWaitMinutes": 25
    },
    {
      "queueType": "PERSONAL_BANKER",
      "totalWaiting": 8,
      "averageWaitMinutes": 120
    },
    {
      "queueType": "EMPRESAS",
      "totalWaiting": 3,
      "averageWaitMinutes": 60
    },
    {
      "queueType": "GERENCIA",
      "totalWaiting": 1,
      "averageWaitMinutes": 30
    }
  ],
  "timestamp": "2025-12-15T10:30:00Z"
}
```
```

**Escenario 6: Reseteo diario de numeración por cola**
```gherkin
Given es el inicio de un nuevo día operativo (00:00:00)
And ayer el último ticket de CAJA fue C99
And ayer el último ticket de PERSONAL_BANKER fue P45
When el sistema ejecuta el proceso de reseteo diario
Then el próximo ticket de CAJA será C01
And el próximo ticket de PERSONAL_BANKER será P01
And cada cola resetea su numeración independientemente
```

**Escenario 7: Alerta de cola crítica (más de 15 esperando)**
```gherkin
Given la cola PERSONAL_BANKER tiene 14 tickets EN_ESPERA
When se crea un nuevo ticket para PERSONAL_BANKER
And el total de tickets EN_ESPERA llega a 15
Then el sistema genera una alerta "COLA_CRITICA"
And el sistema notifica al supervisor en el dashboard
And la alerta incluye:
  | queueType | PERSONAL_BANKER |
  | totalWaiting | 15 |
  | severity | HIGH |
```

**Postcondiciones:**
- Cada cola opera independientemente
- Estadísticas actualizadas en tiempo real
- Alertas generadas cuando se superan umbrales
- Métricas disponibles para análisis

**Endpoints HTTP:**
- `GET /api/admin/queues` - Listar todas las colas con estadísticas básicas
- `GET /api/admin/queues/{type}` - Obtener estado detallado de una cola específica
- `GET /api/admin/queues/{type}/stats` - Obtener estadísticas avanzadas de una cola

**Ejemplo de Respuesta - Estado Detallado de Cola:**
```json
{
  "queueType": "EMPRESAS",
  "displayName": "Empresas",
  "configuration": {
    "averageWaitMinutes": 20,
    "priority": 3,
    "prefix": "E"
  },
  "currentState": {
    "totalTickets": 12,
    "ticketsWaiting": 7,
    "ticketsInProgress": 4,
    "ticketsProximo": 1,
    "oldestTicketWaitMinutes": 80
  },
  "advisors": {
    "available": 1,
    "busy": 4,
    "offline": 0,
    "total": 5
  },
  "alerts": [
    {
      "type": "HIGH_WAIT_TIME",
      "message": "Ticket más antiguo esperando 80 minutos",
      "severity": "MEDIUM"
    }
  ],
  "timestamp": "2025-12-15T10:30:00Z"
}
```

---

### RF-006: Consultar Estado del Ticket

**Descripción:**  
El sistema debe permitir al cliente consultar en cualquier momento el estado de su ticket, mostrando: estado actual, posición en cola, tiempo estimado actualizado, ejecutivo asignado (si aplica), y módulo de atención. La consulta puede realizarse por UUID (código de referencia) o por número de ticket, y debe retornar información actualizada en tiempo real.

**Prioridad:** Media

**Actor Principal:** Cliente

**Precondiciones:**
- Ticket existe en el sistema
- Cliente conoce el UUID o número de ticket

**Información Retornada:**

| Campo | Descripción | Disponible en Estados |
|-------|-------------|----------------------|
| codigoReferencia | UUID del ticket | Todos |
| numero | Número de ticket (ej: C05) | Todos |
| status | Estado actual | Todos |
| positionInQueue | Posición en cola | EN_ESPERA, PROXIMO |
| estimatedWaitMinutes | Tiempo estimado de espera | EN_ESPERA, PROXIMO |
| queueType | Tipo de cola | Todos |
| createdAt | Fecha/hora de creación | Todos |
| assignedAdvisor | Nombre del asesor | ATENDIENDO, COMPLETADO |
| assignedModuleNumber | Número de módulo | ATENDIENDO, COMPLETADO |
| completedAt | Fecha/hora de finalización | COMPLETADO |

**Reglas de Negocio Aplicables:**
- RN-009: Estados de ticket (EN_ESPERA, PROXIMO, ATENDIENDO, COMPLETADO, CANCELADO, NO_ATENDIDO)
- RN-010: Cálculo de tiempo estimado actualizado

**Criterios de Aceptación (Gherkin):**

**Escenario 1: Consultar ticket EN_ESPERA por UUID**
```gherkin
Given existe un ticket con:
  | codigoReferencia | a1b2c3d4-e5f6-7g8h-9i0j-k1l2m3n4o5p6 |
  | numero           | C05                                  |
  | status           | EN_ESPERA                            |
  | positionInQueue  | 5                                    |
  | queueType        | CAJA                                 |
When un cliente consulta GET /api/tickets/a1b2c3d4-e5f6-7g8h-9i0j-k1l2m3n4o5p6
Then el sistema retorna HTTP 200 con JSON:
```json
{
  "codigoReferencia": "a1b2c3d4-e5f6-7g8h-9i0j-k1l2m3n4o5p6",
  "numero": "C05",
  "status": "EN_ESPERA",
  "positionInQueue": 5,
  "estimatedWaitMinutes": 25,
  "queueType": "CAJA",
  "createdAt": "2025-12-15T10:30:00Z",
  "assignedAdvisor": null,
  "assignedModuleNumber": null
}
```
```

**Escenario 2: Consultar ticket PROXIMO por número**
```gherkin
Given existe un ticket con:
  | numero          | P08       |
  | status          | PROXIMO   |
  | positionInQueue | 2         |
  | queueType       | PERSONAL_BANKER |
When un cliente consulta GET /api/tickets/P08/position
Then el sistema retorna HTTP 200 con JSON:
```json
{
  "numero": "P08",
  "status": "PROXIMO",
  "positionInQueue": 2,
  "estimatedWaitMinutes": 30,
  "queueType": "PERSONAL_BANKER",
  "message": "¡Pronto será tu turno! Acércate a la sucursal.",
  "calculatedAt": "2025-12-15T10:35:00Z"
}
```
```

**Escenario 3: Consultar ticket ATENDIENDO con asesor asignado**
```gherkin
Given existe un ticket con:
  | numero               | E03        |
  | status               | ATENDIENDO |
  | assignedAdvisor      | Juan Pérez |
  | assignedModuleNumber | 3          |
  | queueType            | EMPRESAS   |
When un cliente consulta GET /api/tickets/E03/position
Then el sistema retorna HTTP 200 con JSON:
```json
{
  "numero": "E03",
  "status": "ATENDIENDO",
  "queueType": "EMPRESAS",
  "assignedAdvisor": "Juan Pérez",
  "assignedModuleNumber": 3,
  "message": "Estás siendo atendido en el módulo 3",
  "positionInQueue": null,
  "estimatedWaitMinutes": null
}
```
```

**Escenario 4: Consultar ticket COMPLETADO**
```gherkin
Given existe un ticket con:
  | numero               | G01        |
  | status               | COMPLETADO |
  | assignedAdvisor      | Ana López  |
  | assignedModuleNumber | 5          |
  | completedAt          | 2025-12-15T11:00:00Z |
When un cliente consulta GET /api/tickets/G01/position
Then el sistema retorna HTTP 200 con JSON:
```json
{
  "numero": "G01",
  "status": "COMPLETADO",
  "queueType": "GERENCIA",
  "assignedAdvisor": "Ana López",
  "assignedModuleNumber": 5,
  "completedAt": "2025-12-15T11:00:00Z",
  "message": "Tu atención ha sido completada"
}
```
```

**Escenario 5: Error - Ticket no existe**
```gherkin
Given NO existe un ticket con UUID "invalid-uuid-123"
When un cliente consulta GET /api/tickets/invalid-uuid-123
Then el sistema retorna HTTP 404 Not Found con JSON:
```json
{
  "error": "TICKET_NO_ENCONTRADO",
  "mensaje": "No se encontró un ticket con el identificador proporcionado",
  "identificador": "invalid-uuid-123"
}
```
```

**Escenario 6: Actualización en tiempo real de posición**
```gherkin
Given un ticket tiene positionInQueue = 5
When un cliente consulta el estado a las 10:30:00
Then el sistema retorna positionInQueue = 5
And estimatedWaitMinutes = 25
When otro ticket se completa
And el cliente consulta nuevamente a las 10:32:00
Then el sistema retorna positionInQueue = 4
And estimatedWaitMinutes = 20
And el cálculo se actualiza automáticamente
```

**Escenario 7: Consultar ticket CANCELADO**
```gherkin
Given existe un ticket con:
  | numero | C10       |
  | status | CANCELADO |
When un cliente consulta GET /api/tickets/C10/position
Then el sistema retorna HTTP 200 con JSON:
```json
{
  "numero": "C10",
  "status": "CANCELADO",
  "queueType": "CAJA",
  "message": "Este ticket ha sido cancelado",
  "positionInQueue": null,
  "estimatedWaitMinutes": null
}
```
```

**Postcondiciones:**
- Cliente recibe información actualizada del ticket
- Cálculos de posición y tiempo reflejan estado actual de la cola
- Información de asesor disponible si ticket está asignado

**Endpoints HTTP:**
- `GET /api/tickets/{codigoReferencia}` - Consultar ticket por UUID
- `GET /api/tickets/{numero}/position` - Consultar posición por número de ticket

**Ejemplo de Respuesta Completa:**
```json
{
  "codigoReferencia": "a1b2c3d4-e5f6-7g8h-9i0j-k1l2m3n4o5p6",
  "numero": "P15",
  "status": "EN_ESPERA",
  "positionInQueue": 8,
  "estimatedWaitMinutes": 120,
  "queueType": "PERSONAL_BANKER",
  "queueDisplayName": "Personal Banker",
  "createdAt": "2025-12-15T10:30:00Z",
  "assignedAdvisor": null,
  "assignedModuleNumber": null,
  "ticketsAhead": 7,
  "calculatedAt": "2025-12-15T10:45:00Z",
  "message": "Hay 7 personas adelante. Tiempo estimado: 120 minutos"
}
```

---

### RF-007: Panel de Monitoreo para Supervisor

**Descripción:**  
El sistema debe proveer un dashboard en tiempo real para supervisores que muestre: resumen de tickets por estado, cantidad de clientes en espera por cola, estado de ejecutivos, tiempos promedio de atención, y alertas de situaciones críticas. El dashboard debe actualizarse automáticamente cada 5 segundos mediante WebSocket para reflejar cambios en tiempo real sin necesidad de refrescar la página.

**Prioridad:** Alta

**Actor Principal:** Supervisor

**Precondiciones:**
- Usuario autenticado con rol de Supervisor
- Sistema operativo con datos actualizados
- Conexión WebSocket establecida

**Métricas del Dashboard:**

| Categoría | Métricas | Actualización |
|-----------|----------|---------------|
| Tickets | Total activos, por estado, por cola | Cada 5 segundos |
| Asesores | Disponibles, ocupados, offline | Cada 5 segundos |
| Tiempos | Promedio de espera, tiempo más largo | Cada 5 segundos |
| Alertas | Colas críticas, tiempos excesivos | En tiempo real |

**Reglas de Negocio Aplicables:**
- RN-009: Estados de ticket para conteo
- RN-013: Estados de asesor para disponibilidad
- Umbral de alerta: Cola crítica cuando ≥ 15 tickets EN_ESPERA

**Criterios de Aceptación (Gherkin):**

**Escenario 1: Dashboard muestra resumen general de tickets**
```gherkin
Given el sistema tiene tickets en diferentes estados:
  | status     | cantidad |
  | EN_ESPERA  | 12       |
  | PROXIMO    | 4        |
  | ATENDIENDO | 8        |
  | COMPLETADO | 45       |
When un supervisor accede a GET /api/admin/dashboard
Then el sistema retorna HTTP 200 con JSON:
```json
{
  "summary": {
    "totalActive": 24,
    "totalToday": 69,
    "byStatus": {
      "EN_ESPERA": 12,
      "PROXIMO": 4,
      "ATENDIENDO": 8,
      "COMPLETADO": 45
    }
  },
  "timestamp": "2025-12-15T10:30:00Z",
  "autoRefreshSeconds": 5
}
```
```

**Escenario 2: Dashboard muestra estado de colas**
```gherkin
Given existen tickets distribuidos en las 4 colas:
  | queueType       | EN_ESPERA | ATENDIENDO | avgWaitMinutes |
  | CAJA            | 5         | 2          | 25             |
  | PERSONAL_BANKER | 8         | 3          | 120            |
  | EMPRESAS        | 3         | 2          | 60             |
  | GERENCIA        | 1         | 1          | 30             |
When un supervisor consulta GET /api/admin/summary
Then el sistema retorna HTTP 200 con JSON:
```json
{
  "queues": [
    {
      "queueType": "CAJA",
      "waiting": 5,
      "inProgress": 2,
      "averageWaitMinutes": 25,
      "longestWaitMinutes": 35,
      "status": "NORMAL"
    },
    {
      "queueType": "PERSONAL_BANKER",
      "waiting": 8,
      "inProgress": 3,
      "averageWaitMinutes": 120,
      "longestWaitMinutes": 180,
      "status": "NORMAL"
    },
    {
      "queueType": "EMPRESAS",
      "waiting": 3,
      "inProgress": 2,
      "averageWaitMinutes": 60,
      "longestWaitMinutes": 80,
      "status": "NORMAL"
    },
    {
      "queueType": "GERENCIA",
      "waiting": 1,
      "inProgress": 1,
      "averageWaitMinutes": 30,
      "longestWaitMinutes": 30,
      "status": "NORMAL"
    }
  ],
  "timestamp": "2025-12-15T10:30:00Z"
}
```
```

**Escenario 3: Dashboard muestra estado de asesores**
```gherkin
Given existen asesores en diferentes estados:
  | name        | status    | queueTypes          | currentTicket |
  | Ana López   | AVAILABLE | [CAJA]              | null          |
  | Juan Pérez  | BUSY      | [PERSONAL_BANKER]   | P08           |
  | María Silva | BUSY      | [EMPRESAS]          | E03           |
  | Carlos Ruiz | OFFLINE   | [GERENCIA]          | null          |
  | Luis Torres | AVAILABLE | [CAJA, EMPRESAS]    | null          |
When un supervisor consulta GET /api/admin/advisors
Then el sistema retorna HTTP 200 con JSON:
```json
{
  "advisors": [
    {
      "name": "Ana López",
      "status": "AVAILABLE",
      "queueTypes": ["CAJA"],
      "moduleNumber": 1,
      "currentTicket": null,
      "assignedTicketsToday": 12
    },
    {
      "name": "Juan Pérez",
      "status": "BUSY",
      "queueTypes": ["PERSONAL_BANKER"],
      "moduleNumber": 2,
      "currentTicket": "P08",
      "assignedTicketsToday": 8
    },
    {
      "name": "María Silva",
      "status": "BUSY",
      "queueTypes": ["EMPRESAS"],
      "moduleNumber": 3,
      "currentTicket": "E03",
      "assignedTicketsToday": 10
    },
    {
      "name": "Carlos Ruiz",
      "status": "OFFLINE",
      "queueTypes": ["GERENCIA"],
      "moduleNumber": 4,
      "currentTicket": null,
      "assignedTicketsToday": 5
    },
    {
      "name": "Luis Torres",
      "status": "AVAILABLE",
      "queueTypes": ["CAJA", "EMPRESAS"],
      "moduleNumber": 5,
      "currentTicket": null,
      "assignedTicketsToday": 15
    }
  ],
  "summary": {
    "total": 5,
    "available": 2,
    "busy": 2,
    "offline": 1
  },
  "timestamp": "2025-12-15T10:30:00Z"
}
```
```

**Escenario 4: Alerta de cola crítica (≥ 15 tickets esperando)**
```gherkin
Given la cola PERSONAL_BANKER tiene 14 tickets EN_ESPERA
When se crea un nuevo ticket para PERSONAL_BANKER
And el total de tickets EN_ESPERA llega a 15
Then el sistema genera una alerta:
```json
{
  "alertType": "COLA_CRITICA",
  "severity": "HIGH",
  "queueType": "PERSONAL_BANKER",
  "ticketsWaiting": 15,
  "message": "Cola PERSONAL_BANKER tiene 15 tickets esperando",
  "timestamp": "2025-12-15T10:30:00Z",
  "recommendedAction": "Asignar más asesores a esta cola"
}
```
And el dashboard muestra la alerta en tiempo real vía WebSocket
And el supervisor recibe notificación visual
```

**Escenario 5: Actualización automática cada 5 segundos vía WebSocket**
```gherkin
Given un supervisor tiene el dashboard abierto
And la conexión WebSocket está establecida
When transcurren 5 segundos
Then el sistema envía actualización automática vía WebSocket:
```json
{
  "type": "DASHBOARD_UPDATE",
  "data": {
    "totalActive": 24,
    "byStatus": {
      "EN_ESPERA": 12,
      "PROXIMO": 4,
      "ATENDIENDO": 8
    },
    "alerts": []
  },
  "timestamp": "2025-12-15T10:30:05Z"
}
```
And el dashboard se actualiza sin refrescar la página
```

**Escenario 6: Estadísticas de asesores con métricas de productividad**
```gherkin
Given es el final del día operativo
When un supervisor consulta GET /api/admin/advisors/stats
Then el sistema retorna HTTP 200 con JSON:
```json
{
  "date": "2025-12-15",
  "advisorStats": [
    {
      "name": "Ana López",
      "ticketsCompleted": 12,
      "averageServiceMinutes": 4.5,
      "totalServiceMinutes": 54,
      "efficiency": "HIGH"
    },
    {
      "name": "Juan Pérez",
      "ticketsCompleted": 8,
      "averageServiceMinutes": 16.2,
      "totalServiceMinutes": 130,
      "efficiency": "NORMAL"
    },
    {
      "name": "María Silva",
      "ticketsCompleted": 10,
      "averageServiceMinutes": 19.5,
      "totalServiceMinutes": 195,
      "efficiency": "NORMAL"
    }
  ],
  "summary": {
    "totalTicketsCompleted": 30,
    "averageServiceMinutes": 12.6,
    "mostProductiveAdvisor": "Ana López"
  }
}
```
```

**Escenario 7: Cambiar estado de asesor manualmente**
```gherkin
Given un asesor está en estado AVAILABLE:
  | name       | status    | moduleNumber |
  | Ana López  | AVAILABLE | 1            |
When un supervisor ejecuta PUT /api/admin/advisors/{id}/status con:
```json
{
  "status": "OFFLINE",
  "reason": "Almuerzo"
}
```
Then el sistema actualiza el asesor:
  | status | OFFLINE |
And el sistema retorna HTTP 200
And el dashboard refleja el cambio inmediatamente
And el asesor NO recibe más asignaciones automáticas
```

**Postcondiciones:**
- Dashboard actualizado cada 5 segundos
- Alertas generadas en tiempo real
- Supervisor tiene visibilidad completa de operación
- Métricas disponibles para análisis

**Endpoints HTTP:**
- `GET /api/admin/dashboard` - Resumen general del dashboard
- `GET /api/admin/summary` - Resumen detallado de colas
- `GET /api/admin/advisors` - Estado de todos los asesores
- `GET /api/admin/advisors/stats` - Estadísticas de productividad
- `PUT /api/admin/advisors/{id}/status` - Cambiar estado de asesor manualmente

**WebSocket:**
- `ws://host/dashboard` - Canal para actualizaciones en tiempo real

**Ejemplo de Payload WebSocket:**
```json
{
  "type": "DASHBOARD_UPDATE",
  "data": {
    "summary": {
      "totalActive": 24,
      "byStatus": {
        "EN_ESPERA": 12,
        "PROXIMO": 4,
        "ATENDIENDO": 8
      }
    },
    "alerts": [
      {
        "alertType": "COLA_CRITICA",
        "queueType": "PERSONAL_BANKER",
        "ticketsWaiting": 15,
        "severity": "HIGH"
      }
    ]
  },
  "timestamp": "2025-12-15T10:30:05Z"
}
```

---

### RF-008: Registrar Auditoría de Eventos

**Descripción:**  
El sistema debe registrar automáticamente todos los eventos relevantes del ciclo de vida de tickets, asignaciones, cambios de estado, envío de mensajes, y acciones de usuarios. Cada registro de auditoría debe incluir: timestamp preciso, tipo de evento, actor involucrado (sistema o usuario), entityId afectado, y cambios de estado (before/after). Los registros deben ser inmutables y estar disponibles para análisis, cumplimiento normativo y troubleshooting.

**Prioridad:** Alta

**Actor Principal:** Sistema (automatizado)

**Precondiciones:**
- Sistema operativo con base de datos activa
- Tabla de auditoría configurada

**Modelo de Datos (Entidad AuditEvent):**

| Campo | Tipo | Descripción | Ejemplo |
|-------|------|-------------|---------|
| id | BIGSERIAL | Identificador único del evento | 1001 |
| eventType | String | Tipo de evento auditado | TICKET_CREADO |
| entityType | String | Tipo de entidad afectada | TICKET |
| entityId | String | ID de la entidad afectada | a1b2c3d4-e5f6... |
| actor | String | Quién ejecutó la acción | SYSTEM, user@banco.com |
| timestamp | Timestamp | Fecha/hora exacta del evento | 2025-12-15T10:30:00.123Z |
| beforeState | JSONB | Estado anterior (nullable) | {"status": "EN_ESPERA"} |
| afterState | JSONB | Estado posterior | {"status": "ATENDIENDO"} |
| metadata | JSONB | Información adicional | {"moduleNumber": 3} |

**Tipos de Eventos Auditados:**

| EventType | Descripción | EntityType | Actor |
|-----------|-------------|------------|-------|
| TICKET_CREADO | Ticket creado por cliente | TICKET | SYSTEM |
| TICKET_ASIGNADO | Ticket asignado a asesor | TICKET | SYSTEM |
| TICKET_COMPLETADO | Ticket marcado como completado | TICKET | ADVISOR |
| TICKET_CANCELADO | Ticket cancelado | TICKET | SYSTEM/SUPERVISOR |
| MENSAJE_ENVIADO | Mensaje Telegram enviado | MENSAJE | SYSTEM |
| MENSAJE_FALLIDO | Mensaje Telegram falló | MENSAJE | SYSTEM |
| ASESOR_ESTADO_CAMBIADO | Estado de asesor modificado | ADVISOR | SUPERVISOR |
| DASHBOARD_ACCEDIDO | Supervisor accedió al dashboard | DASHBOARD | SUPERVISOR |

**Reglas de Negocio Aplicables:**
- RN-011: Auditoría obligatoria para todos los eventos críticos
- Inmutabilidad: Los registros de auditoría NO pueden ser modificados o eliminados
- Retención: Registros deben mantenerse por mínimo 1 año

**Criterios de Aceptación (Gherkin):**

**Escenario 1: Auditar creación de ticket**
```gherkin
Given un cliente crea un ticket exitosamente
When el sistema completa la creación del ticket C05
Then el sistema registra un evento de auditoría:
  | eventType   | TICKET_CREADO                        |
  | entityType  | TICKET                               |
  | entityId    | a1b2c3d4-e5f6-7g8h-9i0j-k1l2m3n4o5p6 |
  | actor       | SYSTEM                               |
  | beforeState | null                                 |
  | afterState  | {"status": "EN_ESPERA", "numero": "C05", "queueType": "CAJA"} |
And el timestamp refleja el momento exacto de creación
And el registro es inmutable
```

**Escenario 2: Auditar asignación de ticket a asesor**
```gherkin
Given un ticket P08 está EN_ESPERA
When el sistema asigna el ticket a asesor "Juan Pérez" en módulo 2
Then el sistema registra un evento de auditoría:
  | eventType   | TICKET_ASIGNADO |
  | entityType  | TICKET          |
  | entityId    | uuid-P08        |
  | actor       | SYSTEM          |
  | beforeState | {"status": "EN_ESPERA", "assignedAdvisor": null} |
  | afterState  | {"status": "ATENDIENDO", "assignedAdvisor": "Juan Pérez", "moduleNumber": 2} |
  | metadata    | {"advisorId": "uuid-advisor", "assignmentTime": "2025-12-15T10:30:00Z"} |
```

**Escenario 3: Auditar envío exitoso de mensaje**
```gherkin
Given un mensaje Telegram está programado
When el sistema envía exitosamente el Mensaje 1
And Telegram API retorna telegramMessageId "12345"
Then el sistema registra un evento de auditoría:
  | eventType   | MENSAJE_ENVIADO |
  | entityType  | MENSAJE         |
  | entityId    | 1001            |
  | actor       | SYSTEM          |
  | beforeState | {"estadoEnvio": "PENDIENTE", "intentos": 0} |
  | afterState  | {"estadoEnvio": "ENVIADO", "intentos": 1, "telegramMessageId": "12345"} |
```

**Escenario 4: Auditar fallo de mensaje después de 4 intentos**
```gherkin
Given un mensaje falló en los 4 intentos de envío
When el sistema marca el mensaje como FALLIDO
Then el sistema registra un evento de auditoría:
  | eventType   | MENSAJE_FALLIDO |
  | entityType  | MENSAJE         |
  | entityId    | 1002            |
  | actor       | SYSTEM          |
  | afterState  | {"estadoEnvio": "FALLIDO", "intentos": 4} |
  | metadata    | {"lastError": "Connection timeout", "failedAt": "2025-12-15T10:35:00Z"} |
```

**Escenario 5: Auditar cambio manual de estado de asesor**
```gherkin
Given un supervisor cambia el estado de un asesor
When el supervisor ejecuta PUT /api/admin/advisors/{id}/status
And cambia el estado de "AVAILABLE" a "OFFLINE"
Then el sistema registra un evento de auditoría:
  | eventType   | ASESOR_ESTADO_CAMBIADO |
  | entityType  | ADVISOR                |
  | entityId    | uuid-advisor           |
  | actor       | supervisor@banco.com   |
  | beforeState | {"status": "AVAILABLE"} |
  | afterState  | {"status": "OFFLINE", "reason": "Almuerzo"} |
  | metadata    | {"changedBy": "supervisor@banco.com", "ipAddress": "192.168.1.100"} |
```

**Escenario 6: Consultar historial de auditoría de un ticket**
```gherkin
Given un ticket C05 tiene múltiples eventos en su ciclo de vida
When un supervisor consulta GET /api/admin/audit/ticket/C05
Then el sistema retorna HTTP 200 con JSON:
```json
{
  "entityId": "a1b2c3d4-e5f6-7g8h-9i0j-k1l2m3n4o5p6",
  "entityType": "TICKET",
  "numero": "C05",
  "events": [
    {
      "id": 1001,
      "eventType": "TICKET_CREADO",
      "actor": "SYSTEM",
      "timestamp": "2025-12-15T10:30:00.123Z",
      "afterState": {
        "status": "EN_ESPERA",
        "numero": "C05",
        "queueType": "CAJA"
      }
    },
    {
      "id": 1002,
      "eventType": "TICKET_ASIGNADO",
      "actor": "SYSTEM",
      "timestamp": "2025-12-15T10:45:00.456Z",
      "beforeState": {
        "status": "EN_ESPERA"
      },
      "afterState": {
        "status": "ATENDIENDO",
        "assignedAdvisor": "Ana López",
        "moduleNumber": 1
      }
    },
    {
      "id": 1003,
      "eventType": "TICKET_COMPLETADO",
      "actor": "ana.lopez@banco.com",
      "timestamp": "2025-12-15T10:50:00.789Z",
      "beforeState": {
        "status": "ATENDIENDO"
      },
      "afterState": {
        "status": "COMPLETADO",
        "completedAt": "2025-12-15T10:50:00Z"
      }
    }
  ],
  "totalEvents": 3
}
```
```

**Escenario 7: Filtrar eventos de auditoría por tipo y rango de fechas**
```gherkin
Given existen múltiples eventos de auditoría en el sistema
When un supervisor consulta GET /api/admin/audit/events con filtros:
  | eventType | TICKET_ASIGNADO           |
  | startDate | 2025-12-15T00:00:00Z      |
  | endDate   | 2025-12-15T23:59:59Z      |
Then el sistema retorna HTTP 200 con JSON:
```json
{
  "filters": {
    "eventType": "TICKET_ASIGNADO",
    "startDate": "2025-12-15T00:00:00Z",
    "endDate": "2025-12-15T23:59:59Z"
  },
  "events": [
    {
      "id": 1002,
      "eventType": "TICKET_ASIGNADO",
      "entityId": "uuid-C05",
      "actor": "SYSTEM",
      "timestamp": "2025-12-15T10:45:00Z"
    },
    {
      "id": 1005,
      "eventType": "TICKET_ASIGNADO",
      "entityId": "uuid-P08",
      "actor": "SYSTEM",
      "timestamp": "2025-12-15T11:15:00Z"
    }
  ],
  "totalResults": 2,
  "page": 1,
  "pageSize": 50
}
```
```

**Postcondiciones:**
- Evento registrado en tabla de auditoría
- Registro es inmutable (no puede ser modificado)
- Timestamp preciso con milisegundos
- Información completa para análisis y troubleshooting

**Endpoints HTTP:**
- `GET /api/admin/audit/ticket/{numero}` - Historial de auditoría de un ticket
- `GET /api/admin/audit/events` - Consultar eventos con filtros (tipo, fecha, actor)

**Ejemplo de Registro de Auditoría Completo:**
```json
{
  "id": 1001,
  "eventType": "TICKET_CREADO",
  "entityType": "TICKET",
  "entityId": "a1b2c3d4-e5f6-7g8h-9i0j-k1l2m3n4o5p6",
  "actor": "SYSTEM",
  "timestamp": "2025-12-15T10:30:00.123Z",
  "beforeState": null,
  "afterState": {
    "numero": "C05",
    "status": "EN_ESPERA",
    "queueType": "CAJA",
    "positionInQueue": 5,
    "nationalId": "12345678-9"
  },
  "metadata": {
    "branchOffice": "Sucursal Centro",
    "terminalId": "TERM-001",
    "ipAddress": "192.168.1.50"
  }
}
```

---

## 5. Matriz de Trazabilidad

### 5.1 Matriz RF → Beneficio de Negocio → Endpoints

| RF | Requerimiento | Beneficio de Negocio | Endpoints HTTP |
|----|---------------|----------------------|----------------|
| RF-001 | Crear Ticket Digital | Digitalización del proceso, reducción de tiempo de emisión | POST /api/tickets |
| RF-002 | Enviar Notificaciones Automáticas | Movilidad del cliente, reducción de abandonos de 15% a 5% | Ninguno (automatizado) |
| RF-003 | Calcular Posición y Tiempo Estimado | Visibilidad de tiempos, mejora de NPS de 45 a 65 | GET /api/tickets/{numero}/position |
| RF-004 | Asignar Ticket a Ejecutivo Automáticamente | Incremento de 20% en tickets atendidos, balanceo de carga | PUT /api/admin/advisors/{id}/status |
| RF-005 | Gestionar Múltiples Colas | Priorización inteligente, optimización de recursos | GET /api/admin/queues, GET /api/admin/queues/{type}, GET /api/admin/queues/{type}/stats |
| RF-006 | Consultar Estado del Ticket | Transparencia, reducción de consultas presenciales | GET /api/tickets/{uuid}, GET /api/tickets/{numero}/position |
| RF-007 | Panel de Monitoreo para Supervisor | Supervisión operacional, detección de colas críticas | GET /api/admin/dashboard, GET /api/admin/summary, GET /api/admin/advisors, GET /api/admin/advisors/stats |
| RF-008 | Registrar Auditoría de Eventos | Trazabilidad completa, cumplimiento normativo | GET /api/admin/audit/ticket/{numero}, GET /api/admin/audit/events |

### 5.2 Matriz de Dependencias entre RFs

| RF | Depende de | Descripción de Dependencia |
|----|------------|----------------------------|
| RF-001 | - | Independiente (punto de entrada) |
| RF-002 | RF-001 | Requiere ticket creado para enviar notificaciones |
| RF-003 | RF-001 | Requiere tickets existentes para calcular posición |
| RF-004 | RF-001, RF-003 | Requiere tickets en cola y cálculo de prioridad |
| RF-005 | RF-001 | Requiere tickets para gestionar colas |
| RF-006 | RF-001, RF-003 | Requiere ticket existente y cálculo de posición |
| RF-007 | RF-001, RF-003, RF-004, RF-005 | Requiere datos de todos los RFs para dashboard |
| RF-008 | RF-001, RF-002, RF-004 | Audita eventos de todos los RFs |

### 5.3 Matriz de Endpoints HTTP

| Método | Endpoint | RF | Descripción | Autenticación |
|--------|----------|----|--------------|--------------| 
| POST | /api/tickets | RF-001 | Crear nuevo ticket | No |
| GET | /api/tickets/{uuid} | RF-006 | Consultar ticket por UUID | No |
| GET | /api/tickets/{numero}/position | RF-003, RF-006 | Consultar posición por número | No |
| GET | /api/admin/dashboard | RF-007 | Resumen general del dashboard | Sí (Supervisor) |
| GET | /api/admin/summary | RF-007 | Resumen detallado de colas | Sí (Supervisor) |
| GET | /api/admin/queues | RF-005 | Listar todas las colas | Sí (Supervisor) |
| GET | /api/admin/queues/{type} | RF-005 | Estado de cola específica | Sí (Supervisor) |
| GET | /api/admin/queues/{type}/stats | RF-005 | Estadísticas de cola | Sí (Supervisor) |
| GET | /api/admin/advisors | RF-007 | Estado de todos los asesores | Sí (Supervisor) |
| GET | /api/admin/advisors/stats | RF-007 | Estadísticas de asesores | Sí (Supervisor) |
| PUT | /api/admin/advisors/{id}/status | RF-004, RF-007 | Cambiar estado de asesor | Sí (Supervisor) |
| GET | /api/admin/audit/ticket/{numero} | RF-008 | Historial de auditoría de ticket | Sí (Supervisor) |
| GET | /api/admin/audit/events | RF-008 | Consultar eventos de auditoría | Sí (Supervisor) |

**Total de Endpoints:** 13 endpoints HTTP + 1 WebSocket

---

## 6. Modelo de Datos Consolidado

### 6.1 Entidades Principales

**Entidad: Ticket**
- codigoReferencia (UUID, PK)
- numero (String)
- nationalId (String)
- telefono (String, nullable)
- branchOffice (String)
- queueType (Enum)
- status (Enum)
- positionInQueue (Integer)
- estimatedWaitMinutes (Integer)
- createdAt (Timestamp)
- assignedAdvisor (FK a Advisor, nullable)
- assignedModuleNumber (Integer, nullable)
- completedAt (Timestamp, nullable)

**Entidad: Advisor**
- id (UUID, PK)
- name (String)
- email (String)
- status (Enum)
- moduleNumber (Integer 1-5)
- queueTypes (Array)
- assignedTicketsCount (Integer)
- currentTicketId (FK a Ticket, nullable)

**Entidad: Mensaje**
- id (BIGSERIAL, PK)
- ticketId (FK a Ticket)
- plantilla (String)
- estadoEnvio (Enum)
- fechaProgramada (Timestamp)
- fechaEnvio (Timestamp, nullable)
- telegramMessageId (String, nullable)
- intentos (Integer)

**Entidad: AuditEvent**
- id (BIGSERIAL, PK)
- eventType (String)
- entityType (String)
- entityId (String)
- actor (String)
- timestamp (Timestamp)
- beforeState (JSONB, nullable)
- afterState (JSONB)
- metadata (JSONB, nullable)

### 6.2 Enumeraciones Consolidadas

**QueueType:** CAJA, PERSONAL_BANKER, EMPRESAS, GERENCIA

**TicketStatus:** EN_ESPERA, PROXIMO, ATENDIENDO, COMPLETADO, CANCELADO, NO_ATENDIDO

**AdvisorStatus:** AVAILABLE, BUSY, OFFLINE

**MessageTemplate:** totem_ticket_creado, totem_proximo_turno, totem_es_tu_turno

**EstadoEnvio:** PENDIENTE, ENVIADO, FALLIDO

---

## 7. Casos de Uso Principales

### CU-001: Emisión de Ticket Digital

**Actor:** Cliente  
**Flujo Principal:**
1. Cliente ingresa RUT/ID en terminal
2. Sistema valida identificación
3. Cliente selecciona tipo de atención (CAJA, PERSONAL_BANKER, EMPRESAS, GERENCIA)
4. Sistema genera ticket con número único (RF-001)
5. Sistema calcula posición en cola y tiempo estimado (RF-003)
6. Sistema muestra confirmación en pantalla
7. Sistema programa 3 mensajes de Telegram (RF-002)
8. Sistema envía Mensaje 1 de confirmación inmediata (RF-002)
9. Sistema registra evento de auditoría TICKET_CREADO (RF-008)

**Flujo Alternativo 1:** Cliente ya tiene ticket activo → Sistema rechaza con HTTP 409

**Postcondición:** Ticket creado con estado EN_ESPERA

---

### CU-002: Atención de Cliente por Asesor

**Actor:** Sistema (automatizado)  
**Flujo Principal:**
1. Asesor completa atención de ticket anterior
2. Sistema actualiza estado de asesor a AVAILABLE (RF-004)
3. Sistema busca siguiente ticket según prioridad de colas (RF-004)
4. Sistema aplica orden FIFO dentro de cola (RF-004)
5. Sistema selecciona asesor con menor assignedTicketsCount (RF-004)
6. Sistema asigna ticket al asesor (RF-004)
7. Sistema actualiza estado de ticket a ATENDIENDO
8. Sistema envía Mensaje 3 al cliente vía Telegram (RF-002)
9. Sistema notifica al asesor en su terminal
10. Sistema actualiza dashboard en tiempo real (RF-007)
11. Sistema registra evento de auditoría TICKET_ASIGNADO (RF-008)

**Flujo Alternativo 1:** No hay asesores disponibles → Ticket permanece EN_ESPERA

**Postcondición:** Ticket asignado y cliente notificado

---

### CU-003: Supervisión Operacional

**Actor:** Supervisor  
**Flujo Principal:**
1. Supervisor accede al dashboard (RF-007)
2. Sistema muestra resumen de tickets por estado
3. Sistema muestra estado de las 4 colas (RF-005)
4. Sistema muestra estado de asesores (AVAILABLE, BUSY, OFFLINE)
5. Sistema actualiza métricas cada 5 segundos vía WebSocket (RF-007)
6. Sistema genera alerta si cola ≥ 15 tickets EN_ESPERA (RF-007)
7. Supervisor puede cambiar estado de asesor manualmente (RF-004)
8. Sistema registra evento de auditoría ASESOR_ESTADO_CAMBIADO (RF-008)

**Postcondición:** Supervisor tiene visibilidad completa de operación

---

## 8. Validaciones y Reglas de Formato

### 8.1 Validaciones de Entrada

| Campo | Validación | Formato | Ejemplo |
|-------|------------|---------|---------|
| nationalId | Obligatorio, formato RUT chileno | XX.XXX.XXX-X | 12.345.678-9 |
| telefono | Opcional, formato internacional | +56XXXXXXXXX | +56912345678 |
| queueType | Obligatorio, valor de enum | CAJA, PERSONAL_BANKER, EMPRESAS, GERENCIA | CAJA |
| branchOffice | Obligatorio, string no vacío | Texto libre | Sucursal Centro |

### 8.2 Reglas de Formato de Respuestas

**Timestamps:** ISO 8601 con zona horaria UTC  
Ejemplo: `2025-12-15T10:30:00.123Z`

**UUIDs:** Formato estándar UUID v4  
Ejemplo: `a1b2c3d4-e5f6-7g8h-9i0j-k1l2m3n4o5p6`

**Números de Ticket:** [Prefijo][Número 01-99]  
Ejemplos: `C01`, `P15`, `E03`, `G02`

---

## 9. Checklist de Validación del Documento

### 9.1 Completitud

- [x] 8 Requerimientos Funcionales documentados (RF-001 a RF-008)
- [x] 56 Escenarios Gherkin totales (7 por RF)
- [x] 13 Reglas de Negocio numeradas (RN-001 a RN-013)
- [x] 13 Endpoints HTTP mapeados
- [x] 1 WebSocket documentado
- [x] 4 Entidades definidas (Ticket, Advisor, Mensaje, AuditEvent)
- [x] 5 Enumeraciones especificadas
- [x] 3 Casos de Uso principales documentados
- [x] Matriz de trazabilidad RF → Beneficio → Endpoints
- [x] Matriz de dependencias entre RFs

### 9.2 Claridad

- [x] Formato Gherkin correcto (Given/When/Then/And)
- [x] Ejemplos JSON en respuestas HTTP
- [x] Sin ambigüedades en descripciones
- [x] Algoritmos documentados con pseudocódigo
- [x] Plantillas de mensajes con texto completo

### 9.3 Trazabilidad

- [x] Cada RF vinculado a beneficio de negocio
- [x] Cada RF vinculado a endpoints HTTP
- [x] Reglas de negocio aplicadas en RFs correspondientes
- [x] Dependencias entre RFs identificadas

### 9.4 Restricciones Cumplidas

- [x] NO se mencionan tecnologías de implementación (Java, Spring Boot, PostgreSQL, Docker)
- [x] NO se incluye arquitectura de software
- [x] NO se incluye código fuente
- [x] Enfoque en QUÉ hace el sistema, no CÓMO lo implementa

---

## 10. Glosario

| Término | Definición |
|---------|------------|
| Ticket | Turno digital asignado a un cliente para ser atendido en sucursal |
| Cola | Fila virtual de tickets esperando atención, organizada por tipo de servicio |
| Asesor | Ejecutivo bancario que atiende clientes en módulos de atención |
| Módulo | Estación de trabajo de un asesor, numerados del 1 al 5 |
| Chat ID | Identificador único de usuario en Telegram para envío de mensajes |
| UUID | Identificador único universal (Universally Unique Identifier) |
| FIFO | First In, First Out - Primero en entrar, primero en salir |
| Backoff Exponencial | Estrategia de reintentos con tiempos crecientes (30s, 60s, 120s) |
| WebSocket | Protocolo de comunicación bidireccional para actualizaciones en tiempo real |
| Dashboard | Panel de control visual para supervisión operacional |
| Auditoría | Registro inmutable de eventos del sistema para trazabilidad |
| RUT | Rol Único Tributario, identificación nacional en Chile |

---

## 11. Resumen Ejecutivo

### Estadísticas del Documento

- **Requerimientos Funcionales:** 8
- **Escenarios Gherkin:** 56
- **Reglas de Negocio:** 13
- **Endpoints HTTP:** 13
- **WebSocket:** 1
- **Entidades:** 4
- **Enumeraciones:** 5
- **Casos de Uso:** 3

### Cobertura de Beneficios de Negocio

| Beneficio | RFs que lo Soportan |
|-----------|---------------------|
| Mejora de NPS de 45 a 65 puntos | RF-001, RF-002, RF-003, RF-006 |
| Reducción de abandonos de 15% a 5% | RF-002, RF-003 |
| Incremento de 20% en tickets atendidos | RF-004, RF-005, RF-007 |
| Trazabilidad completa | RF-008 |

### Próximos Pasos

1. **Revisión por Stakeholders:** Validar requerimientos con áreas de negocio
2. **Diseño de Arquitectura:** Definir arquitectura técnica basada en estos RFs
3. **Estimación de Esfuerzo:** Calcular story points por RF
4. **Planificación de Sprints:** Priorizar RFs para desarrollo iterativo

---

**Fin del Documento de Requerimientos Funcionales**

**Versión:** 1.0  
**Fecha:** Diciembre 2025  
**Estado:** Completo y Listo para Revisión  
**Preparado por:** Analista de Negocio Senior

