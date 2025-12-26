# E2E Integration Tests - Gherkin Scenarios

## Feature: Ticket Creation (TicketCreationIT)

### P0 - Critical Scenarios
- **Scenario**: Crear ticket válido con teléfono
  - **Given**: Request con datos válidos y teléfono
  - **When**: POST /api/tickets
  - **Then**: 201 Created + datos correctos en DB + 3 mensajes programados

- **Scenario**: Crear ticket sin teléfono
  - **Given**: Request válido sin teléfono
  - **When**: POST /api/tickets
  - **Then**: 201 Created + sin mensajes programados

- **Scenario**: Obtener ticket por código válido
  - **Given**: Ticket existente
  - **When**: GET /api/tickets/{codigo}
  - **Then**: 200 OK + datos del ticket

### P1 - Important Scenarios
- **Scenario**: Crear ticket con datos inválidos
  - **Given**: Request con campos inválidos
  - **When**: POST /api/tickets
  - **Then**: 400 Bad Request + mensaje de validación

- **Scenario**: Crear segundo ticket para mismo cliente
  - **Given**: Cliente con ticket activo
  - **When**: POST /api/tickets con mismo nationalId
  - **Then**: 409 Conflict + mensaje de ticket activo

- **Scenario**: Obtener ticket con código inexistente
  - **Given**: UUID inexistente
  - **When**: GET /api/tickets/{codigo}
  - **Then**: 404 Not Found

---

## Feature: Ticket Processing (TicketProcessingIT)

### P0 - Critical Scenarios
- **Scenario**: Procesar ticket GERENCIA antes que CAJA
  - **Given**: Tickets CAJA y GERENCIA creados
  - **When**: Sistema procesa automáticamente
  - **Then**: Respeta prioridades RN-002

- **Scenario**: Consultar posición en cola
  - **Given**: Ticket creado
  - **When**: GET /api/tickets/{numero}/position
  - **Then**: 200 OK + posición y tiempo estimado

- **Scenario**: Health check
  - **Given**: Sistema funcionando
  - **When**: GET /api/tickets/health
  - **Then**: 200 OK + mensaje confirmación

### P1 - Important Scenarios
- **Scenario**: Consultar posición de ticket inexistente
  - **Given**: Número inexistente
  - **When**: GET /api/tickets/{numero}/position
  - **Then**: 404 Not Found

- **Scenario**: Crear múltiples tickets secuenciales
  - **Given**: Múltiples requests para misma cola
  - **When**: POST /api/tickets
  - **Then**: Números secuenciales (C01, C02, C03)

- **Scenario**: Crear ticket con teléfono inválido
  - **Given**: Request con formato teléfono incorrecto
  - **When**: POST /api/tickets
  - **Then**: 400 Bad Request

---

## Feature: Admin Dashboard (AdminDashboardIT)

### P0 - Critical Scenarios
- **Scenario**: Obtener dashboard completo
  - **Given**: Sistema con asesores
  - **When**: GET /api/admin/dashboard
  - **Then**: 200 OK + métricas correctas

- **Scenario**: Listar todos los asesores
  - **Given**: 5 asesores en sistema
  - **When**: GET /api/admin/advisors
  - **Then**: 200 OK + lista de 5 asesores

- **Scenario**: Obtener estadísticas de asesores
  - **Given**: Asesores con diferentes estados
  - **When**: GET /api/admin/advisors/stats
  - **Then**: 200 OK + contadores correctos

- **Scenario**: Obtener resumen ejecutivo
  - **Given**: Sistema funcionando
  - **When**: GET /api/admin/summary
  - **Then**: 200 OK + resumen con timestamp

### P1 - Important Scenarios
- **Scenario**: Cambiar estado de asesor
  - **Given**: Asesor existente
  - **When**: PUT /api/admin/advisors/{id}/status
  - **Then**: 200 OK + estado actualizado en DB

- **Scenario**: Cambiar estado con ID inexistente
  - **Given**: ID inexistente
  - **When**: PUT /api/admin/advisors/{id}/status
  - **Then**: 500 Internal Server Error

- **Scenario**: Cambiar estado con valor inválido
  - **Given**: Status inválido
  - **When**: PUT /api/admin/advisors/{id}/status
  - **Then**: 500 Internal Server Error

- **Scenario**: Dashboard con tickets creados
  - **Given**: Tickets existentes
  - **When**: GET /api/admin/dashboard
  - **Then**: Métricas reflejan tickets

---

## Feature: Telegram Notifications (NotificationIT)

### P0 - Critical Scenarios
- **Scenario**: Crear ticket con teléfono programa mensajes
  - **Given**: Request con teléfono válido + Telegram API mock
  - **When**: POST /api/tickets
  - **Then**: 3 mensajes programados en DB

- **Scenario**: Telegram API exitosa actualiza estado
  - **Given**: Telegram API mock exitosa
  - **When**: POST /api/tickets
  - **Then**: WireMock verifica llamada

- **Scenario**: Crear ticket sin teléfono no llama API
  - **Given**: Request sin teléfono
  - **When**: POST /api/tickets
  - **Then**: 0 llamadas a Telegram API

### P1 - Important Scenarios
- **Scenario**: Telegram API falla maneja error gracefully
  - **Given**: Telegram API mock con error 500
  - **When**: POST /api/tickets
  - **Then**: 201 Created + ticket se crea

- **Scenario**: Mensaje contiene información correcta
  - **Given**: Ticket creado
  - **When**: Mensaje enviado
  - **Then**: Contiene número de ticket

- **Scenario**: Telegram timeout es manejado
  - **Given**: API mock con delay 30s
  - **When**: POST /api/tickets
  - **Then**: Ticket se crea exitosamente

---

## Feature: Validation & Error Handling (ValidationIT)

### P1 - Important Scenarios
- **Scenario**: Request sin nationalId
  - **Given**: Request sin campo obligatorio
  - **When**: POST /api/tickets
  - **Then**: 400 Bad Request + mensaje validación

- **Scenario**: Request sin branchOffice
  - **Given**: Request sin sucursal
  - **When**: POST /api/tickets
  - **Then**: 400 Bad Request

- **Scenario**: Request sin queueType
  - **Given**: Request sin tipo de cola
  - **When**: POST /api/tickets
  - **Then**: 400 Bad Request

- **Scenario**: QueueType inválido
  - **Given**: Valor enum inexistente
  - **When**: POST /api/tickets
  - **Then**: 400 Bad Request

- **Scenario**: Teléfono formato inválido
  - **Given**: Teléfono sin +56
  - **When**: POST /api/tickets
  - **Then**: 400 Bad Request + mensaje formato

- **Scenario**: Campos vacíos
  - **Given**: nationalId o branchOffice vacíos
  - **When**: POST /api/tickets
  - **Then**: 400 Bad Request + mensaje obligatorio

- **Scenario**: Content-Type incorrecto
  - **Given**: application/x-www-form-urlencoded
  - **When**: POST /api/tickets
  - **Then**: 415 Unsupported Media Type

- **Scenario**: Método HTTP no soportado
  - **Given**: GET en endpoint POST
  - **When**: GET /api/tickets
  - **Then**: 405 Method Not Allowed

- **Scenario**: Endpoint inexistente
  - **Given**: URL inexistente
  - **When**: GET /api/tickets/inexistente
  - **Then**: 404 Not Found

- **Scenario**: JSON malformado
  - **Given**: JSON con sintaxis incorrecta
  - **When**: POST /api/tickets
  - **Then**: 400 Bad Request

- **Scenario**: Request vacío
  - **Given**: Body {}
  - **When**: POST /api/tickets
  - **Then**: 400 Bad Request

- **Scenario**: Campos adicionales ignorados
  - **Given**: Request con campos extra
  - **When**: POST /api/tickets
  - **Then**: 201 Created + campos extra ignorados

---

## Summary

**Total Scenarios**: 38
- **P0 (Critical)**: 12 scenarios
- **P1 (Important)**: 26 scenarios

**Coverage Matrix**:
- ✅ Happy Path: 12 scenarios
- ✅ Edge Cases: 14 scenarios  
- ✅ Error Handling: 12 scenarios

**Test Files**: 5
- TicketCreationIT: 6 tests
- TicketProcessingIT: 6 tests
- AdminDashboardIT: 8 tests
- NotificationIT: 6 tests
- ValidationIT: 12 tests