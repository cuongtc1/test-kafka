# DLT drill: breaking messages on purpose

Four exercises, about 20 minutes. Each one breaks something different, and the right reaction differs too.

| # | What is broken | Retried? | Does a replay help? |
|---|---|---|---|
| 1 | The message itself cannot be read | No | No |
| 2 | The message is fine, but what it talks about does not exist | 3 attempts | No, it comes back |
| 3 | Something around it is down (the mail server) | 3 attempts | Yes, once it is up again |
| 4 | Data is missing in the consumer | 3 attempts | Yes, once the data is there |

## Before you start

- Infrastructure, the five services and the frontend are running (`docs/infra.md`, `AGENTS.md`).
- Log in as `admin@eduflow.local` (password `Passw0rd!`) and open **Kafka monitor**. Press **Refresh** on the Dead letters
  panel after each exercise.
- Keep the consoles of enrollment-service and notification-service visible. The lines to look for come from
  `FailedDeliveryLogger`.
- The commands are for PowerShell. `drill-1|...` means key `drill-1`, then the value.

## 1. A message nobody can read

```powershell
'drill-1|this is not an event' | docker exec -i eduflow-kafka /opt/kafka/bin/kafka-console-producer.sh --bootstrap-server localhost:9092 --topic eduflow.payment.events --reader-property parse.key=true --reader-property "key.separator=|"
```

In the log of enrollment-service, one attempt and it gives up at once:

```text
WARN  Attempt 1/3 failed for eduflow.payment.events-2@10 (key drill-1): ...StreamReadException: Unrecognized token 'this'...
ERROR Gave up on eduflow.payment.events-2@10 (key drill-1), sent to eduflow.payment.events.DLT
```

- **Why no retry?** The same bytes will be just as unreadable in a second. Spring knows that a
  `DeserializationException` is not worth retrying.
- **Why two dead letters for one message?** Two consumer groups read this topic, course-service and
  enrollment-service. Each has its own offsets, fails on its own, and writes its own dead letter. In Kafka UI
  (http://localhost:8090), topic `eduflow.payment.events.DLT`, the header `kafka_dlt-original-consumer-group` says whose
  it is.

## 2. A message about something that does not exist

A valid `PaymentCompleted`, for an enrollment that was never created:

```powershell
'drill-2|{"eventId":"0199aaaa-0000-7000-8000-000000000002","type":"PaymentCompleted","version":1,"occurredAt":"2026-12-22T05:00:00Z","payload":{"enrollmentId":"0199aaaa-0000-7000-8000-0000000000e1","paymentId":"0199aaaa-0000-7000-8000-0000000000a1","amount":1000}}' | docker exec -i eduflow-kafka /opt/kafka/bin/kafka-console-producer.sh --bootstrap-server localhost:9092 --topic eduflow.payment.events --reader-property parse.key=true --reader-property "key.separator=|"
```

Now the three attempts are visible, one second apart:

```text
13:09:01.026 WARN  Attempt 1/3 failed for eduflow.payment.events-0@9 (key drill-2): ...Unknown enrollment 0199aaaa-...
13:09:02.041 WARN  Attempt 2/3 failed ...
13:09:03.056 WARN  Attempt 3/3 failed ...
13:09:03.571 ERROR Gave up on eduflow.payment.events-0@9 (key drill-2), sent to eduflow.payment.events.DLT
```

- **The partition waits** during those two seconds: records behind this one are not read, which keeps the order per key.
  That is why the retries are few and short. Retrying forever would block the partition for good.
- Press **Replay** on it. The old line becomes "Replayed", and a few seconds later a **new** dead letter appears: the
  cause is still there. A replay is not a repair.

## 3. The mail server is down

The most common case in real life: the message is fine, the code is fine, a neighbour is not.

1. `docker compose -f infra/docker-compose.yml stop mailpit`
2. Log in as a student and enroll in a course. If the payment fails, that works too: it also sends an email.
3. notification-service logs three attempts with `Connection refused`, then gives up. The student already sees the
   notification in the app: only the email is missing.
4. `docker compose -f infra/docker-compose.yml start mailpit`
5. Press **Replay** on the new dead letter of `enrollment`.
6. The email is in http://localhost:8025, and the app still shows **one** notification, not two.

**Why not two?** One event does two jobs here, each in its own transaction and under its own name in
`processed_event`. The first job was already recorded, so it is skipped; only the email is done again. See for yourself:

```powershell
docker exec eduflow-postgres psql -U eduflow -d notification_db -c "select event_id, consumer, processed_at from processed_event order by processed_at desc limit 4"
```

The same `event_id` appears twice, with two different times: before the outage ended, and after your replay. This is
why Rule 5 asks for idempotent consumers. Without them, the replay button would be dangerous.

## 4. A course without a title

This one was not made up: it happened during step 7.3. The dev database (not a fresh one) holds a dead letter of
`enrollment` that says `No title for course ... yet`.

notification-service keeps its own copy of course titles, filled from `CoursePublished` and `CourseUpdated`. The course
"Kafka Streams" was published before those events existed, so the title never arrived.

Try to repair it before reading on.

<details>
<summary>Solution</summary>

1. **Courses → Kafka Streams → Edit → Save**, without changing anything. Saving a published course sends a
   `CourseUpdated`, which carries the title. It shows up in the live events.
2. **Replay** the dead letter. The student gets the notification and the email.

Fix the cause first, then replay. The other way round only gives you a second dead letter.

</details>

## What to remember

- Read the exception first, then decide: repair and replay (3, 4), or leave it (1, 2).
- A replayed message goes to **every** group of the topic, not only the one that failed. Idempotency makes that safe.
- A replay arrives late: newer events with the same key may already have been processed.
- Dead letters are not cleaned up by a replay. They stay until the topic retention removes them.
