# Smart API Rate Limiting & Abuse Detection System

[![Java](https://img.shields.io/badge/Java-17%2B-orange.svg)](https://www.oracle.com/java/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.2.5-brightgreen.svg)](https://spring.io/projects/spring-boot)
[![Redis](https://img.shields.io/badge/Redis-7.0-red.svg)](https://redis.io/)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-15-blue.svg)](https://www.postgresql.org/)
[![Docker](https://img.shields.io/badge/Docker-Compose-2496ED.svg)](https://www.docker.com/)

A production-grade, distributed backend middleware system built with **Spring Boot 3**, **Spring Security**, **Redis**, and **PostgreSQL**. The system inspects incoming client traffic, enforces role-based and IP-based rate limits, dynamically detects behavioral anomalies, calculates real-time risk scores, isolates abusive clients, and exposes comprehensive admin monitoring APIs.

---

## 1. System Architecture

```
Client Traffic (Web / Mobile / Bot)
       │
       ▼
+-------------------------------------------------------------------------+
|                  JwtAuthenticationFilter                                |
|  - Extracts Bearer Token & authenticates SecurityContext                |
+-------------------------------------------------------------------------+
       │
       ▼
+-------------------------------------------------------------------------+
|                      RateLimitFilter                                    |
|  1. Checks Redis Temporary Blacklist (blocked:user / blocked:ip)        |
|  2. Evaluates Atomic Rate Limits via Redis Lua Script                   |
|  3. Attaches HTTP Rate Limit Headers (X-RateLimit-*)                    |
|  4. Triggers AbuseDetection Engine & Risk Scoring                       |
+-------------------------------------------------------------------------+
       │
       ├─────────────────────────────────┬────────────────────────────────┐
       ▼                                 ▼                                ▼
[ 200 OK ]                     [ 429 Too Many Requests ]        [ 403 Forbidden ]
Passes to REST Controllers     Rate Limit Exceeded              Entity Blocked / Invalid Role
       │                                 │                                │
       └─────────────────────────────────┴────────────────────────────────┘
                                         │ (Async Log)
                                         ▼
                            +--------------------------+
                            |  PostgreSQL Database     |
                            | (logs, violations, audit)|
                            +--------------------------+
```

---

## 2. Core Capabilities & Features

* **Stateless JWT Authentication**: Secure user registration and login with BCrypt password hashing (cost factor 12) and cryptographically signed JWT bearer tokens.
* **Distributed Atomic Rate Limiting**: Shared in-memory counters in Redis powered by single-threaded Lua script executions (`INCR` + `EXPIRE` + `TTL`), eliminating race conditions across load-balanced application nodes.
* **Role-Based Quotas**:
  * `USER`: 100 requests / minute
  * `PREMIUM_USER`: 500 requests / minute
  * `ADMIN`: 10,000 requests / minute (Unlimited)
  * `IP Threshold`: 200 requests / minute
* **Behavioral Abuse Detection**: Detects excessive request bursts (>20 reqs/5s), endpoint scanning (`/api/admin`, `/config`, `/debug`), repeated authentication failures, and elevated HTTP 4xx/5xx error rates.
* **Dynamic Risk Scoring (0–100 Scale)**:
  * `0–29`: SAFE
  * `30–59`: SUSPICIOUS
  * `60–79`: HIGH RISK
  * `80+`: BLOCKED (Automated 15-minute Redis isolation)
* **Administrative Operations**: Full management APIs (`/api/admin/*`) for user/IP blocking/unblocking, dynamic rate limit adjustments, request logs inspection, violation telemetry, and metric analytics.
* **Standardized HTTP Response Headers**:
  * `X-RateLimit-Limit`: Maximum quota configured for client.
  * `X-RateLimit-Remaining`: Remaining request tokens in current window.
  * `X-RateLimit-Reset`: Time remaining in seconds before quota resets.
  * `Retry-After`: Delay duration in seconds required before retrying upon HTTP 429 rejection.

---

## 3. Technology Stack

* **Language**: Java 17 (LTS)
* **Framework**: Spring Boot 3.2.5 (Spring Web, Spring Security, Spring Data JPA)
* **Data Storage**: PostgreSQL 15
* **Caching & Counters**: Redis 7 (Lettuce Client, Lua Scripts)
* **Security & Auth**: JJWT 0.12.5, BCrypt Password Encoder
* **Documentation**: Springdoc OpenAPI 3.0 / Swagger UI
* **Containerization**: Docker & Docker Compose
* **Testing**: JUnit 5, Mockito, Spring Boot Test

---

## 4. Project Directory Structure

```
smart-api-rate-limiter/
├── Dockerfile
├── docker-compose.yml
├── .env.example
├── pom.xml
├── postman_collection.json
├── README.md
└── src/
    ├── main/
    │   ├── java/com/ratelimiter/
    │   │   ├── SmartRateLimiterApplication.java
    │   │   ├── abuse/
    │   │   ├── config/             # SecurityConfig, RedisConfig, AsyncConfig, OpenApiConfig
    │   │   ├── controller/         # AuthController, UserController, AdminController, TestController, HealthController
    │   │   ├── dto/                # Request & Response DTOs
    │   │   ├── entity/             # User, RequestLog, Violation, BlockedEntity, AuditLog
    │   │   ├── exception/          # GlobalExceptionHandler, RateLimitExceededException
    │   │   ├── filter/             # JwtAuthenticationFilter, RateLimitFilter
    │   │   ├── ratelimit/          # RateLimitAlgorithm, FixedWindowRateLimiter, RateLimitResult
    │   │   ├── repository/         # UserRepository, RequestLogRepository, ViolationRepository, etc.
    │   │   ├── security/           # JwtService, CustomUserDetails, CustomUserDetailsService
    │   │   ├── service/            # AuthService, RateLimitService, AbuseDetectionService, AdminService
    │   │   └── util/               # IPUtils
    │   └── resources/
    │       └── application.yml
    └── test/                       # Unit & Integration Test Suites
```

---

## 5. Database Schema & Redis Key Architecture

### PostgreSQL Tables
1. `users`: Stores user credentials (`username`, `email`, `password` hash, `role`, `enabled`, timestamps).
2. `request_logs`: Audit trail of every incoming request (`request_id`, `user_id`, `ip_address`, `endpoint`, `http_method`, `response_status`, `response_time`, `risk_score`, timestamps).
3. `violations`: Behavioral offense entries (`user_id`, `ip_address`, `violation_type`, `severity`, `risk_score_added`, timestamps).
4. `blocked_entities`: Isolation history (`user_id`, `ip_address`, `reason`, `blocked_until`, `blocked_by`, `active`, timestamps).
5. `audit_logs`: Administrative actions log (`admin_id`, `action`, `target`, `reason`, timestamps).

### Redis Key Patterns
* `rate:user:{userId}`: String counter with window TTL (e.g. 60s).
* `rate:ip:{ipAddress}`: String counter with window TTL.
* `risk:user:{userId}` / `risk:ip:{ipAddress}`: Integer risk score accumulator (24h TTL).
* `blocked:user:{userId}` / `blocked:ip:{ipAddress}`: Temporary blacklist flag (15-minute TTL).
* `burst:{id}` / `errors:{id}`: Sliding window counter tracking burst spikes and HTTP error frequencies.
* `config:ratelimit:{ROLE}`: Dynamic rate limit overrides set by administrators.

---

## 6. Setup & Running Instructions

### Prerequisites
* JDK 17 or newer
* Maven 3.8+
* Docker & Docker Compose (Optional for local containerized run)

### Local Execution (Standard)
1. Start PostgreSQL and Redis instances locally:
   * PostgreSQL on port `5432` (`db: rate_limiter_db`, `user: postgres`, `pass: postgres`)
   * Redis on port `6379`
2. Run Spring Boot application:
   ```bash
   mvn clean compile spring-boot:run
   ```
3. Open Swagger UI in browser:
   [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html)

### Docker Compose Execution (Containerized)
To launch all services (Spring Boot + PostgreSQL + Redis) in isolated containers:
```bash
docker-compose up --build -d
```

---

## 7. Resume Project Description

```text
Smart API Rate Limiting & Abuse Detection System | Java, Spring Boot, Redis, PostgreSQL, Docker
• Engineered a high-throughput API rate-limiting and security middleware in Spring Boot and Java 17 designed to defend REST services against DDoS attacks, web scraping, and brute-force traffic.
• Implemented distributed atomic rate limiting in Redis using custom Lua scripts, supporting role-based quotas (100 req/min for USER, 500 req/min for PREMIUM_USER) and IP-based caps, eliminating race conditions across clustered nodes.
• Developed a real-time behavioral abuse detection engine calculating dynamic Risk Scores (0–100) based on burst patterns, sensitive endpoint scanning, and HTTP 4xx/5xx error frequencies, automatically executing 15-minute Redis blacklists upon threshold violations.
• Built stateless JWT authentication with Spring Security and BCrypt password hashing, async database logging via Spring @Async, and comprehensive Admin APIs for real-time telemetry, IP/user isolation, and dynamic quota configuration.
```

---

## 8. 20 Technical Interview Questions & Answers

#### Q1: Why do we use Redis Lua scripts instead of standard Java synchronized blocks for rate limiting?
> **Answer**: Java `synchronized` blocks only synchronize threads within a single JVM instance. In a multi-node distributed application running behind a load balancer, separate JVM instances cannot synchronize across nodes. A Redis Lua script runs atomically inside the single-threaded Redis engine, ensuring thread-safe atomic counter increments across all application instances without lock contention.

#### Q2: What is the benefit of setting the `Retry-After` header on HTTP 429 responses?
> **Answer**: `Retry-After` informs clients (web browsers, mobile SDKs, automated retry loops) the exact duration in seconds they must pause before retrying. Standard HTTP clients respect this header, preventing exponential request retry storms that would otherwise saturate server bandwidth.

#### Q3: How does BCrypt prevent rainbow table attacks?
> **Answer**: BCrypt generates a unique 128-bit random salt for every password hash. Because the salt is incorporated directly into the hash calculation, identical passwords produce completely different hash outputs, rendering pre-computed rainbow table lookup databases useless.

#### Q4: Why do we log request metadata asynchronously (`@Async`)?
> **Answer**: Writing request logs directly to disk or PostgreSQL synchronously in the main HTTP worker thread adds database network latency to every API call. `@Async` offloads log insertion to a background worker thread pool, allowing the API response to return to the client immediately.

#### Q5: What is the difference between Fixed Window and Token Bucket rate limiting?
> **Answer**: Fixed Window counts requests over static clock intervals (e.g. 00:00-00:01). It requires $O(1)$ memory, but allows boundary traffic bursts. Token Bucket refills tokens at a constant rate into a bucket up to a maximum capacity; requests consume tokens, smoothly handling burst capacity while enforcing a continuous average request rate.

#### Q6: How does `JwtAuthenticationFilter` prevent redundant DB calls on every API request?
> **Answer**: JWT tokens are cryptographically self-contained. The filter parses claims (`userId`, `role`, expiration) and verifies the HMAC-SHA256 signature using a shared secret key. Once verified, user authorities are populated directly into `SecurityContextHolder` without querying PostgreSQL on every request.

#### Q7: What problem does `@RestControllerAdvice` solve in Spring Boot?
> **Answer**: `@RestControllerAdvice` provides centralized global exception handling across all `@RestController` classes. Instead of wrapping individual controller methods in `try-catch` blocks, unhandled exceptions are intercepted and converted into standardized JSON response payloads with consistent HTTP status codes.

#### Q8: What is the function of `OncePerRequestFilter`?
> **Answer**: Standard Servlet filters can be executed multiple times for a single HTTP request if the request involves internal servlet dispatches or error forwards. `OncePerRequestFilter` guarantees that custom filter logic executes exactly once per HTTP request lifecycle.

#### Q9: How does the Abuse Detection system prevent memory leaks in Redis?
> **Answer**: All Redis keys generated for abuse tracking (`risk:user:*`, `blocked:ip:*`, `burst:*`, `errors:*`) are configured with explicit Time-To-Live (TTL) expirations. Old counters and temporary blocks automatically expire and vanish from Redis RAM without manual garbage collection.

#### Q10: What is the role of indexes on `request_logs` PostgreSQL table?
> **Answer**: Tables like `request_logs` grow rapidly to millions of rows. Indexes on `user_id`, `ip_address`, `endpoint`, and `created_at` convert full table scans ($O(N)$) into B-Tree index lookups ($O(\log N)$), accelerating administrative queries and statistics reporting.

#### Q11: How do we prevent account enumeration during login failures?
> **Answer**: By returning a generic error message ("Invalid email or password") for both non-existent emails and incorrect passwords, preventing attackers from discovering registered user email addresses.

#### Q12: Why do we use `@Transactional(readOnly = true)` for read operations?
> **Answer**: It signals to Hibernate to disable entity snapshotting and dirty-checking, saving CPU cycles and memory overhead during database select queries.

#### Q13: What happens if Redis goes down in our Rate Limiter setup?
> **Answer**: In `FixedWindowRateLimiter`, Redis exceptions are caught gracefully. The system falls back to allowing requests (`fallback: allow`), ensuring Redis downtime does not cause a catastrophic service outage for legitimate users (Graceful Degradation).

#### Q14: What is the purpose of `X-Forwarded-For` header in `IPUtils`?
> **Answer**: When backend servers sit behind proxies, load balancers (AWS ALB, NGINX), or CDNs (Cloudflare), `request.getRemoteAddr()` returns the IP of the proxy. `X-Forwarded-For` preserves the origin client IP address.

#### Q15: How does the system handle dynamic rate limit updates without restarting?
> **Answer**: Administrators update limits via `POST /api/admin/rate-limits`, which stores dynamic overrides in Redis key `config:ratelimit:{ROLE}`. `RateLimitServiceImpl` checks Redis for active overrides on subsequent requests.

#### Q16: Why is `SessionCreationPolicy.STATELESS` configured in Spring Security?
> **Answer**: It instructs Spring Security never to create or use HTTP `HttpSession` objects, ensuring the backend remains completely stateless for horizontal cloud scaling.

#### Q17: What is the difference between HTTP 401 and HTTP 403 status codes?
> **Answer**: HTTP 401 Unauthorized indicates missing or invalid authentication credentials (who are you?). HTTP 403 Forbidden indicates that the client's identity is authenticated, but they lack authorization/permissions to access the resource or have been blocked (you cannot enter).

#### Q18: What is the purpose of `@PrePersist` and `@PreUpdate` JPA callback annotations?
> **Answer**: They automatically set audit timestamps (`createdAt`, `updatedAt`) on entity objects right before JPA persists or updates records in PostgreSQL, keeping entity state clean without manual setter calls.

#### Q19: Why is standardizing API response format important?
> **Answer**: `ApiResponse<T>` guarantees that client applications receive predictable JSON contracts (`success`, `message`, `data`, `timestamp`) across all successful responses and error conditions, simplifying frontend error handling.

#### Q20: How can this system be scaled to handle millions of requests per second?
> **Answer**:
> 1. Scale Spring Boot stateless app nodes horizontally behind a Layer 7 Load Balancer.
> 2. Deploy Redis in a Redis Cluster / Sentinel architecture for distributed sharding and high availability.
> 3. Stream request audit logs to Apache Kafka for asynchronous consumer ingestion into PostgreSQL / Elasticsearch.

---

## 9. License

This project is licensed under the Apache 2.0 License.
