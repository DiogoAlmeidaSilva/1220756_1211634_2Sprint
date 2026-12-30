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
When an instance starts, it copies the existing users from lms-authN+users-command (queue LMS.users.seed), and then it is
updated by the events. If no instance of the command side is running, it tries again every 30 seconds.
Repeated or old events are ignored, by comparing the version of the user.
