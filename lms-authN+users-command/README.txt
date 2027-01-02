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


Accounts of the readers:
POST /api/readers in lms-reader-command also creates the login account, so /api/public/register must not be called for
the same reader. lms-reader-command sends READER_ACCOUNT_REQUESTED, with the password already encoded, to the queue
LMS.users.reader-accounts. This service creates the account and answers READER_ACCOUNT_CREATED, or
READER_ACCOUNT_REJECTED if, for example, the username is taken. A rejected reader is removed by lms-reader-command. The
other services only receive the reader (READER_CREATED) after its account exists.
When a librarian closes a membership, lms-reader-command sends READER_ACCOUNT_DISABLE_REQUESTED to the same queue. This
service disables the account and answers READER_ACCOUNT_DISABLED. If the account did not arrive from another instance yet,
it does not answer and lms-reader-command asks again after one minute (lms.membership.resend-after). A token issued before that is valid until it expires.


Rollout (Docker Swarm + Traefik, in Git Bash):
The scripts are in the folder rollout. Blue and green are two versions of this service, which run at the same time and
exchange events, so both have the same users.

1. Build the two versions, changing <version> in pom.xml between them (it is the version shown by /actuator/info)
> docker build -f DockerfileWithPackaging -t lmsuserscommand:1.0.0 .
> docker build -f DockerfileWithPackaging -t lmsuserscommand:1.1.0 .

2. Dark deployment: they run, but receive no requests
> docker compose -f docker-compose-rabbitmq.yml up -d
> ./rollout/runBlueDarkDeployment.sh 2 1.0.0
> ./rollout/runGreenDarkDeployment.sh 2 1.1.0

3. Traefik (port 80, dashboard on 8090), after the first deployment, which creates the network
> docker stack deploy -c traefik.yml traefik

4. Blue/green: all the requests go to one version. To roll back, switch to the other one
> ./rollout/switchBlueGreen.sh blue
> ./rollout/switchBlueGreen.sh green

5. Canary: the requests are split by weight
> ./rollout/setWeights.sh 90 10
> ./rollout/rolloutCanary.sh

6. See which version answers
> ./rollout/100requests.sh

7. Stop
> ./rollout/shutdown.sh blue
> ./rollout/shutdown.sh green
> docker stack rm traefik

The Traefik of lms-books uses the same ports and the same path /actuator, so run only one of the rollouts at a time.
