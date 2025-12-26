# 📐 Diagramas de Arquitectura - Sistema Ticketero Digital

Esta carpeta contiene todos los diagramas y documentación de arquitectura del Sistema Ticketero Digital, siguiendo la **Regla #1 de Simplicidad Verificable** (Test de los 3 minutos).

---

## 📁 Archivos Disponibles

### 🎯 **Diagramas Principales**

| Archivo | Descripción | Audiencia | Tiempo de Explicación |
|---------|-------------|-----------|----------------------|
| [`arquitectura-aws.md`](./arquitectura-aws.md) | Diagrama Mermaid interactivo | Desarrolladores, DevOps | ~2 minutos |
| [`arquitectura-detallada.md`](./arquitectura-detallada.md) | Diagrama ASCII con flujos | Arquitectos, Tech Leads | ~3 minutos |
| [`arquitectura-aws-completa.md`](./arquitectura-aws-completa.md) | Documentación completa | Stakeholders, Management | ~5 minutos |

### 🛠️ **Scripts de Generación**

| Archivo | Propósito | Tecnología |
|---------|-----------|------------|
| [`generate_simple_diagram.py`](./generate_simple_diagram.py) | Generador con matplotlib | Python + matplotlib |
| `generate_architecture_diagram.py` | Generador con diagrams | Python + diagrams |

---

## 🎨 **Cómo Visualizar los Diagramas**

### **Opción 1: Mermaid (Recomendado)**
```bash
# En VS Code con extensión Mermaid Preview
# O en GitHub/GitLab que renderizan automáticamente
```

### **Opción 2: Texto ASCII**
```bash
# Visualización directa en cualquier editor de texto
cat arquitectura-detallada.md
```

### **Opción 3: Generar PNG**
```bash
# Si tienes Python + matplotlib instalado
python3 generate_simple_diagram.py
```

---

## 🏗️ **Arquitectura Resumida**

```
Cliente → ALB → Spring Boot (ECS) → PostgreSQL (RDS)
                     │
                     ▼
                SQS → Telegram API
```

### **Componentes AWS Clave:**
- **ECS Fargate**: Contenedores serverless
- **RDS PostgreSQL**: Base de datos Multi-AZ  
- **SQS**: Cola de mensajes asíncrona
- **ALB**: Balanceador de carga
- **CloudFront + S3**: CDN para frontend

---

## ✅ **Validación de Simplicidad**

Todos los diagramas cumplen con la **Regla #1**:

| Criterio | ✅ Estado | Detalle |
|----------|-----------|---------|
| **Elementos < 10** | ✅ | 8 componentes principales |
| **Explicable en 3 min** | ✅ | Flujo claro izquierda→derecha |
| **Sin detalles técnicos** | ✅ | Solo servicios AWS y flujos |
| **Valor comunicado 80%** | ✅ | Arquitectura completa visible |

---

## 🎯 **Audiencias por Diagrama**

### **Para Desarrolladores**
👉 **Usar:** `arquitectura-aws.md` (Mermaid)  
🎯 **Enfoque:** Componentes técnicos y flujos de datos

### **Para Management**
👉 **Usar:** `arquitectura-aws-completa.md`  
🎯 **Enfoque:** Costos, escalabilidad, compliance

### **Para DevOps**
👉 **Usar:** `arquitectura-detallada.md`  
🎯 **Enfoque:** Configuraciones AWS y deployment

---

## 🔄 **Actualización de Diagramas**

### **Cuándo Actualizar:**
- ✅ Cambios en servicios AWS utilizados
- ✅ Modificaciones en flujos de datos
- ✅ Nuevas integraciones externas
- ✅ Cambios en patrones de arquitectura

### **Proceso de Actualización:**
1. Modificar archivo `.md` correspondiente
2. Regenerar scripts Python si aplica
3. Validar cumplimiento de Regla #1
4. Actualizar este README si es necesario

---

## 📚 **Referencias Técnicas**

- **AWS Well-Architected Framework**: https://aws.amazon.com/architecture/well-architected/
- **C4 Model**: https://c4model.com/ (Level 1 usado)
- **Mermaid Syntax**: https://mermaid-js.github.io/mermaid/
- **Spring Boot 3.2**: https://spring.io/projects/spring-boot

---

## 🚨 **Notas Importantes**

### **Limitaciones Actuales:**
- Scripts Python requieren dependencias externas
- Diagramas optimizados para visualización en texto
- No incluye diagramas de deployment detallados

### **Próximas Mejoras:**
- [ ] Generar PNG automáticamente en CI/CD
- [ ] Agregar diagramas de secuencia específicos
- [ ] Incluir métricas de performance esperadas

---

**📅 Última Actualización:** Diciembre 2024  
**👨💻 Mantenedor:** Equipo de Arquitectura  
**📋 Estado:** Documentación Completa