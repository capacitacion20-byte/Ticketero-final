package com.example.infra.constructs;

import com.example.infra.config.EnvironmentConfig;
import software.amazon.awscdk.Duration;
import software.amazon.awscdk.services.events.*;
import software.amazon.awscdk.services.lambda.*;
import software.amazon.awscdk.services.lambda.eventsources.SqsEventSource;
import software.amazon.awscdk.services.secretsmanager.*;
import software.amazon.awscdk.services.sqs.*;
import software.constructs.Construct;
import java.util.Map;

/**
 * SQS Queues, EventBridge, Lambda Functions y Secrets para arquitectura cloud-native.
 * Reemplaza RabbitMQ con servicios completamente gestionados.
 */
public class MessagingConstruct extends Construct {
    
    private final Queue ticketsQueue;
    private final Queue notificationsQueue;
    private final Queue dlqQueue;
    private final EventBus eventBus;
    private final Function ticketProcessorFunction;
    private final Function telegramNotifierFunction;
    private final Secret telegramSecret;
    
    public MessagingConstruct(final Construct scope, final String id,
                               final EnvironmentConfig config,
                               final NetworkingConstruct networking) {
        super(scope, id);
        
        // =============================================================================
        // SQS QUEUES
        // =============================================================================
        
        // Dead Letter Queue
        this.dlqQueue = Queue.Builder.create(this, "DlqQueue")
            .queueName(config.getDlqQueueName())
            .fifo(true)
            .contentBasedDeduplication(true)
            .visibilityTimeout(Duration.seconds(Integer.parseInt(config.sqsVisibilityTimeoutSeconds())))
            .retentionPeriod(Duration.days(14))
            .build();
        
        // Tickets Queue (FIFO)
        this.ticketsQueue = Queue.Builder.create(this, "TicketsQueue")
            .queueName(config.getTicketsQueueName())
            .fifo(true)
            .contentBasedDeduplication(true)
            .visibilityTimeout(Duration.seconds(Integer.parseInt(config.sqsVisibilityTimeoutSeconds())))
            .deadLetterQueue(DeadLetterQueue.builder()
                .queue(dlqQueue)
                .maxReceiveCount(config.sqsMaxReceiveCount())
                .build())
            .build();
        
        // Notifications Queue (FIFO)
        this.notificationsQueue = Queue.Builder.create(this, "NotificationsQueue")
            .queueName(config.getNotificationsQueueName())
            .fifo(true)
            .contentBasedDeduplication(true)
            .visibilityTimeout(Duration.seconds(Integer.parseInt(config.sqsVisibilityTimeoutSeconds())))
            .deadLetterQueue(DeadLetterQueue.builder()
                .queue(dlqQueue)
                .maxReceiveCount(config.sqsMaxReceiveCount())
                .build())
            .build();
        
        // =============================================================================
        // EVENTBRIDGE
        // =============================================================================
        
        this.eventBus = EventBus.Builder.create(this, "EventBus")
            .eventBusName(config.getEventBusName())
            .build();
        
        // =============================================================================
        // SECRETS
        // =============================================================================
        
        // Secret Telegram (placeholder)
        this.telegramSecret = Secret.Builder.create(this, "TelegramSecret")
            .secretName(config.resourceName("telegram"))
            .description("Telegram Bot Token - UPDATE AFTER DEPLOY")
            .generateSecretString(SecretStringGenerator.builder()
                .secretStringTemplate("{\"token\": \"PLACEHOLDER\"}")
                .generateStringKey("dummy")
                .build())
            .build();
        
        // =============================================================================
        // LAMBDA FUNCTIONS
        // =============================================================================
        
        // Ticket Processor Function
        this.ticketProcessorFunction = Function.Builder.create(this, "TicketProcessorFunction")
            .functionName(config.resourceName("ticket-processor"))
            .runtime(software.amazon.awscdk.services.lambda.Runtime.JAVA_21)
            .handler("com.example.lambda.TicketProcessorHandler::handleRequest")
            .code(Code.fromAsset("lambda-src/ticket-processor"))
            .timeout(Duration.seconds(config.lambdaTimeoutSeconds()))
            .memorySize(config.lambdaMemorySize())
            .vpc(networking.getVpc())
            .vpcSubnets(software.amazon.awscdk.services.ec2.SubnetSelection.builder()
                .subnetType(software.amazon.awscdk.services.ec2.SubnetType.PRIVATE_WITH_EGRESS)
                .build())
            .securityGroups(java.util.List.of(networking.getLambdaSg()))
            .environment(Map.of(
                "ENVIRONMENT", config.envName(),
                "NOTIFICATIONS_QUEUE_URL", notificationsQueue.getQueueUrl()
            ))
            .tracing(config.enableXRayTracing() ? Tracing.ACTIVE : Tracing.DISABLED)
            .build();
        
        // Telegram Notifier Function
        this.telegramNotifierFunction = Function.Builder.create(this, "TelegramNotifierFunction")
            .functionName(config.resourceName("telegram-notifier"))
            .runtime(software.amazon.awscdk.services.lambda.Runtime.JAVA_21)
            .handler("com.example.lambda.TelegramNotifierHandler::handleRequest")
            .code(Code.fromAsset("lambda-src/telegram-notifier"))
            .timeout(Duration.seconds(config.lambdaTimeoutSeconds()))
            .memorySize(config.lambdaMemorySize())
            .environment(Map.of(
                "ENVIRONMENT", config.envName(),
                "TELEGRAM_SECRET_NAME", telegramSecret.getSecretName()
            ))
            .tracing(config.enableXRayTracing() ? Tracing.ACTIVE : Tracing.DISABLED)
            .build();
        
        // =============================================================================
        // EVENT SOURCES
        // =============================================================================
        
        // SQS Event Source for Ticket Processor
        ticketProcessorFunction.addEventSource(SqsEventSource.Builder.create(ticketsQueue)
            .batchSize(1)
            .maxBatchingWindow(Duration.seconds(5))
            .build());
        
        // SQS Event Source for Telegram Notifier
        telegramNotifierFunction.addEventSource(SqsEventSource.Builder.create(notificationsQueue)
            .batchSize(1)
            .maxBatchingWindow(Duration.seconds(5))
            .build());
        
        // =============================================================================
        // PERMISSIONS
        // =============================================================================
        
        // Grant permissions to Lambda functions
        ticketsQueue.grantConsumeMessages(ticketProcessorFunction);
        notificationsQueue.grantSendMessages(ticketProcessorFunction);
        notificationsQueue.grantConsumeMessages(telegramNotifierFunction);
        telegramSecret.grantRead(telegramNotifierFunction);
        
        // EventBridge permissions
        eventBus.grantPutEventsTo(ticketProcessorFunction);
    }
    
    // =============================================================================
    // GETTERS
    // =============================================================================
    
    public String getTicketsQueueUrl() {
        return ticketsQueue.getQueueUrl();
    }
    
    public String getNotificationsQueueUrl() {
        return notificationsQueue.getQueueUrl();
    }
    
    public String getEventBusArn() {
        return eventBus.getEventBusArn();
    }
    
    public String getTicketProcessorFunctionArn() {
        return ticketProcessorFunction.getFunctionArn();
    }
    
    public Queue getTicketsQueue() { return ticketsQueue; }
    public Queue getNotificationsQueue() { return notificationsQueue; }
    public Queue getDlqQueue() { return dlqQueue; }
    public EventBus getEventBus() { return eventBus; }
    public Function getTicketProcessorFunction() { return ticketProcessorFunction; }
    public Function getTelegramNotifierFunction() { return telegramNotifierFunction; }
    public Secret getTelegramSecret() { return telegramSecret; }
}