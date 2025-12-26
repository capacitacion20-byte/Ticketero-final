#!/bin/bash

# Bootstrap CDK usando AWS CLI directamente
ACCOUNT_ID=578454565140
REGION=us-east-1

echo "🚀 Bootstrapping CDK para Account: $ACCOUNT_ID, Region: $REGION"

# 1. Crear bucket S3 para CDK assets
aws s3 mb s3://cdk-hnb659fds-assets-$ACCOUNT_ID-$REGION --region $REGION

# 2. Crear roles IAM necesarios
aws iam create-role --role-name cdk-hnb659fds-cfn-exec-role-$ACCOUNT_ID-$REGION \
  --assume-role-policy-document '{
    "Version": "2012-10-17",
    "Statement": [
      {
        "Effect": "Allow",
        "Principal": {
          "Service": "cloudformation.amazonaws.com"
        },
        "Action": "sts:AssumeRole"
      }
    ]
  }'

# 3. Attach policy
aws iam attach-role-policy \
  --role-name cdk-hnb659fds-cfn-exec-role-$ACCOUNT_ID-$REGION \
  --policy-arn arn:aws:iam::aws:policy/AdministratorAccess

echo "✅ Bootstrap completado"