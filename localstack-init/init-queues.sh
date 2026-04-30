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

echo ">>> Creating DynamoDB tables..."

# Tabelle für Idempotenz — speichert bereits verarbeitete messageIds
awslocal dynamodb create-table \
  --table-name processed-messages \
  --attribute-definitions AttributeName=messageId,AttributeType=S \
  --key-schema AttributeName=messageId,KeyType=HASH \
  --billing-mode PAY_PER_REQUEST \
  --region eu-central-1

# Tabelle für Pricing-Ergebnisse — speichert letzte bekannte Preise
awslocal dynamodb create-table \
  --table-name pricing-results \
  --attribute-definitions AttributeName=instrumentKey,AttributeType=S \
  --key-schema AttributeName=instrumentKey,KeyType=HASH \
  --billing-mode PAY_PER_REQUEST \
  --region eu-central-1

echo ">>> DynamoDB tables created:"
awslocal dynamodb list-tables

echo ">>> Initialisation complete."
