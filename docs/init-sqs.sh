#!/bin/bash
# init-sqs.sh - Initialize SQS queues and resources

echo "🚀 Initializing LocalStack resources for Ticketero..."

# Wait for LocalStack to be ready
echo "⏳ Waiting for LocalStack to be ready..."
until curl -s http://localhost:4566/_localstack/health | grep -q '"sqs": "available"'; do
  sleep 2
done

echo "✅ LocalStack is ready!"

# Create KMS Key for SQS encryption
echo "🔐 Creating KMS key for SQS encryption..."
KMS_KEY_ID=$(awslocal kms create-key \
  --description "Ticketero SQS encryption key" \
  --query 'KeyMetadata.KeyId' \
  --output text)

echo "✅ KMS Key created: $KMS_KEY_ID"

# Create KMS Alias
awslocal kms create-alias \
  --alias-name alias/ticketero-sqs \
  --target-key-id $KMS_KEY_ID

echo "✅ KMS Alias created: alias/ticketero-sqs"

# Create Dead Letter Queue for Notifications
echo "📬 Creating notifications DLQ..."
awslocal sqs create-queue \
  --queue-name notifications-dlq \
  --attributes '{
    "MessageRetentionPeriod": "1209600",
    "KmsMasterKeyId": "'$KMS_KEY_ID'"
  }'

# Get DLQ ARN
DLQ_ARN=$(awslocal sqs get-queue-attributes \
  --queue-url http://localhost:4566/000000000000/notifications-dlq \
  --attribute-names QueueArn \
  --query 'Attributes.QueueArn' \
  --output text)

echo "✅ Notifications DLQ created: $DLQ_ARN"

# Create Main Notifications Queue (Standard)
echo "📬 Creating notifications queue..."
awslocal sqs create-queue \
  --queue-name ticket-notifications \
  --attributes '{
    "VisibilityTimeoutSeconds": "30",
    "MessageRetentionPeriod": "1209600",
    "ReceiveMessageWaitTimeSeconds": "20",
    "KmsMasterKeyId": "'$KMS_KEY_ID'",
    "RedrivePolicy": "{\"deadLetterTargetArn\":\"'$DLQ_ARN'\",\"maxReceiveCount\":3}"
  }'

echo "✅ Notifications queue created"

# Create Gerencia DLQ (FIFO)
echo "📬 Creating gerencia DLQ (FIFO)..."
awslocal sqs create-queue \
  --queue-name gerencia-dlq.fifo \
  --attributes '{
    "FifoQueue": "true",
    "ContentBasedDeduplication": "true",
    "MessageRetentionPeriod": "1209600",
    "KmsMasterKeyId": "'$KMS_KEY_ID'"
  }'

# Get Gerencia DLQ ARN
GERENCIA_DLQ_ARN=$(awslocal sqs get-queue-attributes \
  --queue-url http://localhost:4566/000000000000/gerencia-dlq.fifo \
  --attribute-names QueueArn \
  --query 'Attributes.QueueArn' \
  --output text)

echo "✅ Gerencia DLQ created: $GERENCIA_DLQ_ARN"

# Create Gerencia Events Queue (FIFO)
echo "📬 Creating gerencia events queue (FIFO)..."
awslocal sqs create-queue \
  --queue-name gerencia-events.fifo \
  --attributes '{
    "FifoQueue": "true",
    "ContentBasedDeduplication": "true",
    "DeduplicationScope": "messageGroup",
    "FifoThroughputLimit": "perMessageGroupId",
    "VisibilityTimeoutSeconds": "60",
    "MessageRetentionPeriod": "1209600",
    "ReceiveMessageWaitTimeSeconds": "20",
    "KmsMasterKeyId": "'$KMS_KEY_ID'",
    "RedrivePolicy": "{\"deadLetterTargetArn\":\"'$GERENCIA_DLQ_ARN'\",\"maxReceiveCount\":3}"
  }'

echo "✅ Gerencia events queue created"

# Create IAM Role for ECS Task
echo "🔐 Creating IAM role for ECS task..."
awslocal iam create-role \
  --role-name ticketero-ecs-task-role \
  --assume-role-policy-document '{
    "Version": "2012-10-17",
    "Statement": [
      {
        "Effect": "Allow",
        "Principal": {
          "Service": "ecs-tasks.amazonaws.com"
        },
        "Action": "sts:AssumeRole"
      }
    ]
  }'

# Create IAM Policy for SQS access
echo "🔐 Creating IAM policy for SQS access..."
awslocal iam create-policy \
  --policy-name ticketero-sqs-policy \
  --policy-document '{
    "Version": "2012-10-17",
    "Statement": [
      {
        "Effect": "Allow",
        "Action": [
          "sqs:SendMessage",
          "sqs:ReceiveMessage",
          "sqs:DeleteMessage",
          "sqs:DeleteMessageBatch",
          "sqs:ChangeMessageVisibility",
          "sqs:GetQueueAttributes",
          "sqs:GetQueueUrl"
        ],
        "Resource": "*"
      },
      {
        "Effect": "Allow",
        "Action": [
          "kms:Decrypt",
          "kms:GenerateDataKey"
        ],
        "Resource": "*"
      }
    ]
  }'

# Attach policy to role
awslocal iam attach-role-policy \
  --role-name ticketero-ecs-task-role \
  --policy-arn arn:aws:iam::000000000000:policy/ticketero-sqs-policy

echo "✅ IAM role and policy created"

# List created resources
echo "📋 Created resources:"
echo "  🔑 KMS Key: $KMS_KEY_ID"
echo "  📬 Notifications Queue: http://localhost:4566/000000000000/ticket-notifications"
echo "  📬 Notifications DLQ: http://localhost:4566/000000000000/notifications-dlq"
echo "  📬 Gerencia Queue: http://localhost:4566/000000000000/gerencia-events.fifo"
echo "  📬 Gerencia DLQ: http://localhost:4566/000000000000/gerencia-dlq.fifo"
echo "  🔐 IAM Role: ticketero-ecs-task-role"

echo "🎉 LocalStack initialization completed successfully!"

# Test message sending
echo "🧪 Testing message sending..."
awslocal sqs send-message \
  --queue-url http://localhost:4566/000000000000/ticket-notifications \
  --message-body '{"eventType":"TICKET_CREATED","ticketId":"test-123","payload":{"numero":"C01"}}' \
  --message-attributes 'EventType={StringValue=TICKET_CREATED,DataType=String}'

echo "✅ Test message sent successfully!"

echo "🚀 LocalStack is ready for development!"