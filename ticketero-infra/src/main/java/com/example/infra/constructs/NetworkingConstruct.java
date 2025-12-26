package com.example.infra.constructs;

import com.example.infra.config.EnvironmentConfig;
import software.amazon.awscdk.services.ec2.*;
import software.constructs.Construct;
import java.util.List;
import java.util.Map;

/**
 * VPC, Subnets, Security Groups y VPC Endpoints para arquitectura cloud-native.
 * Incluye optimización de costos con VPC endpoints para reducir tráfico NAT.
 */
public class NetworkingConstruct extends Construct {
    
    private final Vpc vpc;
    private final SecurityGroup albSg;
    private final SecurityGroup ecsSg;
    private final SecurityGroup rdsSg;
    private final SecurityGroup lambdaSg;
    private final SecurityGroup vpcEndpointSg;
    
    public NetworkingConstruct(final Construct scope, final String id, 
                                final EnvironmentConfig config) {
        super(scope, id);
        
        // =============================================================================
        // VPC
        // =============================================================================
        this.vpc = Vpc.Builder.create(this, "Vpc")
            .vpcName(config.resourceName("vpc"))
            .ipAddresses(IpAddresses.cidr(config.vpcCidr()))
            .maxAzs(2)
            .natGateways(config.natGateways())
            .subnetConfiguration(List.of(
                SubnetConfiguration.builder()
                    .name("Public")
                    .subnetType(SubnetType.PUBLIC)
                    .cidrMask(24)
                    .build(),
                SubnetConfiguration.builder()
                    .name("Private")
                    .subnetType(SubnetType.PRIVATE_WITH_EGRESS)
                    .cidrMask(24)
                    .build()
            ))
            .enableDnsHostnames(true)
            .enableDnsSupport(true)
            .build();
        
        // =============================================================================
        // SECURITY GROUPS
        // =============================================================================
        
        // Security Group - ALB
        this.albSg = SecurityGroup.Builder.create(this, "AlbSg")
            .vpc(vpc)
            .securityGroupName(config.resourceName("alb-sg"))
            .description("ALB Security Group")
            .allowAllOutbound(true)
            .build();
        albSg.addIngressRule(Peer.anyIpv4(), Port.tcp(80), "HTTP from Internet");
        albSg.addIngressRule(Peer.anyIpv4(), Port.tcp(443), "HTTPS from Internet");
        
        // Security Group - ECS
        this.ecsSg = SecurityGroup.Builder.create(this, "EcsSg")
            .vpc(vpc)
            .securityGroupName(config.resourceName("ecs-sg"))
            .description("ECS Tasks Security Group")
            .allowAllOutbound(true)
            .build();
        ecsSg.addIngressRule(albSg, Port.tcp(8080), "From ALB");
        
        // Security Group - RDS
        this.rdsSg = SecurityGroup.Builder.create(this, "RdsSg")
            .vpc(vpc)
            .securityGroupName(config.resourceName("rds-sg"))
            .description("RDS Security Group")
            .allowAllOutbound(false)
            .build();
        rdsSg.addIngressRule(ecsSg, Port.tcp(5432), "PostgreSQL from ECS");
        
        // Security Group - Lambda
        this.lambdaSg = SecurityGroup.Builder.create(this, "LambdaSg")
            .vpc(vpc)
            .securityGroupName(config.resourceName("lambda-sg"))
            .description("Lambda Functions Security Group")
            .allowAllOutbound(true)
            .build();
        
        // Security Group - VPC Endpoints
        this.vpcEndpointSg = SecurityGroup.Builder.create(this, "VpcEndpointSg")
            .vpc(vpc)
            .securityGroupName(config.resourceName("vpc-endpoint-sg"))
            .description("VPC Endpoints Security Group")
            .allowAllOutbound(false)
            .build();
        vpcEndpointSg.addIngressRule(ecsSg, Port.tcp(443), "HTTPS from ECS");
        vpcEndpointSg.addIngressRule(lambdaSg, Port.tcp(443), "HTTPS from Lambda");
        
        // Cross-references for Lambda to RDS
        rdsSg.addIngressRule(lambdaSg, Port.tcp(5432), "PostgreSQL from Lambda");
        
        // =============================================================================
        // VPC ENDPOINTS (Cost Optimization)
        // =============================================================================
        if (config.enableVpcEndpoints()) {
            createVpcEndpoints(config);
        }
    }
    
    /**
     * Crea VPC Endpoints para reducir costos de NAT Gateway
     */
    private void createVpcEndpoints(EnvironmentConfig config) {
        // S3 Gateway Endpoint (gratis)
        vpc.addGatewayEndpoint("S3Endpoint", GatewayVpcEndpointOptions.builder()
            .service(GatewayVpcEndpointAwsService.S3)
            .subnets(List.of(SubnetSelection.builder()
                .subnetType(SubnetType.PRIVATE_WITH_EGRESS)
                .build()))
            .build());
        
        // DynamoDB Gateway Endpoint (gratis)
        vpc.addGatewayEndpoint("DynamoDbEndpoint", GatewayVpcEndpointOptions.builder()
            .service(GatewayVpcEndpointAwsService.DYNAMODB)
            .subnets(List.of(SubnetSelection.builder()
                .subnetType(SubnetType.PRIVATE_WITH_EGRESS)
                .build()))
            .build());
        
        // SQS Interface Endpoint
        vpc.addInterfaceEndpoint("SqsEndpoint", InterfaceVpcEndpointOptions.builder()
            .service(InterfaceVpcEndpointAwsService.SQS)
            .subnets(SubnetSelection.builder()
                .subnetType(SubnetType.PRIVATE_WITH_EGRESS)
                .build())
            .securityGroups(List.of(vpcEndpointSg))
            .privateDnsEnabled(true)
            .build());
        
        // ECR Interface Endpoints
        vpc.addInterfaceEndpoint("EcrEndpoint", InterfaceVpcEndpointOptions.builder()
            .service(InterfaceVpcEndpointAwsService.ECR)
            .subnets(SubnetSelection.builder()
                .subnetType(SubnetType.PRIVATE_WITH_EGRESS)
                .build())
            .securityGroups(List.of(vpcEndpointSg))
            .privateDnsEnabled(true)
            .build());
        
        vpc.addInterfaceEndpoint("EcrDkrEndpoint", InterfaceVpcEndpointOptions.builder()
            .service(InterfaceVpcEndpointAwsService.ECR_DOCKER)
            .subnets(SubnetSelection.builder()
                .subnetType(SubnetType.PRIVATE_WITH_EGRESS)
                .build())
            .securityGroups(List.of(vpcEndpointSg))
            .privateDnsEnabled(true)
            .build());
        
        // CloudWatch Logs Interface Endpoint
        vpc.addInterfaceEndpoint("LogsEndpoint", InterfaceVpcEndpointOptions.builder()
            .service(InterfaceVpcEndpointAwsService.CLOUDWATCH_LOGS)
            .subnets(SubnetSelection.builder()
                .subnetType(SubnetType.PRIVATE_WITH_EGRESS)
                .build())
            .securityGroups(List.of(vpcEndpointSg))
            .privateDnsEnabled(true)
            .build());
        
        // Secrets Manager Interface Endpoint
        vpc.addInterfaceEndpoint("SecretsManagerEndpoint", InterfaceVpcEndpointOptions.builder()
            .service(InterfaceVpcEndpointAwsService.SECRETS_MANAGER)
            .subnets(SubnetSelection.builder()
                .subnetType(SubnetType.PRIVATE_WITH_EGRESS)
                .build())
            .securityGroups(List.of(vpcEndpointSg))
            .privateDnsEnabled(true)
            .build());
        
        // Solo en producción: EventBridge y X-Ray endpoints
        if (config.isProd()) {
            vpc.addInterfaceEndpoint("EventBridgeEndpoint", InterfaceVpcEndpointOptions.builder()
                .service(InterfaceVpcEndpointAwsService.EVENTBRIDGE)
                .subnets(SubnetSelection.builder()
                    .subnetType(SubnetType.PRIVATE_WITH_EGRESS)
                    .build())
                .securityGroups(List.of(vpcEndpointSg))
                .privateDnsEnabled(true)
                .build());
            
            if (config.enableXRayTracing()) {
                vpc.addInterfaceEndpoint("XRayEndpoint", InterfaceVpcEndpointOptions.builder()
                    .service(InterfaceVpcEndpointAwsService.XRAY)
                    .subnets(SubnetSelection.builder()
                        .subnetType(SubnetType.PRIVATE_WITH_EGRESS)
                        .build())
                    .securityGroups(List.of(vpcEndpointSg))
                    .privateDnsEnabled(true)
                    .build());
            }
        }
    }
    
    // =============================================================================
    // GETTERS
    // =============================================================================
    
    public Vpc getVpc() { return vpc; }
    public SecurityGroup getAlbSg() { return albSg; }
    public SecurityGroup getEcsSg() { return ecsSg; }
    public SecurityGroup getRdsSg() { return rdsSg; }
    public SecurityGroup getLambdaSg() { return lambdaSg; }
    public SecurityGroup getVpcEndpointSg() { return vpcEndpointSg; }
}