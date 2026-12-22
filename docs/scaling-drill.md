# Scaling drill: two payment-service instances

About 25 minutes. A payment takes 2 seconds, so payment-service is the slow step of the saga: the natural one to scale.
The question is simple: **does a second instance make it faster?** The answer is "it depends", and this drill shows on what.

| Experiment | Consumers reading | 6 payments took |
|---|---|---|
| 1. One instance, one consumer | 1 | 13.8 s |
| 2. Two instances, one consumer each | 2 | 9.8 s |
| 3. One instance, three consumers (our default) | 3 | 7.1 s |
| 3. Two instances, three consumers each | 3, and 3 idle | 6.2 s |
| 4. Two instances, one consumer each, everybody wants the same course | 1 | 13.4 s |

Measured on the dev machine on 2026-12-22. Yours will differ by a second or so.

## The idea

A topic is cut into **partitions**; ours have 3. Within a consumer group, **each partition is read by exactly one
consumer**. That keeps the order inside a partition, and it is also the limit: 3 partitions, at most 3 consumers at work.

When a consumer joins or leaves, Kafka hands the partitions out again: a **rebalance**.

One instance is not one consumer. `spring.kafka.listener.concurrency: 3` starts three consumers (threads) per listener.
The first experiments set it to 1, to see one consumer at a time.

## Before you start

- Infrastructure, user-service, course-service and enrollment-service are running. **payment-service is stopped**:
  you start it yourself, from terminals.
- The jar is built: `.\mvnw.cmd -pl services/payment-service -am package -DskipTests`
- `infra/load/enroll-burst.mjs` signs up 6 new students and enrolls them all at once: `spread` uses three courses, one per
  partition, and `hot` a single course. Each run takes real seats in the dev database. If a course gets full, raise its
  seats in **Courses → Edit**.
- To see who reads what, at any time (or in Kafka UI, http://localhost:8090 → Consumers):

  ```powershell
  docker exec eduflow-kafka /opt/kafka/bin/kafka-consumer-groups.sh --bootstrap-server localhost:9092 --describe --group payment-service --members --verbose
  ```

## 1. One consumer

Terminal A, from the repo root:

```powershell
& "$env:JAVA_HOME\bin\java.exe" -Xmx256m -jar services/payment-service/target/payment-service-0.1.0-SNAPSHOT.jar "--spring.kafka.listener.concurrency=1"
```

Another terminal:

```powershell
node infra/load/enroll-burst.mjs spread
```

The enrollments finish one after the other, 2 seconds apart. One consumer holds all three partitions and works through
them alone.

## 2. A second instance joins

Terminal B, the same service on another port:

```powershell
& "$env:JAVA_HOME\bin\java.exe" -Xmx256m -jar services/payment-service/target/payment-service-0.1.0-SNAPSHOT.jar "--spring.kafka.listener.concurrency=1" "--server.port=8086"
```

Search both logs for `partitions`:

```text
A 14:51:27.209  partitions revoked:  [course.events-0, course.events-1, course.events-2]
B 14:51:27.269  partitions assigned: [course.events-0, course.events-1]
A 14:51:27.599  partitions assigned: [course.events-2]
```

That is the rebalance. A gave up **everything**, even the partition it kept, and nobody read anything for a moment.

Run the burst again: faster, but not twice as fast. Three partitions between two consumers is 2 + 1, and the one with two
decides when the work is done.

Nothing was configured to make them share. Both have the same `group-id`, and that is enough. With two different
group ids, each would get **every** message: that is how notification-service and payment-service both read the same topic.

## 3. More consumers than partitions

Stop both (`Ctrl+C`), start both again **without** `--spring.kafka.listener.concurrency=1` (keep `--server.port=8086` for B),
and list the members. Six consumers, and three of them have nothing:

```text
CLIENT-ID                   #PARTITIONS  CURRENT-ASSIGNMENT
consumer-payment-service-1  1            eduflow.course.events:1
consumer-payment-service-2  0            -
consumer-payment-service-3  0            -
consumer-payment-service-1  1            eduflow.course.events:0
consumer-payment-service-2  1            eduflow.course.events:2
consumer-payment-service-3  0            -
```

The burst takes about as long as with one instance. Here the second one brings **safety** (it takes over if the first dies),
not speed. To go faster, the topic would need more partitions. Careful: adding partitions later changes which partition a
key goes to, so the order of existing keys breaks. Better to choose generously at the start.

## 4. One popular course

Go back to two instances with one consumer each (experiment 2), then:

```powershell
node infra/load/enroll-burst.mjs hot
```

As slow as with a single instance. `SeatReserved` has the course id as its key, so all six events are on the **same
partition**, and one consumer handles them in turn while the other waits. This is a **hot partition**, and no number of
instances helps.

It is the price of a choice: keyed by course, all seat changes of a course stay in order. Keyed by enrollment, payments
would spread out, but that order would be lost.

## 5. An instance dies

Keep the two instances from experiment 4. Start a burst, and about 3 seconds after "enroll at the same time" kill B the
hard way, as a crash would:

```powershell
Stop-Process -Id (Get-NetTCPConnection -LocalPort 8086 -State Listen).OwningProcess -Force
```

```text
  5.1 s  p2  Data Analysis with Python: CONFIRMED
 50.6 s  p1  SQL and PostgreSQL: CANCELLED (saga.error.insufficientFunds)
```

- **45 seconds of silence.** B had no time to say goodbye. Kafka only declares it dead when its heartbeats have been
  missing for `session.timeout.ms`, 45 s by default. Until then its partitions wait.
- **Nothing is lost.** B had not committed the offset of the payment it was working on, so A receives it again.
- **Nobody pays twice**, thanks to `alreadyCharged` and `processed_event`:

  ```powershell
  docker exec eduflow-postgres psql -U eduflow -d payment_db -c "select count(*) payments, count(distinct enrollment_id) enrollments from payment"
  ```

  Both numbers are equal.

Now start B again and stop it with `Ctrl+C`. It leaves the group properly, and A has its partitions 1 or 2 seconds later.
This is why a deployment should always let a service shut down in peace.

A shorter `session.timeout.ms` would notice a crash sooner, but a long pause (garbage collection, a slow network) would then
look like a crash too, and cause rebalances for nothing.

## What to remember

- Consumers at work ≤ partitions. The rest are spares.
- The key decides the order **and** how well the work spreads.
- Each rebalance is a short pause for the group; a crash is a long one.
- A message can be delivered twice around a rebalance. Rule 5 (idempotent consumers) is what makes scaling safe.
