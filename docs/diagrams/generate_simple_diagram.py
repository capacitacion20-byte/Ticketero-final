#!/usr/bin/env python3
"""
Generador de Diagrama de Arquitectura AWS - Sistema Ticketero Digital
Versión simplificada usando matplotlib para evitar dependencias complejas
"""

import matplotlib.pyplot as plt
import matplotlib.patches as patches
from matplotlib.patches import FancyBboxPatch, ConnectionPatch
import numpy as np

# Configurar el diagrama
fig, ax = plt.subplots(1, 1, figsize=(16, 10))
ax.set_xlim(0, 16)
ax.set_ylim(0, 10)
ax.axis('off')

# Colores AWS
aws_orange = '#FF9900'
aws_blue = '#232F3E'
user_green = '#4CAF50'
external_blue = '#2196F3'

# Título
ax.text(8, 9.5, 'Sistema Ticketero Digital - Arquitectura AWS', 
        fontsize=18, fontweight='bold', ha='center')

# Usuarios (izquierda)
user_box = FancyBboxPatch((0.5, 7), 2, 1.5, 
                         boxstyle="round,pad=0.1", 
                         facecolor=user_green, 
                         edgecolor='black', linewidth=2)
ax.add_patch(user_box)
ax.text(1.5, 7.75, '👤 Cliente\nSucursal', ha='center', va='center', fontsize=10, fontweight='bold')

supervisor_box = FancyBboxPatch((0.5, 5), 2, 1.5, 
                               boxstyle="round,pad=0.1", 
                               facecolor=user_green, 
                               edgecolor='black', linewidth=2)
ax.add_patch(supervisor_box)
ax.text(1.5, 5.75, '👨💼 Supervisor\nDashboard', ha='center', va='center', fontsize=10, fontweight='bold')

# AWS Cloud boundary
cloud_box = FancyBboxPatch((3.5, 1), 11, 7.5, 
                          boxstyle="round,pad=0.2", 
                          facecolor='lightblue', 
                          edgecolor=aws_blue, 
                          linewidth=3, alpha=0.3)
ax.add_patch(cloud_box)
ax.text(9, 8.2, '☁️ AWS Cloud', ha='center', va='center', fontsize=14, fontweight='bold')

# ALB
alb_box = FancyBboxPatch((4, 6.5), 2, 1, 
                        boxstyle="round,pad=0.1", 
                        facecolor=aws_orange, 
                        edgecolor='black', linewidth=1)
ax.add_patch(alb_box)
ax.text(5, 7, '⚖️ ALB\nLoad Balancer', ha='center', va='center', fontsize=9, fontweight='bold')

# CloudFront + S3
cf_box = FancyBboxPatch((4, 4.5), 2, 1, 
                       boxstyle="round,pad=0.1", 
                       facecolor=aws_orange, 
                       edgecolor='black', linewidth=1)
ax.add_patch(cf_box)
ax.text(5, 5, '🚀 CloudFront\nCDN', ha='center', va='center', fontsize=9, fontweight='bold')

s3_box = FancyBboxPatch((4, 2.5), 2, 1, 
                       boxstyle="round,pad=0.1", 
                       facecolor=aws_orange, 
                       edgecolor='black', linewidth=1)
ax.add_patch(s3_box)
ax.text(5, 3, '🪣 S3\nFrontend Assets', ha='center', va='center', fontsize=9, fontweight='bold')

# Spring Boot App (ECS Fargate)
app_box = FancyBboxPatch((7.5, 5.5), 2.5, 2, 
                        boxstyle="round,pad=0.1", 
                        facecolor=aws_orange, 
                        edgecolor='black', linewidth=2)
ax.add_patch(app_box)
ax.text(8.75, 6.5, '☕ Spring Boot 3.2\nTicketero App\n🐳 ECS Fargate', 
        ha='center', va='center', fontsize=9, fontweight='bold')

# SQS
sqs_box = FancyBboxPatch((7.5, 3), 2.5, 1.5, 
                        boxstyle="round,pad=0.1", 
                        facecolor=aws_orange, 
                        edgecolor='black', linewidth=1)
ax.add_patch(sqs_box)
ax.text(8.75, 3.75, '📬 SQS Standard\nNotificaciones', ha='center', va='center', fontsize=9, fontweight='bold')

# PostgreSQL RDS
rds_box = FancyBboxPatch((11.5, 5.5), 2.5, 2, 
                        boxstyle="round,pad=0.1", 
                        facecolor='#9C27B0', 
                        edgecolor='black', linewidth=2)
ax.add_patch(rds_box)
ax.text(12.75, 6.5, '🗄️ PostgreSQL\nRDS\nAlmacenamiento', 
        ha='center', va='center', fontsize=9, fontweight='bold', color='white')

# CloudWatch
cw_box = FancyBboxPatch((11.5, 3), 2.5, 1.5, 
                       boxstyle="round,pad=0.1", 
                       facecolor=aws_orange, 
                       edgecolor='black', linewidth=1)
ax.add_patch(cw_box)
ax.text(12.75, 3.75, '📈 CloudWatch\nLogs & Métricas', ha='center', va='center', fontsize=9, fontweight='bold')

# Telegram API (externa)
telegram_box = FancyBboxPatch((7.5, 0.5), 2.5, 1, 
                             boxstyle="round,pad=0.1", 
                             facecolor=external_blue, 
                             edgecolor='black', linewidth=2)
ax.add_patch(telegram_box)
ax.text(8.75, 1, '🌐 Telegram\nBot API', ha='center', va='center', fontsize=9, fontweight='bold', color='white')

# Flechas de flujo (izquierda a derecha)
# Cliente -> ALB
ax.annotate('', xy=(4, 7), xytext=(2.5, 7.75), 
            arrowprops=dict(arrowstyle='->', lw=2, color='red'))
ax.text(3.25, 7.5, '1. Crear\nTicket', ha='center', va='center', fontsize=8, fontweight='bold')

# Supervisor -> CloudFront
ax.annotate('', xy=(4, 5), xytext=(2.5, 5.75), 
            arrowprops=dict(arrowstyle='->', lw=2, color='blue'))
ax.text(3.25, 5.5, 'Dashboard', ha='center', va='center', fontsize=8, fontweight='bold')

# ALB -> Spring Boot
ax.annotate('', xy=(7.5, 6.5), xytext=(6, 7), 
            arrowprops=dict(arrowstyle='->', lw=2, color='red'))

# Spring Boot -> RDS
ax.annotate('', xy=(11.5, 6.5), xytext=(10, 6.5), 
            arrowprops=dict(arrowstyle='->', lw=2, color='green'))
ax.text(10.75, 6.8, '2. Persistir', ha='center', va='center', fontsize=8, fontweight='bold')

# Spring Boot -> SQS
ax.annotate('', xy=(8.75, 4.5), xytext=(8.75, 5.5), 
            arrowprops=dict(arrowstyle='->', lw=2, color='orange'))
ax.text(9.5, 5, '3. Encolar', ha='center', va='center', fontsize=8, fontweight='bold')

# SQS -> Telegram
ax.annotate('', xy=(8.75, 1.5), xytext=(8.75, 3), 
            arrowprops=dict(arrowstyle='->', lw=2, color='purple'))
ax.text(9.5, 2.25, '4. Notificar', ha='center', va='center', fontsize=8, fontweight='bold')

# Spring Boot -> CloudWatch
ax.annotate('', xy=(11.5, 4), xytext=(10, 5.5), 
            arrowprops=dict(arrowstyle='->', lw=2, color='gray'))

# CloudFront -> S3
ax.annotate('', xy=(5, 3.5), xytext=(5, 4.5), 
            arrowprops=dict(arrowstyle='->', lw=2, color='blue'))

# Leyenda
legend_elements = [
    patches.Patch(color=user_green, label='Usuarios'),
    patches.Patch(color=aws_orange, label='Servicios AWS'),
    patches.Patch(color='#9C27B0', label='Base de Datos'),
    patches.Patch(color=external_blue, label='Servicios Externos')
]
ax.legend(handles=legend_elements, loc='upper right', bbox_to_anchor=(0.98, 0.98))

# Guardar el diagrama
plt.tight_layout()
plt.savefig('/Users/mrodriguez/Documents/CAPACITACION/docs/diagrams/arquitectura-aws.png', 
            dpi=300, bbox_inches='tight', facecolor='white')
plt.close()

print("✅ Diagrama de arquitectura AWS generado exitosamente:")
print("📁 /Users/mrodriguez/Documents/CAPACITACION/docs/diagrams/arquitectura-aws.png")
print("📁 /Users/mrodriguez/Documents/CAPACITACION/docs/diagrams/arquitectura-aws.md")
print("📁 /Users/mrodriguez/Documents/CAPACITACION/docs/diagrams/arquitectura-detallada.md")