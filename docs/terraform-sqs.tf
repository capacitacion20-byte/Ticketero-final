# main.tf - Terraform SQS Infrastructure
terraform {
  required_version = ">= 1.6"
  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "~> 5.0"
    }
  }
}

provider "aws" {
  region = var.aws_region
}

# Variables
variable "aws_region" {
  description = "AWS region"
  type        = string
  default     = "us-east-1"
}

variable "environment" {
  description = "Environment name"
  type        = string
  default     = "dev"
}

variable "project_name" {
  description = "Project name"
  type        = string
  default     = "ticketero"
}

# KMS Key for SQS Encryption
resource "aws_kms_key" "sqs_key" {
  description             = "KMS key for SQS encryption - ${var.project_name}"
  deletion_window_in_days = 7
  
  tags = {
    Name        = "${var.project_name}-sqs-key"
    Environment = var.environment
    Project     = var.project_name
  }
}

resource "aws_kms_alias" "sqs_key_alias" {
  name          = "alias/${var.project_name}-sqs"
  target_key_id = aws_kms_key.sqs_key.key_id
}

# Dead Letter Queue for Notifications
resource "aws_sqs_queue" "notifications_dlq" {
  name = "${var.project_name}-notifications-dlq"
  
  message_retention_seconds = 1209600  # 14 days
  
  kms_master_key_id = aws_kms_key.sqs_key.arn
  
  tags = {
    Name        = "${var.project_name}-notifications-dlq"
    Environment = var.environment
    Type        = "DLQ"
  }
}

# Main Notifications Queue (Standard)
resource "aws_sqs_queue" "notifications" {
  name = "${var.project_name}-notifications"
  
  # Message Configuration
  visibility_timeout_seconds = 30
  message_retention_seconds  = 1209600  # 14 days
  receive_wait_time_seconds  = 20       # Long polling
  
  # Encryption
  kms_master_key_id = aws_kms_key.sqs_key.arn
  
  # Dead Letter Queue Configuration
  redrive_policy = jsonencode({
    deadLetterTargetArn = aws_sqs_queue.notifications_dlq.arn
    maxReceiveCount     = 3
  })
  
  tags = {
    Name        = "${var.project_name}-notifications"
    Environment = var.environment
    Type        = "Standard"
  }
}

# Dead Letter Queue for Gerencia (FIFO)
resource "aws_sqs_queue" "gerencia_dlq" {
  name                        = "${var.project_name}-gerencia-dlq.fifo"
  fifo_queue                  = true
  content_based_deduplication = true
  
  message_retention_seconds = 1209600  # 14 days
  
  kms_master_key_id = aws_kms_key.sqs_key.arn
  
  tags = {
    Name        = "${var.project_name}-gerencia-dlq"
    Environment = var.environment
    Type        = "FIFO-DLQ"
  }
}

# Gerencia Events Queue (FIFO)
resource "aws_sqs_queue" "gerencia_events" {
  name                        = "${var.project_name}-gerencia-events.fifo"
  fifo_queue                  = true
  content_based_deduplication = true
  
  # FIFO Configuration
  deduplication_scope   = "messageGroup"
  fifo_throughput_limit = "perMessageGroupId"
  
  # Message Configuration
  visibility_timeout_seconds = 60
  message_retention_seconds  = 1209600  # 14 days
  receive_wait_time_seconds  = 20
  
  # Encryption
  kms_master_key_id = aws_kms_key.sqs_key.arn
  
  # Dead Letter Queue Configuration
  redrive_policy = jsonencode({
    deadLetterTargetArn = aws_sqs_queue.gerencia_dlq.arn
    maxReceiveCount     = 3
  })
  
  tags = {
    Name        = "${var.project_name}-gerencia-events"
    Environment = var.environment
    Type        = "FIFO"
  }
}

# IAM Role for ECS Task
resource "aws_iam_role" "ecs_task_role" {
  name = "${var.project_name}-ecs-task-role"
  
  assume_role_policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      {
        Action = "sts:AssumeRole"
        Effect = "Allow"
        Principal = {
          Service = "ecs-tasks.amazonaws.com"
        }
      }
    ]
  })
  
  tags = {
    Name        = "${var.project_name}-ecs-task-role"
    Environment = var.environment
  }
}

# IAM Policy for SQS Access
resource "aws_iam_policy" "sqs_policy" {
  name        = "${var.project_name}-sqs-policy"
  description = "Policy for SQS access"
  
  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      {
        Effect = "Allow"
        Action = [
          "sqs:SendMessage",
          "sqs:ReceiveMessage",
          "sqs:DeleteMessage",
          "sqs:DeleteMessageBatch",
          "sqs:ChangeMessageVisibility",
          "sqs:GetQueueAttributes",
          "sqs:GetQueueUrl"
        ]
        Resource = [
          aws_sqs_queue.notifications.arn,
          aws_sqs_queue.gerencia_events.arn,
          aws_sqs_queue.notifications_dlq.arn,
          aws_sqs_queue.gerencia_dlq.arn
        ]
      },
      {
        Effect = "Allow"
        Action = [
          "kms:Decrypt",
          "kms:GenerateDataKey"
        ]
        Resource = aws_kms_key.sqs_key.arn
      }
    ]
  })
}

# Attach Policy to Role
resource "aws_iam_role_policy_attachment" "ecs_sqs_policy" {
  role       = aws_iam_role.ecs_task_role.name
  policy_arn = aws_iam_policy.sqs_policy.arn
}

# CloudWatch Alarms
resource "aws_cloudwatch_metric_alarm" "notifications_queue_depth" {
  alarm_name          = "${var.project_name}-notifications-queue-depth"
  comparison_operator = "GreaterThanThreshold"
  evaluation_periods  = "2"
  metric_name         = "ApproximateNumberOfMessages"
  namespace           = "AWS/SQS"
  period              = "300"
  statistic           = "Average"
  threshold           = "100"
  alarm_description   = "This metric monitors notifications queue depth"
  
  dimensions = {
    QueueName = aws_sqs_queue.notifications.name
  }
  
  tags = {
    Name        = "${var.project_name}-notifications-queue-depth"
    Environment = var.environment
  }
}

resource "aws_cloudwatch_metric_alarm" "dlq_messages_present" {
  alarm_name          = "${var.project_name}-dlq-messages-present"
  comparison_operator = "GreaterThanThreshold"
  evaluation_periods  = "1"
  metric_name         = "ApproximateNumberOfMessages"
  namespace           = "AWS/SQS"
  period              = "300"
  statistic           = "Average"
  threshold           = "0"
  alarm_description   = "This metric monitors DLQ for failed messages"
  
  dimensions = {
    QueueName = aws_sqs_queue.notifications_dlq.name
  }
  
  tags = {
    Name        = "${var.project_name}-dlq-messages-present"
    Environment = var.environment
  }
}

# Outputs
output "notifications_queue_url" {
  description = "URL of the notifications SQS queue"
  value       = aws_sqs_queue.notifications.url
}

output "gerencia_queue_url" {
  description = "URL of the gerencia FIFO SQS queue"
  value       = aws_sqs_queue.gerencia_events.url
}

output "notifications_dlq_url" {
  description = "URL of the notifications DLQ"
  value       = aws_sqs_queue.notifications_dlq.url
}

output "ecs_task_role_arn" {
  description = "ARN of the ECS task role"
  value       = aws_iam_role.ecs_task_role.arn
}

output "kms_key_id" {
  description = "ID of the KMS key for SQS encryption"
  value       = aws_kms_key.sqs_key.key_id
}