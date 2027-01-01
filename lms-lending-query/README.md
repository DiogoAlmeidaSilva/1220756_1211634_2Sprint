# lms-lending-query

Read side (CQRS) of `lms-lending-command`. It answers the queries about lendings and never changes them.

| Request | Who |
|---|---|
| `GET /api/lendings/{year}/{seq}` | librarian, or the reader of the lending |
| `GET /api/lendings/avgDuration` | librarian |
| `GET /api/lendings/overdue` | librarian |
| `POST /api/lendings/search` | librarian and reader |

The `ETag` of a lending is its version in the command side, so it can be used in the `If-Match` of the return.

## Synchronization

- Each instance has its own MySQL database and its own queue (`LMS.lendings.query.<id>`), whose id is a UUID kept in that database.
- The queue receives `LENDING_CREATED` and `LENDING_RETURNED` from `lms-lending-command`, and the book and reader events that change what is shown with a lending. Invalid events go to `<queue>.dlq`.
- When an instance starts, it copies the existing readers and lendings from `lms-lending-command` (`LMS.lendings.seed`). If no instance of the command side is running, it tries again every 30 seconds.
- Repeated and older events are ignored, by comparing versions as the command side does.

The data is eventually consistent: a new lending shows up here after about one second.

## Run

Needs JDK 21, and the network and RabbitMQ used by `lms-lending-command`.

```
mvn test
mvn package && docker compose up --build  # two instances, ports 8095 and 8096
```

Docker Swarm (port 8097, or port 81 through the Traefik of `lms-lending-command`):

```
mvn package && docker build -t lmslendingquery:latest .
bash ../lms-lending-command/rollout/prepareSwarm.sh
docker stack deploy -c docker-compose-swarm.yml lending_query
```

JMeter: `jmeter -n -t src/test/resources/assets/Test.jmx -Jport=8095 -Jauth.port=<port of the auth service> -l results.jtl`

The Postman collection of both sides is in `lms-lending-command/src/test/resources/assets`.
