# lms-lending-command

Write side (CQRS) of the lendings and fines: creates a lending (`POST /api/lendings`) and returns it (`PATCH /api/lendings/{year}/{seq}`). The queries are in `lms-lending-query`, which is updated by the events of this service.

Each replica has its own MySQL database and they are kept in sync through RabbitMQ, as in `lms-books`.

## Replication

- A change and its event are saved in the same transaction (`OUTBOX_EVENT`). `OutboxRelay` sends the event later, so nothing is lost while RabbitMQ is down.
- Each replica has one queue, `LMS.lendings.replica.<id>`. Invalid events go to `<queue>.dlq`.
- The event with the highest version wins, then the latest `modifiedAt`, then `modifiedBy`. Repeated and older events are ignored.
- A new replica copies readers and lendings from another replica (`LMS.lendings.seed`) and books from `lms-books` (`LMS.books.seed`).
- Lending numbers are `year/number`. The number comes from the time plus random bits, because replicas do not share a counter.

The rules "at most three open lendings" and "no late books" are checked against the data of the replica that receives the request. Two requests made at the same moment to different replicas can both be accepted.

## Closure of a membership

`lms-reader-command` asks this service, through the shared queue `LMS.lendings.membership-closures`, to verify that a reader has no active lendings (`MEMBERSHIP_CLOSURE_REQUESTED`).

- The reader is blocked first: `POST /api/lendings` answers 403 while the membership is `CLOSING` or `CLOSED`.
- If there is already an active lending, the answer is `MEMBERSHIP_CLOSURE_REFUSED`.
- Otherwise the lendings are verified again after `lms.membership.verification-delay-ms` (5000 by default), to include those that other replicas accepted before they knew about the closure. The answer is then `MEMBERSHIP_CLOSURE_APPROVED` or `MEMBERSHIP_CLOSURE_REFUSED`.
- No lending is deleted, so the history is kept.

A lending accepted by a replica that cannot send its events for longer than that delay is not found.

## Events

| Exchange | Events | Use |
|---|---|---|
| `LMS.lendings` | `LENDING_CREATED`, `LENDING_RETURNED` | published, and consumed by the other replicas and by `lms-lending-query` |
| `LMS.books` | `BOOK_CREATED`, `BOOK_UPDATED` | consumed |
| `LMS.readers` | `READER_CREATED`, `READER_UPDATED` | consumed, **not published by `lms-reader` yet** |

Reader events expected by this service:

```json
{ "readerNumber": "2026/1", "username": "manuel@gmail.com", "version": 0, "modifiedAt": 1767225600000, "modifiedBy": "replica-id" }
```

Until `lms-reader` publishes them, the only known reader is `manuel@gmail.com`, created by the `bootstrap` profile.

## Run

Needs JDK 21.

```
mvn test                          # unit, database and API tests, and writes the contracts
mvn verify -DskipITs=false        # also checks the contracts (Pact)
mvn package && docker compose up  # two replicas, ports 8091 and 8092
```

## Test the running service

The files are in `src/test/resources/assets`.

- **Postman**: import the collection and the environment. It logs in on `lms-authN+users` and checks that a lending created in one replica reaches the other and `lms-lending-query`, which must also be running.
- **JMeter**: the test plan is in `lms-lending-query`, because it measures the search.
- **Pact Broker**: start it with `lms-books/PactDockerCompose.yml`, publish the contracts, then `mvn verify -DskipITs=false -Dpact.broker=true`. Without the last option this test is skipped.

## Deploy

`.jenkinsfile` builds the JAR, runs all tests, builds the image and starts `docker-compose.yml`.

Docker Swarm, with one database per replica (port 8093):

```
mvn package && docker build -t lmslendingcommand:latest .
bash rollout/prepareSwarm.sh      # swarm, network and RabbitMQ shared with lms-books
docker stack deploy -c docker-compose-swarm.yml lending_command
```

## Rollout

The lendings have their own Traefik: requests on port 81, dashboard on port 8094. The queries go to `lms-lending-query`, if its stack is deployed, and the rest to the active color of this service. Images are tagged with a version, by default `2.0.2`.

```
bash rollout/prepareSwarm.sh
docker stack deploy -c traefik.yml lending_traefik

bash rollout/runBlueDarkDeployment.sh 2 2.0.2    # 2 replicas without traffic
bash rollout/runGreenDarkDeployment.sh 2 2.0.3
bash rollout/activateService.sh blue             # all traffic to blue
bash rollout/switchBlueGreen.sh green            # blue/green: all traffic to green
bash rollout/100requests.sh                      # which version answers
bash rollout/runBlueDarkDeployment.sh 0          # removes blue and its databases
```

Canary: run `rolloutCanary.sh` for `blue` and for `green`, then `setWeights.sh 80 20` to split the traffic. To leave canary mode, run `resetLabels.sh` for both colors and then `activateService.sh` for one.
