// SqsProducer.java - AWS SDK v2 Send Message
@Component
public class SqsProducer {
    
    private final SqsClient sqsClient;
    private final ObjectMapper objectMapper;
    
    @Value("${aws.sqs.notifications-queue}")
    private String notificationsQueueUrl;
    
    public void publishNotificationEvent(NotificationEvent event) {
        try {
            String messageBody = objectMapper.writeValueAsString(event);
            String dedupeKey = generateDedupeKey(event.getTicketId(), event.getEventType());
            String messageHash = DigestUtils.sha256Hex(messageBody);
            
            SendMessageRequest request = SendMessageRequest.builder()
                .queueUrl(notificationsQueueUrl)
                .messageBody(messageBody)
                .messageDeduplicationId(dedupeKey)
                .messageGroupId("ticket-events")
                .messageAttributes(Map.of(
                    "EventType", MessageAttributeValue.builder()
                        .stringValue(event.getEventType())
                        .dataType("String")
                        .build(),
                    "MessageHash", MessageAttributeValue.builder()
                        .stringValue(messageHash)
                        .dataType("String")
                        .build(),
                    "TicketId", MessageAttributeValue.builder()
                        .stringValue(event.getTicketId().toString())
                        .dataType("String")
                        .build()
                ))
                .build();
                
            SendMessageResponse response = sqsClient.sendMessage(request);
            log.info("Message sent to SQS: messageId={}, dedupeKey={}", 
                response.messageId(), dedupeKey);
                
        } catch (Exception e) {
            log.error("Failed to send message to SQS: {}", e.getMessage(), e);
            throw new SqsPublishException("Failed to publish notification event", e);
        }
    }
    
    private String generateDedupeKey(UUID ticketId, String eventType) {
        String input = ticketId + ":" + eventType + ":" + LocalDate.now();
        return DigestUtils.sha256Hex(input);
    }
}

// SqsConsumer.java - AWS SDK v2 Receive Messages with Batch Processing
@Component
public class SqsConsumer {
    
    private final SqsClient sqsClient;
    private final MessageProcessor messageProcessor;
    private final SqsProcessingLogRepository processingLogRepository;
    
    @Value("${aws.sqs.notifications-queue}")
    private String queueUrl;
    
    @Value("${aws.sqs.consumer.max-messages:10}")
    private Integer maxMessages;
    
    @Value("${aws.sqs.consumer.wait-time-seconds:20}")
    private Integer waitTimeSeconds;
    
    @Scheduled(fixedDelay = 1000) // Poll every second
    public void pollMessages() {
        try {
            ReceiveMessageRequest request = ReceiveMessageRequest.builder()
                .queueUrl(queueUrl)
                .maxNumberOfMessages(maxMessages)
                .waitTimeSeconds(waitTimeSeconds)
                .messageAttributeNames("All")
                .build();
                
            ReceiveMessageResponse response = sqsClient.receiveMessage(request);
            
            if (!response.messages().isEmpty()) {
                log.info("Received {} messages from SQS", response.messages().size());
                processBatch(response.messages());
            }
            
        } catch (Exception e) {
            log.error("Error polling SQS messages: {}", e.getMessage(), e);
        }
    }
    
    private void processBatch(List<Message> messages) {
        List<DeleteMessageBatchRequestEntry> deleteEntries = new ArrayList<>();
        
        for (Message message : messages) {
            try {
                // Idempotency check
                if (processingLogRepository.existsBySqsMessageId(message.messageId())) {
                    log.info("Message {} already processed, skipping", message.messageId());
                    deleteEntries.add(createDeleteEntry(message));
                    continue;
                }
                
                // Process message
                NotificationEvent event = objectMapper.readValue(
                    message.body(), NotificationEvent.class);
                    
                messageProcessor.processEvent(event);
                
                // Log successful processing
                processingLogRepository.save(new SqsProcessingLog(
                    message.messageId(), true, null, Instant.now()));
                
                // Mark for deletion
                deleteEntries.add(createDeleteEntry(message));
                
            } catch (Exception e) {
                log.error("Failed to process message {}: {}", 
                    message.messageId(), e.getMessage(), e);
                
                // Log failed processing
                processingLogRepository.save(new SqsProcessingLog(
                    message.messageId(), false, e.getMessage(), Instant.now()));
                
                // Don't delete - let it retry via visibility timeout
            }
        }
        
        // Batch delete successful messages
        if (!deleteEntries.isEmpty()) {
            batchDeleteMessages(deleteEntries);
        }
    }
    
    private DeleteMessageBatchRequestEntry createDeleteEntry(Message message) {
        return DeleteMessageBatchRequestEntry.builder()
            .id(message.messageId())
            .receiptHandle(message.receiptHandle())
            .build();
    }
    
    private void batchDeleteMessages(List<DeleteMessageBatchRequestEntry> deleteEntries) {
        try {
            DeleteMessageBatchRequest deleteRequest = DeleteMessageBatchRequest.builder()
                .queueUrl(queueUrl)
                .entries(deleteEntries)
                .build();
                
            DeleteMessageBatchResponse deleteResponse = sqsClient.deleteMessageBatch(deleteRequest);
            
            log.info("Successfully deleted {} messages", 
                deleteResponse.successful().size());
                
            if (!deleteResponse.failed().isEmpty()) {
                log.warn("Failed to delete {} messages", 
                    deleteResponse.failed().size());
            }
            
        } catch (Exception e) {
            log.error("Error batch deleting messages: {}", e.getMessage(), e);
        }
    }
}

// IdempotentMessageProcessor.java - Idempotency Handler
@Component
@Transactional
public class IdempotentMessageProcessor {
    
    private final MessageRecordRepository messageRecordRepository;
    private final TelegramClient telegramClient;
    private final MessageTemplateService templateService;
    
    public void processNotificationEvent(NotificationEvent event) {
        UUID ticketId = event.getTicketId();
        String messageType = event.getEventType();
        
        // Check if message already processed for this ticket
        Optional<MessageRecord> existingRecord = messageRecordRepository
            .findByTicketIdAndMessageType(ticketId, messageType);
            
        if (existingRecord.isPresent() && 
            existingRecord.get().getStatus() == MessageStatus.ENVIADO) {
            log.info("Message {} for ticket {} already sent successfully", 
                messageType, ticketId);
            return;
        }
        
        try {
            // Send Telegram message
            String message = templateService.buildMessage(messageType, event.getPayload());
            String telegramMessageId = telegramClient.sendMessage(
                event.getChatId(), message).get();
            
            // Update or create message record
            MessageRecord record = existingRecord.orElse(
                new MessageRecord(ticketId, messageType));
            record.setStatus(MessageStatus.ENVIADO);
            record.setTelegramMessageId(telegramMessageId);
            record.setSentAt(Instant.now());
            record.incrementAttempts();
            
            messageRecordRepository.save(record);
            
            log.info("Successfully processed notification: ticketId={}, type={}, telegramId={}", 
                ticketId, messageType, telegramMessageId);
                
        } catch (Exception e) {
            // Update failure record
            MessageRecord record = existingRecord.orElse(
                new MessageRecord(ticketId, messageType));
            record.setStatus(MessageStatus.FALLIDO);
            record.setLastError(e.getMessage());
            record.incrementAttempts();
            
            messageRecordRepository.save(record);
            
            log.error("Failed to process notification: ticketId={}, type={}, error={}", 
                ticketId, messageType, e.getMessage());
            throw e;
        }
    }
}

// SqsConfiguration.java - AWS SDK v2 Configuration
@Configuration
@EnableConfigurationProperties
public class SqsConfiguration {
    
    @Bean
    public SqsClient sqsClient(@Value("${aws.region}") String region,
                              @Value("${aws.endpoint:}") String endpoint) {
        SqsClientBuilder builder = SqsClient.builder()
            .region(Region.of(region));
            
        // LocalStack configuration for development
        if (!endpoint.isEmpty()) {
            builder.endpointOverride(URI.create(endpoint))
                   .credentialsProvider(StaticCredentialsProvider.create(
                       AwsBasicCredentials.create("test", "test")));
        } else {
            // Production: Use IAM roles
            builder.credentialsProvider(DefaultCredentialsProvider.create());
        }
        
        return builder.build();
    }
    
    @Bean
    public RetryTemplate sqsRetryTemplate() {
        return RetryTemplate.builder()
            .maxAttempts(3)
            .exponentialBackoff(Duration.ofSeconds(30), 2.0, Duration.ofSeconds(120))
            .retryOn(SqsException.class)
            .build();
    }
}