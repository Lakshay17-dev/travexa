# Travexa

Travexa is a collaborative travel planning and expense management platform.

## Core Features
- User registration and authentication
- Collaborative trip planning
- Trip invitations and member management
- Shared itineraries and document management
- Expense splitting and settlement tracking
- Event-driven communication using Apache Kafka

## Technology Stack
- Java 25
- Spring Boot
- Spring Cloud
- PostgreSQL 17
- Apache Kafka 4
- Docker Compose
- Spring AI (planned after core implementation)

## Local Infrastructure
| Service | Address |
|---|---|
| PostgreSQL | localhost:5432 |
| Kafka | localhost:9092 |
| Mailpit UI | http://localhost:8025 |
| Mailpit SMTP | localhost:1025 |

## Development
Start infrastructure: `docker compose up -d`

Stop infrastructure: `docker compose down`

Check services: `docker compose ps`

## Security
Local credentials are stored in `.env`, which must never be committed.
