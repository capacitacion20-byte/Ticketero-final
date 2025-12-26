# Diagrama de Arquitectura AWS - Sistema Ticketero Digital

```
┌─────────────────────────────────────────────────────────────────────────────────────────────────────────────┐
│                                           ☁️  AWS CLOUD                                                      │
├─────────────────────────────────────────────────────────────────────────────────────────────────────────────┤
│                                                                                                             │
│  👤 Cliente          🌐 Internet          ⚖️  ALB                 ☕ ECS Fargate              💾 RDS         │
│  Sucursal      ────────────────────►   Load Balancer    ────────►  Spring Boot 3.2   ────────►  PostgreSQL  │
│                                           (HTTPS)                   Ticketero App              (Tickets,     │
│                                              │                      Java 21                     Executives,   │
│                                              │                         │                        Events)       │
│                                              │                         │                                      │
│  👨💼 Supervisor     🚀 CloudFront          │                         │                                      │
│  Dashboard     ────────────────────►      CDN          ────────────────┼────────────────────────────────────┐ │
│                      (Dashboard)           │                         │                                    │ │
│                                            │                         │                                    │ │
│                      🪣 S3                 │                         ▼                                    │ │
│                   Frontend Assets ◄────────┘                   📬 SQS Standard                           │ │
│                                                                 Notificaciones                           │ │
│                                                                      │                                    │ │
│                                                                      │                                    │ │
│                                                                      ▼                                    │ │
│  🌐 Telegram                                                   💀 SQS DLQ                                │ │
│  Bot API        ◄──────────────────────────────────────────── Mensajes Fallidos                        │ │
│  (Notificaciones)                                                                                        │ │
│                                                                                                          │ │
│                                                                📈 CloudWatch                            │ │
│                                                              Logs & Métricas      ◄────────────────────┘ │
│                                                                                                             │
└─────────────────────────────────────────────────────────────────────────────────────────────────────────────┘
```

## Flujo de Datos Detallado

### 1. Creación de Ticket
```
Cliente → ALB → Spring Boot → PostgreSQL
                    │
                    ▼
                SQS Queue → Telegram API
```

### 2. Dashboard en Tiempo Real
```
Supervisor → CloudFront → S3 (Assets)
                │
                ▼
            WebSocket → Spring Boot → PostgreSQL
```

### 3. Procesamiento Asíncrono
```
Spring Boot → SQS Standard → Worker Thread → Telegram API
                │
                ▼ (si falla)
            SQS DLQ → Manual Review
```

## Componentes AWS Utilizados

| Servicio | Propósito | Configuración |
|----------|-----------|---------------|
| **ECS Fargate** | Contenedores serverless | Auto-scaling, Multi-AZ |
| **Application Load Balancer** | Distribución de carga | Health checks, SSL/TLS |
| **RDS PostgreSQL** | Base de datos principal | Multi-AZ, Backups automáticos |
| **SQS Standard** | Cola de mensajes | Visibility timeout: 30s |
| **SQS DLQ** | Mensajes fallidos | Max retries: 3 |
| **CloudFront** | CDN para frontend | Cache TTL: 1 hora |
| **S3** | Assets estáticos | Versionado habilitado |
| **CloudWatch** | Monitoreo y logs | Retención: 30 días |

## Características de Escalabilidad

- **Horizontal**: ECS Fargate auto-scaling basado en CPU/memoria
- **Vertical**: RDS puede escalar compute y storage independientemente
- **Asíncrona**: SQS permite procesar miles de notificaciones/minuto
- **Global**: CloudFront reduce latencia para usuarios distribuidos

## Seguridad y Compliance

- **Encriptación**: En tránsito (TLS) y en reposo (KMS)
- **Acceso**: IAM roles con principio de menor privilegio
- **Red**: VPC con subnets privadas para RDS
- **Auditoría**: CloudTrail para todas las acciones AWS