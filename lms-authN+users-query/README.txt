> cd /path/to/lmsusersquery

Read side (CQRS) of lms-authN+users-command, from which it receives the users by RabbitMQ.

Dockerfile
> mvn package
> docker build -t lmsusersquery .

DockerfileWithPackaging (inclui mvn package)
> docker build -f DockerfileWithPackaging -t lmsusersquery .

Running (RabbitMQ is started as explained in the README of lms-authN+users-command):
> docker compose up --build

Database:
H2, embedded in each instance, so there is no database server to start nor databases to create.
Each instance stores its database in /app/data, which is kept in a docker volume (users_query_1_data and
users_query_2_data).

Synchronization:
Each instance has its own queue (LMS.users.query.<id>, where the id is created with its database) and applies the events
to its own database. Repeated or old events are ignored, by comparing the version of the user. Events that cannot be
handled are sent to the queue LMS.users.dlq.
When an instance starts, it copies the existing users from lms-authN+users-command (queue LMS.users.seed). The first time,
it waits for that copy before being ready, so at least one instance of the command side must be running. After that, it
starts with the data it has and, if no instance of the command side is running, tries again every 30 seconds.

Health check:
> curl http://localhost:8086/actuator/health/readiness

The queues LMS.users.query_1 and LMS.users.query_2, of the previous version, are no longer read and keep storing events.
If they exist, delete them:
> docker exec rabbitmq_in_lms_network rabbitmqctl delete_queue LMS.users.query_1
> docker exec rabbitmq_in_lms_network rabbitmqctl delete_queue LMS.users.query_2
