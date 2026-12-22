
<div align="center">
  <h1>🛍️ Catalogue Service API</h1>
  <p><strong>An e-commerce catalogue management microservice</strong></p>
</div>

<p align="center">
  <a href="https://spring.io/projects/spring-boot">
    <img src="https://img.shields.io/badge/Spring%20Boot-3.5.6-brightgreen" alt="Spring Boot" />
  </a>
  &nbsp;
  <a href="https://www.oracle.com/java/technologies/javase/jdk21-archive-downloads.html">
    <img src="https://img.shields.io/badge/Java-21-blue" alt="Java" />
  </a>
  &nbsp;
  <a href="https://www.mysql.com/">
    <img src="https://img.shields.io/badge/MySQL-8.x-orange" alt="MySQL" />
  </a>
  &nbsp;
  <a href="https://springdoc.org/">
    <img src="https://img.shields.io/badge/OpenAPI-3.0-green" alt="OpenAPI" />
  </a>
  &nbsp;
  <a href="LICENSE">
    <img src="https://img.shields.io/badge/License-MIT-yellow" alt="License: MIT" />
  </a>
</p>

---

## Table of Contents

* [Quick Summary](#quick-summary)
* [Overview](#overview)
* [Key Features](#key-features)

  * [Architecture & Design](#architecture--design)
  * [Data Integrity & Reliability](#data-integrity--reliability)
  * [API & Observability](#api--observability)
* [Tech Stack](#tech-stack)
* [Architecture](#architecture)
* [Quick Start](#quick-start)
* [Access URLs](#access-urls)
* [API Documentation (Swagger)](#api-documentation-swagger)
* [Monitoring (Actuator)](#monitoring-actuator)
* [Database Schema](#database-schema)
* [Testing](#testing)
* [Configuration](#configuration)
* [Deployment](#deployment)
* [Project Status](#project-status)
* [Contributing](#contributing)
* [Author](#author)
* [License](#license)

---

## Quick Summary

* Designed using **Clean Architecture & DDD**
* Supports **Categories, Products, Inventory, Pricing**
* Uses **ACID transactions** and **global exception handling**
* Optional **OpenAPI** documentation
* Health monitoring via **Spring Boot Actuator**

---

## Overview

The **Catalogue Service** exposes REST APIs to manage an e-commerce catalogue with a strong focus on **separation of concerns**, **transaction safety**, and **maintainable code**.

### Core Capabilities

* Category management
* Product lifecycle (create, update, activate/deactivate)
* Inventory management with reservation & release
* Pricing with history tracking
* Bulk import support

---

## Key Features

### Architecture & Design

* Layered architecture (Controller → Service → Repository)
* Domain-Driven Design (aggregate roots & value objects)
* DTO-based API contracts
* Factory methods for entity creation
* Centralized exception handling

### Data Integrity & Reliability

* ACID transactions using `@Transactional`
* Database constraints
* Input validation with Jakarta Bean Validation
* Batch rollback and duplicate detection

### API & Observability

* OpenAPI 3.0 + Swagger UI
* RESTful API design
* Spring Boot Actuator for health monitoring
* Structured logging with SLF4J

---

## Tech Stack


| **Layer** | **Technology** |
|------------|----------------|
| Framework | Spring Boot 3.5.6 (built on Spring Framework 6.2.x) |
| Language | Java 21.0.8 2025-07-15 LTS |
| ORM | Spring Data JPA (Hibernate ORM 6.x) |
| Database | MySQL Community Server 8.0.44 (GPL) |
| Validation | Jakarta Bean Validation 3.0 |
| API Docs | Springdoc OpenAPI 2.8.12 (Swagger UI) |
| Logging | SLF4J + Logback |
| Utilities | Lombok |
| Build Tool | Apache Maven|
---

## Architecture

```
Controller → Service → Repository → Database
                 ↓
               DTOs
```
<img width="929" height="461" alt="image" src="https://github.com/user-attachments/assets/0667f87a-3389-4f0e-97f7-59af8725d9f9" />


**Domain Model**

* Category
* Product
* ProductInventory
* ProductPrice

**Transaction Strategy**

* Write operations: `@Transactional`
* Read operations: `readOnly = true`

## Quick Start

Use JDK 21 and an empty MySQL 8.4 database. Run `sh mvnw test` (Windows `mvnw.cmd test`) for the isolated H2 suite. No database account is needed for that suite.

Set the following environment variables for the service. Use a secret manager or an untracked shell session. Generate each bearer token independently with `openssl rand -hex 32`.

| Variable | Purpose |
|---|---|
| DB_URL | JDBC URL for the new database, for example `jdbc:mysql://localhost:3306/catalogue` |
| DB_USERNAME | Dedicated database user with migration privileges on this schema |
| DB_PASSWORD | Database password |
| CATALOGUE_READER_TOKEN | Read-only service credential |
| CATALOGUE_ADMIN_TOKEN | Separate read/write service credential |

Run `sh mvnw spring-boot:run`. Use HTTPS outside local development. Never embed either token in a frontend bundle. These shared service credentials do not identify individual users. Replace them with per-user authorization before direct browser access.

## Access URLs

```sh
curl http://localhost:8080/actuator/health
curl -H "Authorization: Bearer $CATALOGUE_READER_TOKEN" http://localhost:8080/products
```

## API Documentation (Swagger)

Set `API_DOCS_ENABLED=true` to enable authenticated OpenAPI access at `/v3/api-docs`. The UI also needs an authenticated proxy that supplies the header. Only health is public.

| Resource | Base path |
|---|---|
| Categories | `/api/categories` |
| Products | `/products` |
| Inventory | `/inventory` |
| Prices | `/prices` |
| Imports | `/bulk/import-json`, `/bulk/import-file` |

Changes to a price close the old interval and create a new price ID. Refresh the active price after a change. Product descriptions are required. Page sizes are limited to 100.

Imports accept up to 5,000 categories and 5,000 products per request. Multipart files are limited to 2 MB. Submit price and currency together or omit both. Quantities may be zero. Invalid request structure rejects the request. For valid requests categories run first, then products. Each batch commits independently. Duplicate rows are skipped. Review the returned errors even on HTTP 200. A failed batch contributes zero to the committed counts. Correct the data and retry.

## Monitoring (Actuator)

Use `GET /actuator/health` for readiness checks.

## Database Schema

Flyway creates `categories`, `products`, `product_inventory` and `product_prices`. Hibernate validates the result at startup. The unique open-price slot permits multiple historical rows. All dates are handled in UTC.

**Existing installations** must back up their database first. V1 targets an empty schema. Create a separate schema, migrate the data in foreign-key order, and verify row counts, unique category/name pairs, nonnegative stock and a single open price per product/currency before switching the connection. Preserve the old schema for rollback. Do not baseline an incompatible schema. Rotate any credentials previously committed to Git.

## Testing

The test profile uses H2 in MySQL mode. CI runs the same tests against a disposable MySQL 8.4 service. Tests write data. Never point test datasource overrides at a persistent database.

## Configuration

Production uses packaged environment placeholders. SQL logging and public API docs are disabled by default.

## Deployment

Run `sh mvnw clean verify` and deploy the executable JAR with the environment variables above. Limit request sizes at the gateway and keep database and bearer credentials out of logs.

## Project Status

**Version:** `0.0.1-SNAPSHOT`

---

## Contributing

1. Fork the repository
2. Create a feature branch
3. Commit your changes
4. Open a Pull Request

Copyright (c) 2024 Rohan Bansal

## Author

**Rohan Bansal**<br>
Email: [rohanbansalcse@gmail.com](mailto:rohanbansalcse@gmail.com)<br>
GitHub: [@RohanBansal01](https://github.com/RohanBansal01)<br>
LinkedIn: [Rohan Bansal](https://www.linkedin.com/in/rohan-likedin)

---

## License

This project is licensed under the **MIT License**.

---

⭐ **If you find this project useful, please give it a star!**

---






