# Plan de Pruebas - Sistema Ticketero Digital

## 1. Estrategia de Testing

### Testing Pyramid
```
                    E2E Tests (10%)
                 ┌─────────────────┐
                 │   Selenium      │
                 │   Postman       │
                 └─────────────────┘
              Integration Tests (20%)
           ┌─────────────────────────┐
           │   LocalStack + TestDB   │
           │   Testcontainers        │
           └─────────────────────────┘
         Unit Tests (70%)
    ┌─────────────────────────────────┐
    │   JUnit 5 + Mockito            │
    │   Service Layer Testing         │
    └─────────────────────────────────┘
```

## 2. Unit Tests (70% - ~200 tests)

### 2.1 Service Layer Tests
```java
// TicketServiceTest.java
@ExtendWith(MockitoExtension.class)
class TicketServiceTest {
    
    @Mock private TicketRepository ticketRepository;
    @Mock private SqsProducer sqsProducer;
    @Mock private QueueCalculatorService queueCalculator;
    
    @InjectMocks private TicketService ticketService;
    
    @Test
    void shouldCreateTicketSuccessfully() {
        // Given
        CreateTicketRequest request = new CreateTicketRequest("12345678-9", QueueType.CAJA, "+56912345678");
        when(ticketRepository.existsActiveTicketByCustomerId("12345678-9")).thenReturn(false);
        when(queueCalculator.calculatePosition(any(), eq(QueueType.CAJA))).thenReturn(5);
        when(queueCalculator.calculateEstimatedWait(5, QueueType.CAJA)).thenReturn(Duration.ofMinutes(25));
        
        // When
        TicketResponse response = ticketService.createTicket(request);
        
        // Then
        assertThat(response.getNumero()).startsWith("C");
        assertThat(response.getPositionInQueue()).isEqualTo(5);
        assertThat(response.getEstimatedWaitMinutes()).isEqualTo(25);
        verify(sqsProducer).publishNotificationEvent(any(NotificationEvent.class));
    }
    
    @Test
    void shouldThrowExceptionWhenCustomerHasActiveTicket() {
        // Given
        CreateTicketRequest request = new CreateTicketRequest("12345678-9", QueueType.CAJA, "+56912345678");
        when(ticketRepository.existsActiveTicketByCustomerId("12345678-9")).thenReturn(true);
        
        // When & Then
        assertThatThrownBy(() -> ticketService.createTicket(request))
            .isInstanceOf(ActiveTicketExistsException.class)
            .hasMessage("Customer already has an active ticket");
    }
}

// SqsProducerTest.java
@ExtendWith(MockitoExtension.class)
class SqsProducerTest {
    
    @Mock private SqsClient sqsClient;
    @Mock private ObjectMapper objectMapper;
    
    @InjectMocks private SqsProducer sqsProducer;
    
    @Test
    void shouldSendMessageWithCorrectAttributes() throws Exception {
        // Given
        NotificationEvent event = new NotificationEvent(UUID.randomUUID(), "TICKET_CREATED", "payload");
        when(objectMapper.writeValueAsString(event)).thenReturn("{\"eventType\":\"TICKET_CREATED\"}");
        when(sqsClient.sendMessage(any(SendMessageRequest.class)))
            .thenReturn(SendMessageResponse.builder().messageId("msg-123").build());
        
        // When
        sqsProducer.publishNotificationEvent(event);
        
        // Then
        ArgumentCaptor<SendMessageRequest> requestCaptor = ArgumentCaptor.forClass(SendMessageRequest.class);
        verify(sqsClient).sendMessage(requestCaptor.capture());
        
        SendMessageRequest request = requestCaptor.getValue();
        assertThat(request.messageAttributes()).containsKey("EventType");
        assertThat(request.messageAttributes()).containsKey("MessageHash");
        assertThat(request.messageDeduplicationId()).isNotNull();
    }
}
```

### 2.2 Repository Layer Tests
```java
// TicketRepositoryTest.java
@DataJpaTest
@TestPropertySource(properties = {
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.datasource.url=jdbc:h2:mem:testdb"
})
class TicketRepositoryTest {
    
    @Autowired private TestEntityManager entityManager;
    @Autowired private TicketRepository ticketRepository;
    
    @Test
    void shouldFindActiveTicketsByQueue() {
        // Given
        Ticket ticket1 = createTicket("C01", QueueType.CAJA, TicketStatus.EN_ESPERA);
        Ticket ticket2 = createTicket("C02", QueueType.CAJA, TicketStatus.ATENDIENDO);
        Ticket ticket3 = createTicket("P01", QueueType.PERSONAL_BANKER, TicketStatus.EN_ESPERA);
        
        entityManager.persistAndFlush(ticket1);
        entityManager.persistAndFlush(ticket2);
        entityManager.persistAndFlush(ticket3);
        
        // When
        List<Ticket> activeTickets = ticketRepository.findActiveTicketsByQueue(
            QueueType.CAJA, List.of(TicketStatus.EN_ESPERA, TicketStatus.ATENDIENDO));
        
        // Then
        assertThat(activeTickets).hasSize(2);
        assertThat(activeTickets).extracting(Ticket::getNumero).containsExactly("C01", "C02");
    }
}
```

## 3. Integration Tests (20% - ~60 tests)

### 3.1 SQS Integration Tests con LocalStack
```java
// SqsIntegrationTest.java
@SpringBootTest
@Testcontainers
@TestPropertySource(properties = {
    "aws.endpoint=http://localhost:4566",
    "aws.region=us-east-1",
    "aws.access-key=test",
    "aws.secret-key=test"
})
class SqsIntegrationTest {
    
    @Container
    static LocalStackContainer localstack = new LocalStackContainer(DockerImageName.parse("localstack/localstack:3.0"))
        .withServices(LocalStackContainer.Service.SQS, LocalStackContainer.Service.KMS);
    
    @Autowired private SqsProducer sqsProducer;
    @Autowired private SqsConsumer sqsConsumer;
    @Autowired private SqsClient sqsClient;
    
    private String queueUrl;
    
    @BeforeEach
    void setUp() {
        // Create test queue
        CreateQueueRequest request = CreateQueueRequest.builder()
            .queueName("test-notifications")
            .attributes(Map.of(
                "VisibilityTimeoutSeconds", "30",
                "MessageRetentionPeriod", "1209600"
            ))
            .build();
            
        CreateQueueResponse response = sqsClient.createQueue(request);
        queueUrl = response.queueUrl();
    }
    
    @Test
    void shouldSendAndReceiveMessageSuccessfully() throws Exception {
        // Given
        NotificationEvent event = new NotificationEvent(
            UUID.randomUUID(), "TICKET_CREATED", Map.of("numero", "C01"));
        
        // When - Send message
        sqsProducer.publishNotificationEvent(event);
        
        // Then - Receive message
        ReceiveMessageRequest receiveRequest = ReceiveMessageRequest.builder()
            .queueUrl(queueUrl)
            .maxNumberOfMessages(1)
            .waitTimeSeconds(5)
            .build();
            
        ReceiveMessageResponse receiveResponse = sqsClient.receiveMessage(receiveRequest);
        
        assertThat(receiveResponse.messages()).hasSize(1);
        Message message = receiveResponse.messages().get(0);
        assertThat(message.body()).contains("TICKET_CREATED");
        assertThat(message.messageAttributes()).containsKey("EventType");
    }
    
    @Test
    void shouldHandleMessageDeduplication() throws Exception {
        // Given
        NotificationEvent event = new NotificationEvent(
            UUID.randomUUID(), "TICKET_CREATED", Map.of("numero", "C01"));
        
        // When - Send same message twice
        sqsProducer.publishNotificationEvent(event);
        sqsProducer.publishNotificationEvent(event);
        
        // Then - Should receive only one message (deduplication)
        ReceiveMessageRequest receiveRequest = ReceiveMessageRequest.builder()
            .queueUrl(queueUrl)
            .maxNumberOfMessages(10)
            .waitTimeSeconds(5)
            .build();
            
        ReceiveMessageResponse receiveResponse = sqsClient.receiveMessage(receiveRequest);
        
        assertThat(receiveResponse.messages()).hasSize(1);
    }
}
```

### 3.2 Database Integration Tests
```java
// TicketIntegrationTest.java
@SpringBootTest
@Testcontainers
@Transactional
class TicketIntegrationTest {
    
    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
        .withDatabaseName("ticketing_test")
        .withUsername("tickets")
        .withPassword("test123");
    
    @Autowired private TicketService ticketService;
    @Autowired private TicketRepository ticketRepository;
    
    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }
    
    @Test
    void shouldCreateTicketAndPersistToDatabase() {
        // Given
        CreateTicketRequest request = new CreateTicketRequest("12345678-9", QueueType.CAJA, "+56912345678");
        
        // When
        TicketResponse response = ticketService.createTicket(request);
        
        // Then
        Optional<Ticket> savedTicket = ticketRepository.findById(UUID.fromString(response.getCodigoReferencia()));
        assertThat(savedTicket).isPresent();
        assertThat(savedTicket.get().getNumero()).isEqualTo(response.getNumero());
        assertThat(savedTicket.get().getStatus()).isEqualTo(TicketStatus.EN_ESPERA);
    }
}
```

## 4. End-to-End Tests (10% - ~20 tests)

### 4.1 API E2E Tests con RestAssured
```java
// TicketE2ETest.java
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
class TicketE2ETest {
    
    @LocalServerPort private int port;
    
    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");
    
    @Container
    static LocalStackContainer localstack = new LocalStackContainer(DockerImageName.parse("localstack/localstack:3.0"));
    
    @BeforeEach
    void setUp() {
        RestAssured.port = port;
        RestAssured.enableLoggingOfRequestAndResponseIfValidationFails();
    }
    
    @Test
    void shouldCompleteFullTicketFlow() {
        // 1. Create ticket
        CreateTicketRequest createRequest = new CreateTicketRequest("12345678-9", QueueType.CAJA, "+56912345678");
        
        ValidatableResponse createResponse = given()
            .contentType(ContentType.JSON)
            .body(createRequest)
        .when()
            .post("/api/tickets")
        .then()
            .statusCode(201)
            .body("numero", startsWith("C"))
            .body("positionInQueue", greaterThan(0))
            .body("estimatedWaitMinutes", greaterThan(0));
            
        String ticketId = createResponse.extract().path("codigoReferencia");
        String numero = createResponse.extract().path("numero");
        
        // 2. Query ticket status
        given()
        .when()
            .get("/api/tickets/{ticketId}", ticketId)
        .then()
            .statusCode(200)
            .body("numero", equalTo(numero))
            .body("status", equalTo("EN_ESPERA"));
            
        // 3. Query position
        given()
        .when()
            .get("/api/tickets/{numero}/position", numero)
        .then()
            .statusCode(200)
            .body("positionInQueue", greaterThan(0))
            .body("estimatedWaitMinutes", greaterThan(0));
    }
    
    @Test
    void shouldRejectDuplicateTicketForSameCustomer() {
        // Given - Create first ticket
        CreateTicketRequest request = new CreateTicketRequest("12345678-9", QueueType.CAJA, "+56912345678");
        
        given()
            .contentType(ContentType.JSON)
            .body(request)
        .when()
            .post("/api/tickets")
        .then()
            .statusCode(201);
        
        // When - Try to create second ticket for same customer
        given()
            .contentType(ContentType.JSON)
            .body(request)
        .when()
            .post("/api/tickets")
        .then()
            .statusCode(409)
            .body("error", equalTo("TICKET_ACTIVO_EXISTENTE"));
    }
}
```

### 4.2 Frontend E2E Tests con Selenium
```java
// DashboardE2ETest.java
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class DashboardE2ETest {
    
    @Autowired private WebDriver driver;
    @LocalServerPort private int port;
    
    @BeforeEach
    void setUp() {
        driver.get("http://localhost:" + port + "/dashboard");
    }
    
    @Test
    void shouldDisplayDashboardMetrics() {
        // Wait for dashboard to load
        WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(10));
        
        // Verify main metrics are displayed
        WebElement totalActive = wait.until(ExpectedConditions.presenceOfElementLocated(By.id("total-active")));
        assertThat(totalActive.getText()).matches("\\d+");
        
        WebElement totalWaiting = driver.findElement(By.id("total-waiting"));
        assertThat(totalWaiting.getText()).matches("\\d+");
        
        // Verify queues are displayed
        List<WebElement> queueCards = driver.findElements(By.className("queue-card"));
        assertThat(queueCards).hasSizeGreaterThanOrEqualTo(4); // 4 queue types
    }
    
    @Test
    void shouldUpdateExecutiveStatus() {
        // Find first executive card
        WebElement executiveCard = driver.findElement(By.className("executive-card"));
        WebElement offlineButton = executiveCard.findElement(By.xpath(".//button[text()='Desconectar']"));
        
        // Click offline button
        offlineButton.click();
        
        // Handle alert dialog
        Alert alert = driver.switchTo().alert();
        alert.sendKeys("Almuerzo");
        alert.accept();
        
        // Verify status changed
        WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(5));
        WebElement statusElement = wait.until(ExpectedConditions.presenceOfElementLocated(
            By.xpath(".//span[contains(@class, 'executive-status') and text()='OFFLINE']")));
        
        assertThat(statusElement).isNotNull();
    }
}
```

## 5. Performance Tests

### 5.1 Load Testing con JMeter
```xml
<!-- ticket-load-test.jmx -->
<TestPlan>
  <ThreadGroup>
    <stringProp name="ThreadGroup.num_threads">100</stringProp>
    <stringProp name="ThreadGroup.ramp_time">60</stringProp>
    <stringProp name="ThreadGroup.duration">300</stringProp>
    
    <HTTPSamplerProxy>
      <stringProp name="HTTPSampler.domain">localhost</stringProp>
      <stringProp name="HTTPSampler.port">8080</stringProp>
      <stringProp name="HTTPSampler.path">/api/tickets</stringProp>
      <stringProp name="HTTPSampler.method">POST</stringProp>
      <stringProp name="HTTPSampler.postBodyRaw">{
        "rut": "${__Random(10000000,99999999)}-${__Random(0,9)}",
        "queueType": "${__chooseRandom(CAJA,PERSONAL_BANKER,EMPRESAS,GERENCIA)}",
        "telefono": "+569${__Random(10000000,99999999)}"
      }</stringProp>
    </HTTPSamplerProxy>
    
    <ResponseAssertion>
      <stringProp name="Assertion.test_field">Assertion.response_code</stringProp>
      <stringProp name="Assertion.test_type">1</stringProp>
      <stringProp name="Assertion.test_string">201</stringProp>
    </ResponseAssertion>
  </ThreadGroup>
</TestPlan>
```

### 5.2 SQS Performance Tests
```java
// SqsPerformanceTest.java
@Test
void shouldHandleHighThroughputMessages() throws Exception {
    int messageCount = 1000;
    CountDownLatch latch = new CountDownLatch(messageCount);
    
    // Send messages concurrently
    ExecutorService executor = Executors.newFixedThreadPool(10);
    
    for (int i = 0; i < messageCount; i++) {
        final int messageId = i;
        executor.submit(() -> {
            try {
                NotificationEvent event = new NotificationEvent(
                    UUID.randomUUID(), "TICKET_CREATED", Map.of("id", messageId));
                sqsProducer.publishNotificationEvent(event);
                latch.countDown();
            } catch (Exception e) {
                log.error("Failed to send message {}", messageId, e);
            }
        });
    }
    
    // Wait for all messages to be sent
    boolean completed = latch.await(60, TimeUnit.SECONDS);
    assertThat(completed).isTrue();
    
    // Verify queue metrics
    GetQueueAttributesResponse attributes = sqsClient.getQueueAttributes(
        GetQueueAttributesRequest.builder()
            .queueUrl(queueUrl)
            .attributeNames(QueueAttributeName.APPROXIMATE_NUMBER_OF_MESSAGES)
            .build());
            
    int messagesInQueue = Integer.parseInt(
        attributes.attributes().get(QueueAttributeName.APPROXIMATE_NUMBER_OF_MESSAGES));
    assertThat(messagesInQueue).isLessThanOrEqualTo(messageCount);
}
```

## 6. Checklist de Readiness para Deploy

### 6.1 Functional Readiness
- [ ] Todos los unit tests pasan (>95% coverage)
- [ ] Todos los integration tests pasan
- [ ] E2E tests críticos pasan
- [ ] Performance tests cumplen SLA (< 3s creación ticket)
- [ ] Load testing soporta 25K tickets/día
- [ ] Validación Flyway migrations exitosa

### 6.2 Infrastructure Readiness
- [ ] LocalStack setup funciona correctamente
- [ ] Terraform scripts validados
- [ ] SQS queues creadas con configuración correcta
- [ ] IAM roles y policies configurados
- [ ] KMS keys para encriptación creados
- [ ] CloudWatch alarms configurados

### 6.3 Security Readiness
- [ ] OWASP dependency check sin vulnerabilidades críticas
- [ ] Secrets no hardcodeados en código
- [ ] Encriptación en tránsito y reposo configurada
- [ ] IAM least-privilege implementado
- [ ] VPC endpoints configurados

### 6.4 Operational Readiness
- [ ] Health checks implementados
- [ ] Métricas CloudWatch configuradas
- [ ] Alertas críticas configuradas
- [ ] Logs estructurados implementados
- [ ] Dashboard de monitoreo funcional
- [ ] Runbooks de troubleshooting creados

### 6.5 Business Readiness
- [ ] Todos los RF implementados y probados
- [ ] RNF validados (99.9% confiabilidad, < 3s latencia)
- [ ] Plantillas de mensajes Telegram aprobadas
- [ ] Flujo de negocio validado end-to-end
- [ ] Capacitación de usuarios completada

## 7. Comandos de Ejecución

### Desarrollo Local
```bash
# Levantar infraestructura local
docker-compose -f docker-compose.local.yml up -d

# Ejecutar tests unitarios
mvn test

# Ejecutar tests de integración
mvn test -Dspring.profiles.active=integration

# Ejecutar todos los tests
mvn verify

# Ejecutar con coverage
mvn clean verify jacoco:report
```

### CI/CD Pipeline
```bash
# Build y test en CI
mvn clean verify -Dspring.profiles.active=test

# Security scan
mvn org.owasp:dependency-check-maven:check

# Build Docker image
docker build -t ticketero:latest .

# Deploy to staging
terraform apply -var="environment=staging"
```

## 8. Criterios de Aceptación

### Performance
- Creación de ticket: < 3 segundos (p95)
- Envío de notificación: < 5 segundos (p95)
- Consulta de posición: < 1 segundo (p95)
- Dashboard update: cada 5 segundos

### Reliability
- 99.9% de mensajes entregados exitosamente
- 99.5% uptime durante horario de atención
- Recovery automático en < 5 minutos
- Sin pérdida de datos ante fallos

### Scalability
- Soportar 25,000+ tickets/día
- Auto-scaling basado en queue depth
- Throughput SQS: > 1000 mensajes/minuto
- Concurrent users: 100+ supervisores