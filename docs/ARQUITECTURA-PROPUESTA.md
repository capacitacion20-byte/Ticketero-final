# Propuesta de Arquitectura — Ticketero Digital

TL;DR
- Arquitectura recomendada para MVP: Monolito modular en Spring Boot 3.2 (Java 21) con módulos `api`, `core`, `persistence`, `worker` y `admin`.
- Mensajería: AWS SQS (Standard) para desacoplar envío de notificaciones y procesamiento asíncrono; usar FIFO sólo si se requiere orden estricto; configurar DLQ y políticas de retry (30s, 60s, 120s).
- Persistencia: PostgreSQL con migraciones gestionadas por Flyway.
- Frontend: páginas estáticas HTML + JavaScript (SPA ligera o multipage según equipo). Usar `fetch()` y SSE/WebSocket para dashboard en tiempo real.
- Deploy MVP: Docker + ECS Fargate (o App Runner), IaC con Terraform; LocalStack para desarrollo local.

---

## OpenAPI minimal (yaml)

```yaml
openapi: 3.0.3
info:
  title: Ticketero API
  version: 1.0.0
servers:
  - url: /
paths:
  /api/tickets:
    post:
      summary: Crear ticket
      requestBody:
        required: true
        content:
          application/json:
            schema:
              $ref: '#/components/schemas/CreateTicketRequest'
      responses:
        '201':
          description: Ticket creado
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/TicketStatusResponse'
  /api/tickets/{ticketNumber}:
    get:
      summary: Obtener estado de ticket
      parameters:
        - in: path
          name: ticketNumber
          schema:
            type: string
          required: true
      responses:
        '200':
          description: Estado del ticket
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/TicketStatusResponse'
  /api/executives/{id}/free:
    post:
      summary: Marcar ejecutivo libre y disparar asignación
      parameters:
        - in: path
          name: id
          schema:
            type: string
          required: true
      responses:
        '200':
          description: Asignación procesada
  /api/dashboard/summary:
    get:
      summary: Resumen de dashboard
      responses:
        '200':
          description: Métricas
components:
  schemas:
    CreateTicketRequest:
      type: object
      properties:
        rut:
          type: string
        queueType:
          type: string
          enum: [CAJA, PERSONAL_BANKER, EMPRESAS, GERENCIA]
      required: [rut, queueType]
    TicketStatusResponse:
      type: object
      properties:
        ticketNumber:
          type: string
        position:
          type: integer
        etaSeconds:
          type: integer
        status:
          type: string
        assignedExecutive:
          type: object
          properties:
            id:
              type: string
            name:
              type: string
``` 

---

## V1__init.sql (ruta sugerida: `src/main/resources/db/migration/V1__init.sql`)

```sql
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

CREATE TABLE executives (
  id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
  name TEXT NOT NULL,
  module TEXT,
  status TEXT,
  avg_service_seconds INT DEFAULT 0,
  created_at TIMESTAMP WITH TIME ZONE DEFAULT now()
);

CREATE TABLE tickets (
  id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
  ticket_number TEXT UNIQUE NOT NULL,
  rut_hash TEXT,
  queue_type TEXT NOT NULL,
  status TEXT NOT NULL,
  estimated_seconds INT,
  assigned_exec_id UUID REFERENCES executives(id),
  created_at TIMESTAMP WITH TIME ZONE DEFAULT now(),
  updated_at TIMESTAMP WITH TIME ZONE DEFAULT now()
);

CREATE INDEX idx_tickets_queue_status_created ON tickets (queue_type, status, created_at);

CREATE TABLE events (
  id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
  ticket_id UUID,
  event_type TEXT,
  payload JSONB,
  actor TEXT,
  created_at TIMESTAMP WITH TIME ZONE DEFAULT now()
);

CREATE TABLE message_records (
  id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
  ticket_id UUID,
  message_type TEXT,
  status TEXT,
  retries INT DEFAULT 0,
  last_error TEXT,
  created_at TIMESTAMP WITH TIME ZONE DEFAULT now()
);

CREATE INDEX idx_message_records_ticket ON message_records(ticket_id);
```

---

## GitHub Actions CI (`.github/workflows/ci.yml`)

```yaml
name: CI
on:
  push:
    branches: [ main ]
  pull_request:
    branches: [ main ]

jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - name: Checkout
        uses: actions/checkout@v4

      - name: Set up JDK 21
        uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: '21'

      - name: Cache Maven packages
        uses: actions/cache@v4
        with:
          path: ~/.m2/repository
          key: ${{ runner.os }}-m2-${{ hashFiles('**/pom.xml') }}
          restore-keys: |
            ${{ runner.os }}-m2-

      - name: Build and test
        run: mvn -B -DskipTests=false clean verify

      - name: Package
        run: mvn -B -DskipTests package

      - name: Build Docker image
        run: docker build -t ghcr.io/${{ github.repository_owner }}/ticketero:${{ github.sha }} .

      - name: Login to GitHub Container Registry
        uses: docker/login-action@v2
        with:
          registry: ghcr.io
          username: ${{ github.actor }}
          password: ${{ secrets.GITHUB_TOKEN }}

      - name: Push image
        run: docker push ghcr.io/${{ github.repository_owner }}/ticketero:${{ github.sha }}
```

---

## Notas de implementación rápida
- Colocar `V1__init.sql` en `src/main/resources/db/migration/` y configurar Flyway (`spring.flyway.locations=classpath:db/migration`).
- Añadir configuración AWS/SQS en `application.yml` con variables de entorno (`AWS_REGION`, `SQS_TICKET_QUEUE_URL`, etc.).
- Para desarrollo local, usar LocalStack; para tests automáticos usar Testcontainers o LocalStack en la pipeline de integración.

---

Si quieres, creo ahora los archivos físicamente en el repo: `src/main/resources/db/migration/V1__init.sql` y `.github/workflows/ci.yml`. También puedo ajustar el OpenAPI y generar `docs/openapi.yaml` por separado.
