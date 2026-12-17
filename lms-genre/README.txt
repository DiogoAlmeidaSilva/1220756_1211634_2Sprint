LMS Genre microservice
======================

Owns the Genre aggregate (based on the lms-books microservice structure).

REST API (JWT, same keys as the other LMS services)
  GET  /api/genres            READER, LIBRARIAN  - list all genres
  GET  /api/genres/{genre}    READER, LIBRARIAN  - get one genre
  POST /api/genres            LIBRARIAN          - create a genre  { "genre": "Poesia" }
  GET  /api/genres/top5       LIBRARIAN          - top 5 genres by number of books

Messaging (RabbitMQ)
  Publishes on exchange "LMS.genres" (direct):  GENRE_CREATED  { "genre": "..." }
    -> every lms-genre instance listens to it, so each instance database stays in sync.
  Consumes from exchange "LMS.books" (lms-books): BOOK_CREATED / BOOK_UPDATED / BOOK_DELETED
    -> keeps a local projection (book_genre: isbn, genre) used by /api/genres/top5.

Build
> cd /path/to/lms-genre
> mvn package
> docker build -t lmsgenre .

DockerfileWithPackaging (inclui mvn package)
> docker build -f DockerfileWithPackaging -t lmsgenre .

Running:
> docker compose -f docker-compose-rabbitmq+postgres.yml up -d
> docker exec -it postgres_in_lms_network psql -U postgres
    postgres=# create database genres_1;
    postgres=# create database genres_2;
    postgres=# exit
> docker compose up
    instance 1 -> http://localhost:8089/swagger-ui
    instance 2 -> http://localhost:8090/swagger-ui

Local run (H2 + RabbitMQ on localhost):
> mvn spring-boot:run -Dspring-boot.run.profiles=local,bootstrap
