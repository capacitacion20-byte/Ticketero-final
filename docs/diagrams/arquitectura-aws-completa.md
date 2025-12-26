# 🏗️ Diagrama de Arquitectura AWS - Sistema Ticketero Digital

## 📋 Resumen Ejecutivo
**Arquitectura:** Monolito Modular en AWS ECS Fargate  
**Base de Datos:** PostgreSQL RDS Multi-AZ  
**Mensajería:** AWS SQS Standard + DLQ  
**Frontend:** CloudFront + S3 para assets estáticos  
**Monitoreo:** CloudWatch integrado  

---

## 🎯 Diagrama de Arquitectura Principal

```
┌─────────────────────────────────────────────────────────────────────────────────────────────────────────┐
│                                    ☁️  AWS CLOUD ENVIRONMENT                                             │
├─────────────────────────────────────────────────────────────────────────────────────────────────────────┤
│                                                                                                         │
│   👤 CLIENTE                    🌐 INTERNET                   ⚖️  APPLICATION                          │
│   Terminal                          │                         LOAD BALANCER                           │
│   Sucursal          ────────────────┼────────────────────►         │                                  │
│                                     │                              │                                  │
│                                     │                              ▼                                  │
│   👨💼 SUPERVISOR                    │                         ┌─────────────────┐                     │
│   Dashboard         ────────────────┼────────────────────►    │  ☕ SPRING BOOT  │                     │
│                                     │                         │   TICKETERO APP  │                     │
│                                     │                         │                 │                     │
│                                     │                         │  🐳 ECS FARGATE  │                     │
│                                     │                         │   JAVA 21       │                     │
│                                     │                         └─────────────────┘                     │
│                                     │                              │                                  │
│                                     │                              │                                  │
│                                     │                              ▼                                  │
│                                     │                         ┌─────────────────┐                     │
│                                     │                         │ 🗄️  POSTGRESQL   │                     │
│                                     │                         │     RDS          │                     │
│                                     │                         │  (Multi-AZ)      │                     │
│                                     │                         └─────────────────┘                     │
│                                     │                              │                                  │
│                                     │                              │                                  │
│   🚀 CLOUDFRONT                     │                              ▼                                  │
│   CDN               ◄───────────────┘                         ┌─────────────────┐                     │
│        │                                                      │ 📬 SQS STANDARD  │                     │
│        ▼                                                      │  NOTIFICACIONES  │                     │
│   🪣 S3 BUCKET                                                │                 │                     │
│   Frontend Assets                                             └─────────────────┘                     │
│                                                                    │                                  │
│                                                                    │                                  │
│                                                                    ▼                                  │
│                                                               ┌─────────────────┐                     │
│                                                               │ 💀 SQS DLQ       │                     │
│                                                               │  FALLOS          │                     │
│                                                               └─────────────────┘                     │
│                                                                                                         │
│   📈 CLOUDWATCH                                                                                        │
│   Logs & Métricas  ◄─────────────────────────────────────────────────────────────────────────────────┘ │
│                                                                                                         │
└─────────────────────────────────────────────────────────────────────────────────────────────────────────┘
                                              │
                                              ▼
                                    🌐 TELEGRAM BOT API
                                      (Sistema Externo)
```

---

## 🔄 Flujo de Datos Detallado

### **1. Creación de Ticket**
```
Cliente Terminal → ALB → Spring Boot App → PostgreSQL RDS
                                    │
                                    ▼
                              SQS Notifications → Telegram API
```

### **2. Dashboard Supervisor**
```
Supervisor Browser → CloudFront CDN → S3 Static Assets
                           │
                           ▼
                    WebSocket Connection → Spring Boot App
```

### **3. Procesamiento Asíncrono**
```
Spring Boot → SQS Standard Queue → Background Worker → Telegram API
                    │
                    ▼ (en caso de fallo)
                SQS Dead Letter Queue → Manual Review
```

---

## 📊 Especificaciones Técnicas por Componente

| 🏷️ Componente | 🎯 Propósito | ⚙️ Configuración | 📈 Escalabilidad |
|---------------|-------------|------------------|------------------|
| **ECS Fargate** | Contenedor de aplicación | CPU: 1 vCPU, RAM: 2GB | Auto-scaling 1-10 instancias |
| **ALB** | Balanceador de carga | Health checks cada 30s | Multi-AZ, SSL/TLS |
| **RDS PostgreSQL** | Base de datos principal | db.t3.medium, Multi-AZ | Read replicas disponibles |
| **SQS Standard** | Cola de notificaciones | Visibility: 30s, Retention: 14 días | Throughput ilimitado |
| **SQS DLQ** | Mensajes fallidos | Max retries: 3, Retention: 14 días | Manual processing |
| **CloudFront** | CDN para frontend | Cache TTL: 1 hora, GZIP enabled | Global edge locations |
| **S3** | Assets estáticos | Versionado, Lifecycle policies | Almacenamiento ilimitado |
| **CloudWatch** | Monitoreo y logs | Retención: 30 días, Alertas | Métricas personalizadas |

---

## 🚀 Características de la Arquitectura

### ✅ **Ventajas del Diseño**
- **Simplicidad Operacional**: Un solo servicio para desplegar y monitorear
- **Escalabilidad Automática**: ECS Fargate escala según demanda
- **Alta Disponibilidad**: Multi-AZ en RDS y ALB
- **Procesamiento Asíncrono**: SQS desacopla notificaciones
- **Monitoreo Integrado**: CloudWatch para observabilidad completa

### 🎯 **Patrones Implementados**
- **Monolito Modular**: Separación lógica sin complejidad de microservicios
- **Event-Driven**: SQS para eventos de notificación
- **Circuit Breaker**: Resilience4j para llamadas a Telegram API
- **Health Checks**: ALB verifica salud de instancias
- **Graceful Degradation**: DLQ para mensajes fallidos

### 📏 **Límites y Capacidades**
- **Throughput**: 25,000+ tickets/día
- **Latencia**: < 3 segundos para creación de ticket
- **Disponibilidad**: 99.9% SLA
- **Escalabilidad**: 1-10 instancias automáticas
- **Retención**: Logs 30 días, Mensajes 14 días

---

## 🔒 Seguridad y Compliance

### **Encriptación**
- ✅ **En Tránsito**: TLS 1.2+ para todas las comunicaciones
- ✅ **En Reposo**: KMS para RDS y S3
- ✅ **Aplicación**: Hashing de RUT con salt

### **Acceso y Autenticación**
- ✅ **IAM Roles**: Principio de menor privilegio
- ✅ **VPC**: Subnets privadas para RDS
- ✅ **Security Groups**: Tráfico restringido por puerto/protocolo
- ✅ **CloudTrail**: Auditoría de todas las acciones AWS

### **Compliance Financiero**
- ✅ **Datos Personales**: Hashing de RUT, no almacenamiento de teléfonos
- ✅ **Auditoría**: Logs completos de eventos de negocio
- ✅ **Backup**: RDS automated backups, point-in-time recovery
- ✅ **Disaster Recovery**: Multi-AZ deployment

---

## 💰 Estimación de Costos (Mensual)

| Servicio | Configuración | Costo Estimado USD |
|----------|---------------|-------------------|
| ECS Fargate | 2 vCPU, 4GB RAM, 24/7 | $60 |
| RDS PostgreSQL | db.t3.medium, Multi-AZ | $120 |
| ALB | Standard, Multi-AZ | $25 |
| SQS | 1M requests/month | $1 |
| CloudFront | 100GB transfer | $10 |
| S3 | 10GB storage | $1 |
| CloudWatch | Standard metrics | $15 |
| **TOTAL ESTIMADO** | | **~$232/mes** |

*Nota: Costos pueden variar según región AWS y uso real*

---

## 📋 Checklist de Implementación

### **Fase 1: Infraestructura Base**
- [ ] Crear VPC con subnets públicas/privadas
- [ ] Configurar RDS PostgreSQL Multi-AZ
- [ ] Setup ECS Cluster con Fargate
- [ ] Configurar ALB con SSL certificate

### **Fase 2: Aplicación Core**
- [ ] Deploy Spring Boot app en ECS
- [ ] Configurar SQS queues (Standard + DLQ)
- [ ] Implementar health checks
- [ ] Setup CloudWatch logging

### **Fase 3: Frontend y Monitoreo**
- [ ] Deploy assets a S3
- [ ] Configurar CloudFront distribution
- [ ] Setup CloudWatch dashboards
- [ ] Configurar alertas críticas

### **Fase 4: Integración Externa**
- [ ] Configurar Telegram Bot API
- [ ] Implementar circuit breakers
- [ ] Testing end-to-end
- [ ] Documentación operacional

---

**📅 Creado:** Diciembre 2024  
**👨‍💻 Arquitecto:** Senior Java Developer  
**🏷️ Versión:** 1.0  
**📊 Estado:** Propuesta Aprobada