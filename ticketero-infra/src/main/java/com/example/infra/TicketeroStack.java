package com.example.infra;

import com.example.infra.config.EnvironmentConfig;
import com.example.infra.constructs.*;
import software.amazon.awscdk.CfnOutput;
import software.amazon.awscdk.Stack;
import software.amazon.awscdk.StackProps;
import software.constructs.Construct;

/**
 * Stack principal que orquesta todos los constructs cloud-native.
 * Arquitectura: VPC → Database → Messaging → Container → Monitoring
 */
public class TicketeroStack extends Stack {
    
    public TicketeroStack(final Construct scope, final String id, 
                          final StackProps props, final EnvironmentConfig config) {
        super(scope, id, props);
        
        // 1. Networking (VPC + VPC Endpoints)
        NetworkingConstruct networking = new NetworkingConstruct(this, "Networking", config);
        
        // 2. Database (RDS + RDS Proxy)
        DatabaseConstruct database = new DatabaseConstruct(this, "Database", config, networking);
        
        // 3. Messaging (SQS + EventBridge + Lambda Functions)
        MessagingConstruct messaging = new MessagingConstruct(this, "Messaging", 
            config, networking);
        
        // 4. Container (ECR + ECS Fargate + ALB)
        ContainerConstruct container = new ContainerConstruct(this, "Container", 
            config, networking, database, messaging);
        
        // 5. Monitoring (CloudWatch + X-Ray)
        new MonitoringConstruct(this, "Monitoring", config, container, database);
        
        // =============================================================================
        // OUTPUTS
        // =============================================================================
        
        // ALB DNS
        CfnOutput.Builder.create(this, "LoadBalancerDNS")
            .value(container.getLoadBalancerDNS())
            .description("Application Load Balancer DNS Name")
            .exportName(config.resourceName("alb-dns"))
            .build();
            
        // ECR Repository
        CfnOutput.Builder.create(this, "EcrRepositoryUri")
            .value(container.getEcrRepositoryUri())
            .description("ECR Repository URI for Docker images")
            .exportName(config.resourceName("ecr-uri"))
            .build();
            
        // Database Endpoint
        CfnOutput.Builder.create(this, "DatabaseEndpoint")
            .value(database.getEndpoint())
            .description("RDS PostgreSQL Endpoint")
            .exportName(config.resourceName("db-endpoint"))
            .build();
            
        // SQS Queue URLs
        CfnOutput.Builder.create(this, "TicketsQueueUrl")
            .value(messaging.getTicketsQueueUrl())
            .description("SQS Tickets Queue URL")
            .exportName(config.resourceName("tickets-queue-url"))
            .build();
            
        // Environment Summary
        CfnOutput.Builder.create(this, "EnvironmentSummary")
            .value(String.format("Environment: %s | NAT Gateways: %d | VPC Endpoints: %s | X-Ray: %s", 
                config.envName(),
                config.natGateways(),
                config.enableVpcEndpoints() ? "enabled" : "disabled",
                config.enableXRayTracing() ? "enabled" : "disabled"))
            .description("Environment configuration summary")
            .build();
    }
}