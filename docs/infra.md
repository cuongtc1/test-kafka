# Local infrastructure

Defined in `infra/docker-compose.yml`. Everything runs in Docker; the Spring Boot services run on the host (IntelliJ).

| Component | Image | URL / address on the host | Notes |
|---|---|---|---|
| Kafka (KRaft, 1 node) | `apache/kafka:4.4.0` | `localhost:9092` | Containers use `kafka:29092`. Auto topic creation is **off**. |
| Kafka UI | `kafbat/kafka-ui:v1.5.1` | http://localhost:8090 | Browse topics, messages, consumer groups |
| PostgreSQL | `postgres:18.7-alpine` | `localhost:5433`, user/password `eduflow`/`eduflow` | **5433**, because 5432 is used by a local PostgreSQL install. Databases: `user_db`, `course_db`, `enrollment_db`, `payment_db`, `notification_db` |
| Mailpit | `axllent/mailpit:v1.34.1` | SMTP `localhost:1025`, inbox http://localhost:8025 | Catches every email; nothing is really sent |

Measured memory at idle: Kafka ~310 MB, Kafka UI ~325 MB, PostgreSQL ~45 MB, Mailpit ~7 MB.

## Commands (PowerShell, from the repo root)

```powershell
docker compose -f infra/docker-compose.yml up -d      # start
docker compose -f infra/docker-compose.yml ps         # status + health
docker compose -f infra/docker-compose.yml logs -f kafka
docker compose -f infra/docker-compose.yml down       # stop, keep data
docker compose -f infra/docker-compose.yml down -v    # stop and WIPE all data (topics, databases)
```

The SQL files in `infra/postgres/init/` run only on the **first** start of an empty volume.
After changing them, recreate the volume with `down -v`.

In Git Bash, prefix `docker exec` commands with `MSYS_NO_PATHCONV=1`, otherwise paths like `/opt/kafka/bin` get rewritten to Windows paths.

## How the Kafka listeners work

Kafka tells clients which address to connect to (the *advertised listener*). A container and your machine reach Kafka by different addresses:

| Listener | Port | Who uses it | Advertised as |
|---|---|---|---|
| `HOST` | 9092 | Apps on your machine (IntelliJ, CLI tools) | `localhost:9092` |
| `INTERNAL` | 29092 | Other containers (Kafka UI) | `kafka:29092` |
| `CONTROLLER` | 9093 | The KRaft controller quorum (Kafka itself) | — |

If a client connects but then hangs or fails with "connection to node -1 / localhost", the advertised address is wrong for where that client runs.

## Hands-on: your first topic

1. Open http://localhost:8090 → cluster `eduflow-local` → **Topics** → **Add a Topic**.
   Name `playground.greetings`, 3 partitions, keep the other defaults.
2. Open the topic → **Produce Message**. Send 3 messages with keys `a`, `b`, `a` and any value.
3. Tab **Messages**: note the **partition** and **offset** of each message.
   Both messages with key `a` land in the **same partition**. That is how Kafka keeps per-key ordering.
4. Read it from the command line, as a consumer group:

   ```powershell
   docker exec -it eduflow-kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 --topic playground.greetings --from-beginning --group playground-reader --property print.key=true --property print.partition=true
   ```

   Stop with `Ctrl+C`, then run it again: nothing is printed, because the group already **committed its offsets**.
   In Kafka UI → **Consumers** you can see `playground-reader` and its lag.
5. Try sending to a topic that does not exist from the producer CLI: it fails with `UNKNOWN_TOPIC_OR_PARTITION`, because auto-creation is off.
6. Clean up: delete `playground.greetings` in Kafka UI.
