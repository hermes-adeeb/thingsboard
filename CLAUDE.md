# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

ThingsBoard is an open-source IoT platform (Java 17 + Angular) for device management, data collection, processing, and visualization. It uses a multi-module Maven build with Spring Boot on the backend and Angular on the frontend.

## Build Commands

```bash
# Full build (skip tests, skip packaging artifacts)
MAVEN_OPTS="-Xmx1024m" NODE_OPTIONS="--max_old_space_size=4096" \
  mvn -T6 clean install -DskipTests -Dpkg.skip=true

# Build a specific module (e.g., dao)
mvn clean install -pl dao -DskipTests -Dpkg.skip=true

# Build backend only (skip UI)
mvn clean install -DskipTests -Dpkg.skip=true -pl '!ui-ngx'

# License headers (required before commit)
mvn license:format
```

## Running Tests

```bash
# Set memory limits first
export MAVEN_OPTS="-Xmx1024m"
export NODE_OPTIONS="--max_old_space_size=4096"
export SUREFIRE_JAVA_OPTS="-Xmx1200m -Xss256k -XX:+ExitOnOutOfMemoryError"

# Run tests for a specific module
mvn test -pl dao

# Run a single test class
mvn test -pl application -Dtest=org.thingsboard.server.controller.DeviceControllerTest

# Run a single test method
mvn test -pl application -Dtest='DeviceControllerTest#testFindDeviceById'

# Run dao tests in parallel
mvn test -pl dao -Dparallel=packages -DforkCount=4

# Application tests use -Dsurefire.rerunFailingTestsCount=2 for flaky test handling
```

Tests require Docker (Testcontainers). If tests fail with Docker API version errors, set `"min-api-version": "1.32"` in Docker's `daemon.json`.

### Testing Frameworks

JUnit 4 (via vintage engine) + JUnit 5, Mockito, Testcontainers, Awaitility. Application module tests use `-Dsurefire.rerunFailingTestsCount=2` and `-Dsurefire.failOnFlakeCount=5` for flaky test handling.

## Running the Application

**Backend** (Spring Boot on port 8080):
Run `ThingsboardServerApplication` in the `application` module. Config is in `application/src/main/resources/thingsboard.yml`.

**Frontend** (Angular dev server on port 4200, proxies API to localhost:8080):
```bash
cd ui-ngx
yarn start
```

## Architecture

### Maven Module Structure

- **`common/`** — Shared libraries used across the platform:
  - `data` — Domain model POJOs (Device, Dashboard, Tenant, etc.)
  - `dao-api` — DAO interfaces
  - `transport` — Transport-layer abstractions (MQTT, CoAP, HTTP, LwM2M, SNMP)
  - `queue` — Message queue abstraction (Kafka, in-memory, etc.)
  - `message` — Internal messaging types
  - `actor` — Actor system framework
  - `cluster-api`, `discovery-api` — Cluster communication and service discovery
  - `edge-api` — Edge synchronization API
  - `proto` — Protobuf definitions for inter-service communication
  - `script` — Script engine (JS/TBEL) evaluation
  - `cache` — Caching abstractions
- **`dao/`** — Data access layer (JPA/Cassandra implementations, SQL migrations)
- **`application/`** — Main Spring Boot application (REST controllers, services, actors, security)
- **`rule-engine/`** — Rule engine API and built-in rule nodes
- **`transport/`** — Protocol-specific transport microservices (MQTT, CoAP, HTTP, LwM2M, SNMP)
- **`edqs/`** — Entity Data Query Service
- **`ui-ngx/`** — Angular frontend (Angular Material, Leaflet maps)
- **`msa/`** — Microservice architecture packaging (Docker, JS executor, web UI, version control executor)
- **`rest-client/`** — Java REST API client library
- **`monitoring/`** — Platform monitoring utilities
- **`netty-mqtt/`** — Custom Netty-based MQTT codec
- **`tools/`** — Development and migration tools

### Key Architectural Patterns

- **Actor System**: The platform uses a custom actor system (`common/actor`) for concurrent message processing. Device actors, tenant actors, and rule engine actors handle device connectivity, rule chain execution, and state management.
- **Rule Engine**: Data flows through configurable rule chains. Rule nodes (in `rule-engine/rule-engine-components`) process messages, transform data, and trigger actions. The rule engine API is in `rule-engine/rule-engine-api`.
- **Multi-tenancy**: All entities are scoped to tenants. The data model, security, and APIs enforce tenant isolation.
- **Transport Layer**: Each protocol (MQTT, CoAP, HTTP, LwM2M, SNMP) has a transport adapter in `transport/` that converts protocol-specific messages into the internal message format (`common/transport`).
- **Queue Abstraction**: Inter-service communication uses a pluggable queue (`common/queue`) with Kafka as the primary production implementation.
- **DAO Layer**: `common/dao-api` defines interfaces; `dao/` provides JPA (PostgreSQL) and Cassandra implementations. SQL migrations live in `dao/`.

### Frontend (ui-ngx)

Angular 20 app using Angular Material and Tailwind CSS. The dev server proxies `/api` and `/api/ws` to `localhost:8080` (configured in `proxy.conf.js`). Lint with `yarn lint` from `ui-ngx/`.

## Code Conventions

- **Lombok** is used project-wide (`lombok.config` at root, with `config.stopbubbling = true`). `@Data`, `@Slf4j`, `@RequiredArgsConstructor` are common. `@Lazy` is configured as a copyable annotation.
- **License headers** are enforced by `license-maven-plugin`. Run `mvn license:format` to auto-apply.
- **Protobuf** definitions are in `common/proto/`. Regenerate with `./build_proto.sh`.
- **Spring stereotypes**: New services must use the ThingsBoard-specific annotations (`@TbCoreComponent`, `@TbRuleEngineComponent`, `@TbTransportComponent`, etc.) instead of plain `@Component`.
- **REST API changes**: New REST endpoints require updating the `rest-client/` module.
- Use `-Dpkg.skip=true` during development to skip .deb/.rpm/.zip packaging (significant build time savings).
- The `build.sh` script runs `license:format` + `mvn install` with proper memory flags and optional project filtering (e.g., `./build.sh msa/web-ui`).
