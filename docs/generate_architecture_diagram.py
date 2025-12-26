#!/usr/bin/env python3
"""
Generador de Diagrama de Arquitectura AWS - Sistema Ticketero Digital
Basado en la propuesta de arquitectura con monolito modular y servicios AWS
"""

from diagrams import Diagram, Cluster, Edge
from diagrams.aws.compute import ECS, Fargate
from diagrams.aws.database import RDS
from diagrams.aws.integration import SQS
from diagrams.aws.network import ALB, CloudFront
from diagrams.aws.storage import S3
from diagrams.aws.management import Cloudwatch
from diagrams.onprem.client import Users
from diagrams.onprem.network import Internet

# Configuración del diagrama
graph_attr = {
    "fontsize": "16",
    "bgcolor": "white",
    "rankdir": "LR",  # Izquierda a derecha
    "splines": "ortho",  # Líneas ortogonales
    "nodesep": "1.0",
    "ranksep": "2.0"
}

with Diagram(
    "Sistema Ticketero Digital - Arquitectura AWS",
    filename="/Users/mrodriguez/Documents/CAPACITACION/docs/diagrama-arquitectura",
    show=False,
    direction="LR",
    graph_attr=graph_attr
):
    
    # Usuarios y entrada
    users = Users("Clientes\nSucursal")
    supervisor = Users("Supervisor\nDashboard")
    telegram = Internet("Telegram\nBot API")
    
    with Cluster("AWS Cloud"):
        
        # Frontend y Load Balancer
        with Cluster("Capa de Presentación"):
            alb = ALB("Application\nLoad Balancer")
            cloudfront = CloudFront("CloudFront\n(Estáticos)")
            s3_static = S3("S3\nFrontend Assets")
        
        # Aplicación principal
        with Cluster("Capa de Aplicación"):
            with Cluster("ECS Fargate"):
                app = ECS("Spring Boot 3.2\nTicketero App")
                fargate = Fargate("Fargate\nContainer Runtime")
        
        # Mensajería asíncrona
        with Cluster("Mensajería"):
            sqs_notifications = SQS("SQS Standard\nNotificaciones")
            sqs_dlq = SQS("SQS DLQ\nFallos")
        
        # Persistencia
        with Cluster("Capa de Datos"):
            rds = RDS("PostgreSQL\nRDS")
        
        # Monitoreo
        with Cluster("Observabilidad"):
            cloudwatch = Cloudwatch("CloudWatch\nLogs & Métricas")
    
    # Flujos principales (izquierda a derecha)
    users >> Edge(label="1. Crear Ticket") >> alb
    supervisor >> Edge(label="Dashboard") >> cloudfront
    
    alb >> Edge(label="HTTP/REST") >> app
    cloudfront >> s3_static
    
    app >> Edge(label="2. Persistir") >> rds
    app >> Edge(label="3. Encolar Mensaje") >> sqs_notifications
    app >> Edge(label="4. Notificar") >> telegram
    
    sqs_notifications >> Edge(label="Retry Failed") >> sqs_dlq
    
    # Monitoreo
    app >> Edge(label="Logs/Métricas") >> cloudwatch
    fargate >> Edge(label="Container Logs") >> cloudwatch
    
    # Conexiones de infraestructura
    app - fargate
    
print("✅ Diagrama generado: /Users/mrodriguez/Documents/CAPACITACION/docs/diagrama-arquitectura.png")