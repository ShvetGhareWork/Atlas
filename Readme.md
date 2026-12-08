<div align="center">

# ⚡ Atlas

### A cloud-native **Inventory & Supply Chain Management Platform**
### built with a Java Spring Boot microservices architecture.

[![CI](https://github.com/shvetgharework/atlas/actions/workflows/ci.yml/badge.svg)](https://github.com/shvetgharework/atlas/actions)
[![Java](https://img.shields.io/badge/Java-17-orange?logo=openjdk)](https://openjdk.org/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.2.5-brightgreen?logo=springboot)](https://spring.io/projects/spring-boot)
[![Docker](https://img.shields.io/badge/Docker-Compose-blue?logo=docker)](https://www.docker.com/)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

</div>

[![Atlas System Demonstration](https://img.youtube.com/vi/tnuFeHwKyUg/maxresdefault.jpg)](https://youtu.be/tnuFeHwKyUg)

---

## 📖 Table of Contents

- [Overview](#-overview)
- [Architecture](#-architecture)
- [Services](#-services)
- [Tech Stack](#-tech-stack)
- [Getting Started](#-getting-started)
- [API Documentation](#-api-documentation)
- [Observability](#-observability)
- [Roadmap](#-roadmap)

---

## 🌐 Overview

**Atlas** is a distributed supply chain backend that handles the lifecycle of inventory, orders, authentication, and demand optimization — from stock management and JWT-secured API routing through to asynchronous order fulfilment and reorder threshold forecasting.

**Key design goals:**
- **Event-driven** — services communicate asynchronously via Apache Kafka (`order-created`, `inventory-reserved`, `inventory-reservation-failed`, `stock-alert`).
- **Observable** — every service is instrumented with distributed tracing (Zipkin) and metrics (Prometheus + Grafana).
- **Resilient** — Spring Cloud Gateway handles routing and JWT validation, Netflix Eureka provides service discovery, and Resilience4j circuit breakers protect synchronous inventory checks.

---

## 🏛️ Architecture

```
                          ┌─────────────────────────────────────┐
                          │           Client (HTTP/REST)          │
                          └──────────────────┬──────────────────┘
                                             │
                          ┌──────────────────▼──────────────────┐
                          │         API Gateway (Port 8080)       │
                          │   Spring Cloud Gateway + JWT Filter   │
                          └──────────────────┬──────────────────┘
                                             │
       ┌─────────────────────────────┬───────┴──────────────────────┬────────────────────────┐
       │                             │                              │                        │
┌──────▼──────────────┐       ┌──────▼──────────────┐       ┌───────▼─────────────┐  ┌───────▼─────────────┐
│  Identity Service   │       │    Order Service    │       │  Inventory Service  │  │  AI Optimizer Svc.  │
│     (Port 8082)     │       │     (Port 8081)     │       │     (Port 8083)     │  │     (Port 8085)     │
│ JWT·Spring Security │       │  Orders·Resilience4j│       │  Stock·OptimisticLk │  │ Allocation·Reorder  │
└──────┬──────────────┘       └──────┬──────────────┘       └───────┬─────────────┘  └───────┬─────────────┘
       │                             │                              │                        │
       │               ┌─────────────▼──────────────────────────────┴────────────────────────┘
       │               │         Apache Kafka (Event Bus — 2-broker HA cluster)
       │               │   Topics: order-created · inventory-reserved
       │               │           inventory-reservation-failed · stock-alert
       │               └───────────────────────────────────┐
       │                                                   │
┌──────▼──────────────┐                         ┌──────────▼──────────┐
│ PostgreSQL (Identity│                         │ PostgreSQL (Orders  │
│   & Redis Tokens)   │                         │   & Inventory)      │
└─────────────────────┘                         │ Redis (Stock Cache) │
                                                └─────────────────────┘

  ┌─────────────────────────────────────────────────────────────────────────────────────────────────┐
  │                                  Infrastructure & Observability                                 │
  │               Discovery Server (Eureka) · Zipkin (Tracing) · Prometheus · Grafana               │
  └─────────────────────────────────────────────────────────────────────────────────────────────────┘
```

---

## 🧩 Services

| Service | Port | Responsibility |
|---|---|---|
| **`api-gateway`** | `8080` | Single entry point. Routes `/api/**` requests, validates JWTs (`JwtAuthenticationFilter`), and forwards `X-Auth-Username` downstream. |
| **`order-service`** | `8081` | Creates, lists, tracks, and cancels orders. Performs Resilience4j-protected stock checks against `inventory-service` and publishes `order-created` events. |
| **`identity-service`** | `8082` | User registration, login, JWT issuance/validation, and Redis-backed token revocation (`/auth/logout`). |
| **`inventory-service`** | `8083` | Manages product stock, warehouses, and reorder thresholds with optimistic locking (`@Version`), Redis caching, and atomic multi-item Kafka reservation. |
| **`ai-optimizer-service`** | `8085` | Computes dynamic safety stock & reorder points, optimizes multi-warehouse allocation by shipping cost, and tracks product demand from Kafka events. |
| **`discovery-server`** | `8761` | Netflix Eureka service registry for dynamic service discovery. |
| **`common-library`** | `—` | Shared Maven library containing Kafka event contracts (`com.atlas.common.events`) and standardized exceptions (`GlobalExceptionHandler`). |

---

## 🛠️ Tech Stack

| Category | Technology |
|---|---|
| **Language** | Java 17 |
| **Framework** | Spring Boot 3.2.5, Spring Cloud 2023.0.1 |
| **API Gateway** | Spring Cloud Gateway |
| **Service Discovery** | Netflix Eureka |
| **Messaging** | Apache Kafka + Zookeeper |
| **Databases** | PostgreSQL 15 (per service) |
| **Caching & Revocation** | Redis 7.2 |
| **Security** | Spring Security, JJWT (HS256) |
| **Resilience** | Resilience4j Circuit Breaker |
| **Distributed Tracing** | Micrometer Tracing (Brave) + Zipkin |
| **Metrics & Dashboards** | Micrometer + Prometheus + Grafana |
| **Containerisation** | Docker, Docker Compose |
| **Build Tool** | Apache Maven (multi-module reactor) |
| **API Docs** | Springdoc OpenAPI (Swagger UI) |

---

## 🚀 Getting Started

### Prerequisites

- [Docker Desktop](https://www.docker.com/products/docker-desktop/) (v24+)
- [Java 17+](https://adoptium.net/)
- [Maven 3.9+](https://maven.apache.org/)

### 1. Clone the repository

```bash
git clone https://github.com/YOUR_USERNAME/atlas.git
cd atlas/atlas-platform
```

### 2. Build and test locally

```bash
mvn -B clean test
```

### 3. Start the entire platform

From `atlas-platform/`, boot all services, databases, Kafka brokers, Redis, and the observability stack:

```bash
docker-compose up -d --build
```

> ⏳ First boot takes ~90 seconds while images build and services register with Eureka. Monitor startup with `docker-compose logs -f`.

### 4. Verify running containers

```bash
docker-compose ps
```

### Service URLs

| Service | URL |
|---|---|
| API Gateway | http://localhost:8080 |
| Eureka Dashboard | http://localhost:8761 |
| Swagger UI (Order Service) | http://localhost:8081/swagger-ui.html |
| Swagger UI (Identity Service) | http://localhost:8082/swagger-ui.html |
| Swagger UI (Inventory Service) | http://localhost:8083/swagger-ui.html |
| Swagger UI (AI Optimizer) | http://localhost:8085/swagger-ui.html |
| Grafana | http://localhost:3000 (`admin` / `admin`) |
| Zipkin | http://localhost:9411 |
| Prometheus | http://localhost:9090 |

### Shutting down

```bash
docker-compose down          # Stop containers, keep volumes
docker-compose down -v       # Stop containers AND wipe all data
```

---

## 📚 API Documentation

All external requests should go through the **API Gateway** on port `8080`. Protected routes (`/api/orders/**`, `/api/inventory/**`, `/api/optimizer/**`) require a valid `Authorization: Bearer <token>` header.

### 1. Register & Login

```bash
curl -X POST http://localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{ "username": "alice", "email": "alice@example.com", "password": "password123" }'

curl -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{ "username": "alice", "password": "password123" }'
```

### 2. Manage Inventory

```bash
curl -X POST http://localhost:8080/api/inventory \
  -H "Authorization: Bearer <token>" \
  -H "Content-Type: application/json" \
  -d '{
    "productId": "WH-1042",
    "quantity": 250,
    "warehouseId": "WH-MUMBAI-01",
    "reorderThreshold": 20
  }'
```

### 3. Place an Order

```bash
curl -X POST http://localhost:8080/api/orders \
  -H "Authorization: Bearer <token>" \
  -H "Content-Type: application/json" \
  -d '{
    "orderLineItemsDtoList": [
      { "productId": "WH-1042", "skuCode": "WH-1042", "price": 49.99, "quantity": 10 }
    ]
  }'
```

### 4. AI Optimizer Endpoints

```bash
curl -X POST http://localhost:8080/api/optimizer/reorder-threshold \
  -H "Authorization: Bearer <token>" \
  -H "Content-Type: application/json" \
  -d '{
    "productId": "WH-1042",
    "averageDailyDemand": 12.0,
    "demandStdDev": 3.5,
    "leadTimeDays": 5,
    "serviceLevelZScore": 1.65
  }'
```

---

## 📊 Observability

- **Distributed Tracing (Zipkin)**: Every request generates a trace ID propagated across `api-gateway` and downstream services (`http://localhost:9411`).
- **Metrics (Prometheus + Grafana)**: Prometheus scrapes `/actuator/prometheus` from all 5 application services (`prometheus.yml`).

---

## 🗺️ Roadmap

- [x] Core microservices (`identity-service`, `inventory-service`, `order-service`, `api-gateway`, `discovery-server`)
- [x] Event-driven architecture via Apache Kafka
- [x] Full observability stack (Zipkin, Prometheus, Grafana)
- [x] Circuit breaker pattern with Resilience4j
- [x] Global exception handling with standardised `ErrorResponse` (`common-library`)
- [x] AI Optimizer Service (`ai-optimizer-service`) for reorder thresholds, allocation, and demand stats
- [x] OpenAPI / Swagger UI documentation
- [x] GitHub Actions CI pipeline (`.github/workflows/ci.yml`)
- [x] Unit tests across services
- [ ] Pre-built Grafana dashboard JSON provisioning (`/grafana/dashboards`)
- [ ] Notification service (email / webhook alerts on `stock-alert` events)

---

## 📄 License

This project is licensed under the MIT License. See [LICENSE](LICENSE) for details.
