# ADR 0001: One repository, Maven multi-module, small common + separate contracts

- Status: Accepted
- Date: 2026-12-08

## Context

The system has 5 services communicating through Kafka. Three ways to organize it:

1. **One big Spring Boot project** (modular monolith): easiest to run, but it does not teach independent services talking over Kafka.
2. **One repository per service**: close to large-scale production, but sharing event schemas requires publishing a library to a registry.
   Hard for a single learner and multiple agents to see the whole picture.
3. **One repository, many modules** (monorepo): every service is still an independent app, while build, rules and docs live in one place.

## Decision

Choose **(3)**. The parent `pom.xml` aggregates all modules. Two shared modules are added:

- `eduflow-contracts`: events and topic names, the "contract" between services.
- `eduflow-common`: technical infrastructure (errors, messages, Kafka config, JWT). **No business logic.**

REST `*Request` / `*Response`, entities and business logic **stay inside each service**.

## Consequences

- ✅ A single `mvnw verify` builds and tests the whole system.
- ✅ Each agent can "own" one service folder, so file conflicts are rare.
- ⚠️ `eduflow-contracts` and `eduflow-common` are **hot spots**: every service depends on them.
  Rule: changes to these two modules are done as a **separate step, merged first**, before the service code that uses them.
- ⚠️ Events must stay backward compatible: only **add** optional fields. Renaming or removing a field requires bumping the event `version`.
