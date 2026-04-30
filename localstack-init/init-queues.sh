#!/bin/bash
echo ">>> Creating SQS queues..."

# DLQ zuerst anlegen
awslocal sqs create-queue \
  --queue-name pricing-dlq \
  --region eu-central-1

# Hauptqueue mit Redrive Policy auf DLQ
DLQ_ARN=$(awslocal sqs get-queue-attributes \
  --queue-url http://localhost:4566/000000000000/pricing-dlq \
  --attribute-names QueueArn \
  --query 'Attributes.QueueArn' \
  --output text)

awslocal sqs create-queue \
  --queue-name pricing-queue \
  --attributes "{\"RedrivePolicy\":\"{\\\"deadLetterTargetArn\\\":\\\"$DLQ_ARN\\\",\\\"maxReceiveCount\\\":\\\"2\\\"}\"}" \
  --region eu-central-1

echo ">>> SQS queues created:"
awslocal sqs list-queues
