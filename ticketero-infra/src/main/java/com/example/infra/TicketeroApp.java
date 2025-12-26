package com.example.infra;

import com.example.infra.config.EnvironmentConfig;
import software.amazon.awscdk.App;
import software.amazon.awscdk.Environment;
import software.amazon.awscdk.StackProps;
import software.amazon.awscdk.Tags;


import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Entry point de la aplicación CDK con enfoque cloud-native.
 * Incluye cost optimization tags y configuración por ambiente.
 */
public class TicketeroApp {
    
    public static void main(final String[] args) {
        App app = new App();
        
        String account = getAccountId(app);
        String region = getRegion(app);
        
        Environment awsEnv = Environment.builder()
            .account(account)
            .region(region)
            .build();
        
        // Stack Dev
        EnvironmentConfig devConfig = EnvironmentConfig.dev();
        TicketeroStack devStack = new TicketeroStack(app, "ticketero-dev", 
            StackProps.builder()
                .env(awsEnv)
                .description("Ticketero - Development Environment (Cloud-Native)")
                .build(), 
            devConfig);
        applyTags(devStack, devConfig);
        
        // Stack Prod
        EnvironmentConfig prodConfig = EnvironmentConfig.prod();
        TicketeroStack prodStack = new TicketeroStack(app, "ticketero-prod", 
            StackProps.builder()
                .env(awsEnv)
                .description("Ticketero - Production Environment (Cloud-Native)")
                .build(), 
            prodConfig);
        applyTags(prodStack, prodConfig);
        
        app.synth();
    }
    
    private static String getAccountId(App app) {
        String account = System.getenv("CDK_DEFAULT_ACCOUNT");
        if (account == null) {
            account = (String) app.getNode().tryGetContext("accountId");
        }
        if (account == null) {
            throw new RuntimeException("Account ID must be provided via CDK_DEFAULT_ACCOUNT env var or accountId context");
        }
        return account;
    }
    
    private static String getRegion(App app) {
        String region = System.getenv("CDK_DEFAULT_REGION");
        if (region == null) {
            region = (String) app.getNode().tryGetContext("region");
        }
        if (region == null) {
            region = "us-east-1"; // Default region
        }
        return region;
    }
    
    /**
     * Aplica tags automáticos para cost optimization y governance
     */
    private static void applyTags(TicketeroStack stack, EnvironmentConfig config) {
        // Core tags
        Tags.of(stack).add("Environment", config.envName());
        Tags.of(stack).add("Project", "Ticketero");
        Tags.of(stack).add("ManagedBy", "CDK");
        Tags.of(stack).add("Owner", "DevOps-Team");
        
        // Cost optimization tags
        Tags.of(stack).add("CostCenter", "ticketero-" + config.envName());
        Tags.of(stack).add("BillingProject", "ticketero");
        Tags.of(stack).add("AutoShutdown", config.enableCostOptimization() ? "enabled" : "disabled");
        
        // Operational tags
        Tags.of(stack).add("Architecture", "Cloud-Native");
        Tags.of(stack).add("Backup", config.isProd() ? "required" : "optional");
        Tags.of(stack).add("Monitoring", config.enableAlarms() ? "enabled" : "basic");
        
        // Deployment info
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd-HH:mm"));
        Tags.of(stack).add("DeployedAt", timestamp);
        Tags.of(stack).add("CDKVersion", "2.150.0");
        
        // Security and compliance
        Tags.of(stack).add("DataClassification", config.isProd() ? "confidential" : "internal");
        Tags.of(stack).add("ComplianceRequired", config.isProd() ? "yes" : "no");
    }
}