# Sistema Ticketero Digital

Sistema de gestión de tickets para atención en sucursales con notificaciones automáticas vía Telegram.

## 🚀 Características

- ✅ Creación de tickets digitales con códigos únicos
- ✅ Notificaciones automáticas vía Telegram (3 mensajes programados)
- ✅ Gestión de 4 tipos de cola con prioridades
- ✅ Asignación automática de tickets a asesores
- ✅ Dashboard administrativo en tiempo real
- ✅ API REST completa con validaciones
- ✅ Procesamiento asíncrono con schedulers

## 🛠️ Stack Tecnológico

- **Backend:** Java 21 + Spring Boot 3.2.11
- **Base de Datos:** PostgreSQL 16
- **Migraciones:** Flyway
- **Build:** Maven 3.9+
- **Contenedores:** Docker + Docker Compose

## 📋 Requisitos Previos

- Java 21+
- Docker y Docker Compose
- Maven 3.9+ (opcional, incluye wrapper)

## 🚀 Inicio Rápido

### 1. Clonar y configurar

```bash
git clone <repository-url>
cd ticketero
cp .env.example .env
# Editar .env con tu TELEGRAM_BOT_TOKEN
```

### 2. Levantar base de datos

```bash
docker-compose up -d postgres
```

### 3. Ejecutar aplicación

```bash
./mvnw spring-boot:run
```

### 4. Verificar funcionamiento

```bash
curl http://localhost:8080/actuator/health
```

## 📡 API Endpoints

### Endpoints Públicos

| Método | Endpoint | Descripción |
|--------|----------|-------------|
| POST | `/api/tickets` | Crear nuevo ticket |
| GET | `/api/tickets/{uuid}` | Obtener ticket por UUID |
| GET | `/api/tickets/{numero}/position` | Consultar posición en cola |
| GET | `/api/tickets/health` | Health check |

### Endpoints Administrativos

| Método | Endpoint | Descripción |
|--------|----------|-------------|
| GET | `/api/admin/dashboard` | Dashboard completo |
| GET | `/api/admin/advisors` | Lista de asesores |
| GET | `/api/admin/advisors/stats` | Estadísticas de asesores |
| PUT | `/api/admin/advisors/{id}/status` | Cambiar estado de asesor |
| GET | `/api/admin/summary` | Resumen ejecutivo |

## 📝 Ejemplos de Uso

### Crear Ticket

```bash
curl -X POST http://localhost:8080/api/tickets \
  -H "Content-Type: application/json" \
  -d '{
    "nationalId": "12345678-9",
    "telefono": "+56912345678",
    "branchOffice": "Sucursal Centro",
    "queueType": "PERSONAL_BANKER"
  }'
```

### Consultar Posición

```bash
curl http://localhost:8080/api/tickets/P01/position
```

### Dashboard Administrativo

```bash
curl http://localhost:8080/api/admin/dashboard
```

## 🔧 Configuración

### Variables de Entorno

```bash
# Base de datos
DATABASE_URL=jdbc:postgresql://localhost:5432/ticketero
DATABASE_USERNAME=dev
DATABASE_PASSWORD=dev123

# Telegram Bot
TELEGRAM_BOT_TOKEN=your_bot_token_here

# Perfil Spring
SPRING_PROFILES_ACTIVE=dev
```

### Tipos de Cola

| Cola | Prefijo | Tiempo Promedio | Prioridad |
|------|---------|-----------------|-----------|
| CAJA | C | 5 min | 1 (baja) |
| PERSONAL_BANKER | P | 15 min | 2 (media) |
| EMPRESAS | E | 20 min | 3 (media) |
| GERENCIA | G | 30 min | 4 (alta) |

## ⚙️ Schedulers Automáticos

- **MensajeScheduler:** Procesa mensajes Telegram cada 60s
- **QueueProcessorScheduler:** Asigna tickets cada 5s
- **Actualización de posiciones:** Cada 30s

## 🗄️ Base de Datos

### Migraciones Flyway

- `V1__create_ticket_table.sql` - Tabla principal de tickets
- `V2__create_mensaje_table.sql` - Mensajes programados
- `V3__create_advisor_table.sql` - Asesores y datos iniciales

### Datos Iniciales

5 asesores pre-configurados en módulos 1-5.

## 🧪 Testing

```bash
# Ejecutar tests
./mvnw test

# Compilar sin tests
./mvnw clean package -DskipTests

# Verificar estructura
./mvnw validate
```

## 🐳 Docker

### Solo PostgreSQL

```bash
docker-compose up -d postgres
```

### Aplicación completa

```bash
docker-compose up --build
```

### Logs

```bash
docker-compose logs -f api
```

## 📊 Monitoreo

### Actuator Endpoints

- `/actuator/health` - Estado de la aplicación
- `/actuator/info` - Información del sistema
- `/actuator/metrics` - Métricas de rendimiento

### Logs Importantes

```bash
# Logs de aplicación
tail -f logs/application.log

# Filtrar por componente
grep "TicketService" logs/application.log
grep "MensajeScheduler" logs/application.log
```

## 🔒 Reglas de Negocio Implementadas

- **RN-001:** Solo 1 ticket activo por cliente
- **RN-002:** Prioridad de colas (GERENCIA > EMPRESAS > PERSONAL_BANKER > CAJA)
- **RN-003:** Orden FIFO dentro de cada cola
- **RN-004:** Balanceo de carga entre asesores
- **RN-005:** Formato de número: [Prefijo][01-99]
- **RN-007:** 3 reintentos automáticos para mensajes
- **RN-008:** Backoff exponencial (30s, 60s, 120s)
- **RN-010:** Cálculo de tiempo estimado
- **RN-012:** Pre-aviso cuando posición ≤ 3

## 🚨 Troubleshooting

### Problemas Comunes

| Problema | Solución |
|----------|----------|
| Base de datos no conecta | `docker-compose up -d postgres` |
| Migraciones fallan | `docker-compose down -v && docker-compose up -d postgres` |
| Puerto 8080 ocupado | Cambiar puerto en `application.yml` |
| Telegram no funciona | Verificar `TELEGRAM_BOT_TOKEN` en `.env` |

### Comandos Útiles

```bash
# Reiniciar base de datos
docker-compose restart postgres

# Ver tablas
docker exec -it ticketero-db psql -U dev -d ticketero -c "\dt"

# Ver asesores
docker exec -it ticketero-db psql -U dev -d ticketero -c "SELECT * FROM advisor;"

# Ver migraciones
docker exec -it ticketero-db psql -U dev -d ticketero -c "SELECT * FROM flyway_schema_history;"
```

## 📈 Métricas de Rendimiento

- **Creación de ticket:** < 3 segundos
- **Notificación Telegram:** < 5 segundos
- **Asignación automática:** Cada 5 segundos
- **Actualización dashboard:** Tiempo real

## 🏗️ Arquitectura

```
┌─────────────────┐    ┌─────────────────┐    ┌─────────────────┐
│   Controllers   │───▶│    Services     │───▶│  Repositories   │
│  (REST API)     │    │ (Business Logic)│    │ (Data Access)   │
└─────────────────┘    └─────────────────┘    └─────────────────┘
         │                       │                       │
         ▼                       ▼                       ▼
┌─────────────────┐    ┌─────────────────┐    ┌─────────────────┐
│   Schedulers    │    │   Telegram API  │    │   PostgreSQL    │
│ (Async Tasks)   │    │  (Notifications)│    │   (Database)    │
└─────────────────┘    └─────────────────┘    └─────────────────┘
```

## 📚 Documentación Adicional

- [Requerimientos de Negocio](docs/REQUERIMIENTOS-NEGOCIO.md)
- [Requerimientos Funcionales](docs/REQUERIMIENTOS-FUNCIONALES.md)
- [Arquitectura Detallada](docs/ARQUITECTURA.md)
- [Plan de Implementación](docs/PLAN-IMPLEMENTACION.md)

## 👥 Contribución

1. Fork el proyecto
2. Crear feature branch (`git checkout -b feature/nueva-funcionalidad`)
3. Commit cambios (`git commit -am 'Agregar nueva funcionalidad'`)
4. Push al branch (`git push origin feature/nueva-funcionalidad`)
5. Crear Pull Request

## 📄 Licencia

Este proyecto está bajo la Licencia MIT - ver [LICENSE](LICENSE) para detalles.

## 📞 Soporte

Para soporte técnico:
- **Email:** soporte@ticketero.com
- **Issues:** GitHub Issues
- **Documentación:** [Wiki del proyecto]

---

**Versión:** 1.0.0  
**Última actualización:** Diciembre 2025  
**Estado:** Producción Ready ✅