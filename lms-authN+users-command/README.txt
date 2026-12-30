> cd /path/to/lmsuserscommand

Dockerfile
> mvn package
> docker build -t lmsuserscommand .

DockerfileWithPackaging (inclui mvn package)
> docker build -f DockerfileWithPackaging -t lmsuserscommand .

Running:
> docker compose -f docker-compose-rabbitmq.yml up -d
> docker compose up --build

Database:
H2, embedded in each instance, so there is no database server to start nor databases to create.
Each instance stores its database in /app/data, which is kept in a docker volume (users_command_1_data and
users_command_2_data).

Replication:
Each command stores the change and its event (table OUTBOX_EVENT) in the same transaction. The events are sent to
RabbitMQ every second and only deleted after the broker confirms them, so none is lost if the broker is stopped.
Each instance has its own queue (LMS.users.replica.<id>) and applies the events to its own database. If two instances
change the same user, the highest version wins and then the most recent change. If two instances accept the same
username at the same time, the oldest account is kept.
When an instance starts, it copies the existing users from another instance, using the queue LMS.users.seed.
The data is now kept between restarts, also with the bootstrap profile. To start from scratch:
> docker compose down -v
