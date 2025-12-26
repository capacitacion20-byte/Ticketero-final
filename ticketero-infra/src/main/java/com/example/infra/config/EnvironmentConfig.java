package com.example.infra.config;

import software.amazon.awscdk.services.ec2.InstanceClass;
import software.amazon.awscdk.services.ec2.InstanceSize;

/**
 * Configuración inmutable por ambiente para infraestructura Ticketero Cloud-Native.
 * Incluye optimización de costos y características serverless.
 */
public record EnvironmentConfig(
    String envName,
    String vpcCidr,
    int natGateways,
    boolean enableVpcEndpoints,
    int desiredCount,
    int minCapacity,
    int maxCapacity,
    int taskCpu,
    int taskMemory,
    InstanceClass dbInstanceClass,
    InstanceSize dbInstanceSize,
    int dbAllocatedStorage,
    boolean multiAz,
    boolean enableRdsProxy,
    String sqsVisibilityTimeoutSeconds,
    int sqsMaxReceiveCount,
    boolean enableXRayTracing,
    boolean enableCloudFront,
    boolean enableAlarms,
    int logRetentionDays,
    boolean enableCostOptimization,
    String lambdaRuntime,
    int lambdaTimeoutSeconds,
    int lambdaMemorySize
) {
    /**
     * Configuración para ambiente de desarrollo.
     * Optimizada para costos mínimos: ~$85/mes
     */
    public static EnvironmentConfig dev() {
        return new EnvironmentConfig(
            "dev",
            "10.0.0.0/16",
            1,              // 1 NAT Gateway
            true,           // VPC Endpoints para reducir costos NAT
            1,              // desired tasks
            1,              // min capacity
            2,              // max capacity
            512,            // CPU units
            1024,           // Memory MB
            InstanceClass.T3,
            InstanceSize.MICRO,
            20,             // GB storage
            false,          // no Multi-AZ
            false,          // no RDS Proxy
            "30",           // SQS visibility timeout
            3,              // max receive count
            false,          // no X-Ray tracing
            false,          // no CloudFront
            false,          // no alarms
            7,              // log retention days
            true,           // cost optimization enabled
            "java21",       // Lambda runtime
            30,             // Lambda timeout seconds
            512             // Lambda memory MB
        );
    }
    
    /**
     * Configuración para ambiente de producción.
     * Optimizada para alta disponibilidad: ~$180/mes
     */
    public static EnvironmentConfig prod() {
        return new EnvironmentConfig(
            "prod",
            "10.0.0.0/16",
            2,              // 2 NAT Gateways (HA)
            true,           // VPC Endpoints
            2,              // desired tasks
            2,              // min capacity
            6,              // max capacity
            1024,           // CPU units
            2048,           // Memory MB
            InstanceClass.T3,
            InstanceSize.SMALL,
            50,             // GB storage
            true,           // Multi-AZ
            true,           // RDS Proxy for connection pooling
            "60",           // SQS visibility timeout
            3,              // max receive count
            true,           // X-Ray tracing enabled
            true,           // CloudFront enabled
            true,           // alarms enabled
            30,             // log retention days
            false,          // cost optimization disabled
            "java21",       // Lambda runtime
            60,             // Lambda timeout seconds
            1024            // Lambda memory MB
        );
    }
    
    public String resourceName(String baseName) {
        return "ticketero-" + envName + "-" + baseName;
    }
    
    public boolean isProd() {
        return "prod".equals(envName);
    }
    
    public boolean isDev() {
        return "dev".equals(envName);
    }
    
    /**
     * Configuración de SQS queues con nombres FIFO
     */
    public String getTicketsQueueName() {
        return resourceName("tickets.fifo");
    }
    
    public String getNotificationsQueueName() {
        return resourceName("notifications.fifo");
    }
    
    public String getDlqQueueName() {
        return resourceName("dlq.fifo");
    }
    
    /**
     * EventBridge custom bus name
     */
    public String getEventBusName() {
        return resourceName("events");
    }
    
    /**
     * S3 bucket name para assets
     */
    public String getAssetsBucketName() {
        return resourceName("assets");
    }
    
    /**
     * CloudFront distribution comment
     */
    public String getCloudFrontComment() {
        return "Ticketero " + envName.toUpperCase() + " CDN";
    }
    
    /**
     * Amazon MQ instance type
     */
    public String getMqInstanceType() {
        return isProd() ? "mq.t3.micro" : "mq.t3.micro";
    }
}