```mermaid
graph LR
    %% Usuarios y sistemas externos
    U1[👤 Cliente<br/>Sucursal] 
    U2[👨‍💼 Supervisor<br/>Dashboard]
    EXT[🌐 Telegram<br/>Bot API]
    
    %% AWS Cloud boundary
    subgraph AWS["☁️ AWS Cloud"]
        
        %% Capa de Presentación
        subgraph FRONT["🌐 Capa de Presentación"]
            ALB[⚖️ Application<br/>Load Balancer]
            CF[🚀 CloudFront<br/>CDN]
            S3[🪣 S3<br/>Frontend Assets]
        end
        
        %% Capa de Aplicación
        subgraph APP["⚙️ Capa de Aplicación"]
            subgraph FARGATE["🐳 ECS Fargate"]
                SPRING[☕ Spring Boot 3.2<br/>Ticketero App<br/>Java 21]
            end
        end
        
        %% Mensajería
        subgraph MSG["📨 Mensajería Asíncrona"]
            SQS1[📬 SQS Standard<br/>Notificaciones]
            SQS2[💀 SQS DLQ<br/>Mensajes Fallidos]
        end
        
        %% Persistencia
        subgraph DATA["💾 Almacenamiento de Datos"]
            RDS[🗄️ PostgreSQL<br/>RDS]
        end
        
        %% Observabilidad
        subgraph OBS["📊 Observabilidad"]
            CW[📈 CloudWatch<br/>Logs & Métricas]
        end
    end
    
    %% Flujos principales (izquierda a derecha)
    U1 -->|1. Crear Ticket<br/>HTTP/REST| ALB
    U2 -->|Dashboard<br/>HTTPS| CF
    
    ALB -->|Balanceo<br/>de Carga| SPRING
    CF -->|Servir<br/>Estáticos| S3
    
    SPRING -->|2. Persistir<br/>Ticket| RDS
    SPRING -->|3. Encolar<br/>Mensaje| SQS1
    SPRING -->|4. Notificar<br/>Cliente| EXT
    
    SQS1 -->|Retry<br/>Fallidos| SQS2
    
    %% Monitoreo
    SPRING -->|Logs &<br/>Métricas| CW
    FARGATE -->|Container<br/>Logs| CW
    
    %% Estilos
    classDef awsService fill:#FF9900,stroke:#232F3E,stroke-width:2px,color:#fff
    classDef userService fill:#4CAF50,stroke:#2E7D32,stroke-width:2px,color:#fff
    classDef externalService fill:#2196F3,stroke:#1565C0,stroke-width:2px,color:#fff
    classDef dataService fill:#9C27B0,stroke:#6A1B9A,stroke-width:2px,color:#fff
    
    class ALB,CF,S3,SPRING,SQS1,SQS2,RDS,CW awsService
    class U1,U2 userService
    class EXT externalService
```

## Descripción de la Arquitectura

### **Flujo Principal del Sistema Ticketero**

1. **Cliente** → Crea ticket en terminal de sucursal
2. **ALB** → Distribuye carga entre instancias de la aplicación
3. **Spring Boot App** → Procesa lógica de negocio (monolito modular)
4. **PostgreSQL RDS** → Persiste tickets, colas y ejecutivos
5. **SQS** → Encola notificaciones para procesamiento asíncrono
6. **Telegram API** → Envía notificaciones a clientes

### **Componentes Clave**

- **ECS Fargate**: Contenedores serverless para la aplicación Java
- **RDS PostgreSQL**: Base de datos relacional con alta disponibilidad
- **SQS Standard**: Cola de mensajes para notificaciones asíncronas
- **CloudFront + S3**: CDN para dashboard del supervisor
- **CloudWatch**: Monitoreo y logs centralizados

### **Características de Diseño**

- ✅ **Monolito Modular**: Una aplicación, múltiples módulos internos
- ✅ **Escalabilidad Horizontal**: Auto-scaling con ECS Fargate
- ✅ **Mensajería Asíncrona**: SQS para desacoplar notificaciones
- ✅ **Alta Disponibilidad**: Multi-AZ con RDS y ALB
- ✅ **Observabilidad**: CloudWatch para métricas y logs