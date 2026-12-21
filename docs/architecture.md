# EduFlow architecture

EduFlow is an **event-driven** course enrollment system built on Kafka.
The project's main goals are **learning Kafka** and **practicing work with multiple AI agents**, so the architecture is chosen
to teach many Kafka concepts while still running on a modest machine.

## 1. Overview

```
 Browser (React + shadcn, :5173)
    │  REST + JWT (the Vite dev proxy forwards each API path prefix to its service: frontend/vite.config.ts)
    ▼
 ┌──────────────┐ ┌──────────────┐ ┌────────────────┐ ┌───────────────┐ ┌──────────────────┐
 │ user-service │ │course-service│ │enrollment-svc  │ │payment-service│ │notification-svc  │
 │    :8081     │ │    :8082     │ │    :8083       │ │    :8084      │ │    :8085         │
 └──────┬───────┘ └──────┬───────┘ └───────┬────────┘ └───────┬───────┘ └────────┬─────────┘
        │                │                 │                  │                  │
        └────────────────┴──────── KAFKA (KRaft, 1 broker, :9092) ───────────────┘
                                         │
 PostgreSQL :5433 (one database per service) · Kafka UI :8090 · Mailpit :8025 (view emails)
```

- Infrastructure (Kafka, PostgreSQL, Kafka UI, Mailpit) runs with **Docker Compose** (`infra/`).
- Spring Boot services run **directly from IntelliJ** during development (cheaper on RAM than running them in Docker).
- Each service **reads and writes only its own database**. A service that needs another service's data listens to its events.

## 2. Services

| Service | Responsibility | Publishes | Consumes |
|---|---|---|---|
| user-service | Sign-up, login (JWT), user profile | `UserRegistered` | — |
| course-service | Course management, **reserving / releasing seats** | `CoursePublished`, `CourseUpdated`, `SeatReserved`, `SeatRejected` | `EnrollmentRequested`, `EnrollmentCancelled`, `PaymentFailed` |
| enrollment-service | Creates enrollments, tracks their status | `EnrollmentRequested`, `EnrollmentConfirmed`, `EnrollmentCancelled` | `SeatReserved`, `SeatRejected`, `PaymentCompleted`, `PaymentFailed` |
| payment-service | **Simulated** payment (configurable failure rate) | `PaymentCompleted`, `PaymentFailed` | `SeatReserved` |
| notification-service | Email (Mailpit), in-app notifications, live event stream for the monitor screen | — | all topics |

## 3. Main flow: course enrollment (choreography-based Saga)

```
Student clicks "Enroll"
  → enrollment-service: saves PENDING ── EnrollmentRequested ──►
  → course-service: seats left?
        ├─ yes → reserve 1 seat ── SeatReserved ──►  payment-service: charge
        │                                              ├─ OK     ── PaymentCompleted ──► enrollment: CONFIRMED
        │                                              └─ Failed ── PaymentFailed ──► course: RELEASE seat (compensation)
        │                                                                      └─► enrollment: CANCELLED
        └─ no  → SeatRejected ──► enrollment: CANCELLED
  → notification-service listens to EnrollmentConfirmed/Cancelled → sends email + in-app notification
```

No service "orchestrates" the whole flow; each one only reacts to the events it cares about (choreography).
The **compensation** (releasing the seat when payment fails) is the heart of the Saga.

**Manual cancellation** (SCR09): an admin may cancel an enrollment that is still PENDING. enrollment-service publishes
`EnrollmentCancelled` (reason `saga.error.cancelledByAdmin`) and course-service gives the seat back if it holds one.
Answers that arrive later are added to the timeline and change nothing; a completed payment is not refunded.
`EnrollmentCancelled` also follows a failed payment: whichever of the two events is read first releases the seat.

## 4. Kafka topics

| Topic | Key | Partitions | Notes |
|---|---|---|---|
| `eduflow.user.events` | userId | 3 | |
| `eduflow.course.events` | courseId | 3 | |
| `eduflow.enrollment.events` | enrollmentId | 3 | Same key → same partition → **ordered** per enrollment |
| `eduflow.payment.events` | enrollmentId | 3 | |
| `<topic>.DLT` | same as source | 3 | Dead Letter Topic: messages that still fail after retries |

Topic names are declared in **one place only** (`EventTopics` in the contracts module).

### Event envelope

Every message value is an `EventEnvelope`: `eventId` (UUID, used by consumers to skip duplicates), `type`
(e.g. `EnrollmentRequested`), `version` (payload schema version), `occurredAt`, and the `payload`.
`EventType` maps each type name to its version, payload class and topic. The message key comes from the payload.

| Event | Topic | Key | Payload fields |
|---|---|---|---|
| `UserRegistered` | user | userId | userId, email, fullName |
| `CoursePublished` | course | courseId | courseId, title, price, totalSeats |
| `CourseUpdated` | course | courseId | courseId, title, price, totalSeats, published |
| `SeatReserved` | course | courseId | enrollmentId, courseId, studentId, price |
| `SeatRejected` | course | courseId | enrollmentId, courseId, reasonCode |
| `EnrollmentRequested` | enrollment | enrollmentId | enrollmentId, courseId, studentId |
| `EnrollmentConfirmed` | enrollment | enrollmentId | enrollmentId, courseId, studentId |
| `EnrollmentCancelled` | enrollment | enrollmentId | enrollmentId, courseId, studentId, reasonCode |
| `PaymentCompleted` | payment | enrollmentId | enrollmentId, paymentId, amount |
| `PaymentFailed` | payment | enrollmentId | enrollmentId, courseId, reasonCode |

Money (`price`, `amount`) is always **VND, whole numbers** (`BigDecimal` with scale 0; `NUMERIC(12,0)` in the
databases). There is a single currency, so events carry no currency field.

`reasonCode` is a message key (`saga.error.*`), never a text. Payloads may only gain optional fields;
a breaking change bumps `version` and needs an ADR.

## 5. Kafka concepts covered (in order of appearance)

1. Producer / consumer, topic, partition, message key, offset
2. Consumer groups: run 2 instances of one service and watch partitions being split
3. Event envelope + schema version (change events without breaking old consumers)
4. **Idempotent consumers**: Kafka may deliver a message more than once; duplicates must not corrupt data
5. **Retry + Dead Letter Topic**
6. **Transactional Outbox**: DB writes and published events never diverge, even if the app dies halfway
7. **Saga + compensation**
8. Testing with **Testcontainers** (real Kafka + PostgreSQL in tests)

## 6. Folder structure and module decisions

```
test-kafka/
├── AGENTS.md  CLAUDE.md  README.md
├── pom.xml                      ← Maven parent: versions, plugins, formatting for all modules
├── mvnw  mvnw.cmd  .mvn/        ← Maven Wrapper: no Maven installation needed
├── platform/
│   ├── eduflow-common/          ← shared infrastructure (NO business logic)
│   └── eduflow-contracts/       ← event definitions + topic names
├── services/
│   ├── user-service/
│   ├── course-service/
│   ├── enrollment-service/
│   ├── payment-service/
│   └── notification-service/
├── e2e-tests/                   ← the saga across the real service jars (Testcontainers Kafka + PostgreSQL)
├── frontend/                    ← Vite + React + TypeScript + Tailwind + shadcn/ui
├── infra/                       ← docker-compose.yml + DB init scripts
└── docs/                        ← architecture, screens, plan, detailed rules, ADRs
```

**One repository, several small projects** (Maven multi-module). Each service is an independent Spring Boot application
that can run and deploy on its own, but they share a repo so that agents and humans can see the whole picture.
Reasoning: `docs/adr/0001-project-structure.md`.

What is shared and what is not:

| Kind | Location | Why |
|---|---|---|
| Events (`EnrollmentRequested`...) and topic names | `eduflow-contracts` (shared) | Producers and consumers **must** agree |
| Error handling, `MessageKey`, `BusinessException`, error response format, Kafka config (retry, DLT, idempotency, transactional outbox), JWT validation, `messages-common.properties` | `eduflow-common` (shared) | Technical infrastructure, identical in every service |
| REST `*Request` / `*Response` | **Per service** | They are that service's API; sharing them means changing one service breaks another |
| Entities, repositories, business logic | **Per service** | Each service owns its data |
| `*Utils` | Per service by default. Move to common only when **≥ 2 services** need the exact same thing and it has no business logic | A bloated common module is the biggest source of conflicts when several agents work in parallel |

## 7. Authentication

Login exists, **kept simple**: user-service issues JWTs (HS256), other services validate them with a filter from `eduflow-common`.
Two roles: `ADMIN` and `STUDENT`. Seed data provides 1 admin and a few students.
No Keycloak: it costs about 700 MB of RAM and drifts away from the Kafka focus.

## 8. Ports and resources

| Component | Port | Estimated RAM |
|---|---|---|
| Kafka (KRaft) | 9092 | ~700 MB (heap capped at 512 MB) |
| PostgreSQL | 5433 (host) → 5432 (container) | ~150 MB |
| Kafka UI | 8090 | ~300 MB |
| Mailpit (SMTP 1025, web 8025) | 1025 / 8025 | ~30 MB |
| 5 Spring Boot services | 8081–8085 | ~250 MB each (`-Xmx256m`) |
| Frontend (Vite dev) | 5173 | ~150 MB |
