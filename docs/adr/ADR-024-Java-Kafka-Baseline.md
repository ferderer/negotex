# ADR-024 — Java 21+ and Kafka 4 (KRaft) baseline

| | |
|---|---|
| **Status** | Accepted |
| **Implementation** | Implemented |
| **Level** | 4 — Infrastructure |

## Decision

**Java 21+ is the minimum runtime version.** Node processors handle high-concurrency envelope streams. Classic thread pools scale poorly under I/O-bound workloads. Java 21 Virtual Threads (Project Loom) enable millions of concurrent envelopes without thread pool tuning — each envelope can be processed on its own virtual thread with blocking I/O at negligible overhead.

**Kafka 4+ with KRaft mode is the minimum broker version.** Kafka before version 4 required ZooKeeper for cluster coordination — an additional system to operate, monitor, and secure. Kafka 4 KRaft mode removes ZooKeeper entirely. Controller failover is faster, deployment is simpler, and there is one fewer operational dependency.

ZooKeeper-based Kafka deployments are not supported.

## Consequences

**Positive:**
- Virtual Threads eliminate thread pool sizing as a performance tuning concern.
- KRaft simplifies Kafka deployment and reduces operational surface.

**Negative:**
- Java 21 is a hard requirement. Libraries or frameworks that require older JVM versions cannot be used.
- Kafka clusters on versions prior to 4 must be upgraded before adopting Negotex.

## Validation

| | |
|---|---|
| **Date** | 2026-11-09 |
| **Classification** | Implemented |

**Evidence**

- Kafka client 4.2.0: `pom.xml:151`. The root POM compiles with `maven.compiler.release` 21 (`pom.xml:51`); the full build, including the 13 invoker projects and the 63 `ops` tests, passed on 2026-11-09 with JDK 25 as the build JDK.
- Virtual threads are mentioned for handler concurrency (`kits/java/api/src/main/java/dev/negotex/handler/TaskHandler.java:7`).

**Deviations and proposed changes**

- The build was not run on a JDK 21 yet; `release` 21 guarantees API and bytecode level only. Proposed: a CI job with JDK 21.
