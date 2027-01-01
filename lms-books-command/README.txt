
> cd /path/to/lmsbooks

Dockerfile
> mvn package
> docker build -t lmsbooks .

DockerfileWithPackaging (inclui mvn package)
> docker build -f DockerfileWithPackaging -t lmsbooks .

Running:
> docker compose -f docker-compose-rabbitmq+postgres.yml up -d
> docker exec -it postgres_in_lms_network psql -U postgres
    psql (16.3 (Debian 16.3-1.pgdg120+1))
    Type "help" for help.

    postgres=# create database books_1;
    CREATE DATABASE
    postgres=# create database books_1;
    CREATE DATABASE
    postgres=# \l
                                                      List of databases
       Name    |  Owner   | Encoding | Locale Provider |  Collate   |   Ctype    | ICU Locale | ICU Rules |   Access privileges
    -----------+----------+----------+-----------------+------------+------------+------------+-----------+-----------------------
     books_1   | postgres | UTF8     | libc            | en_US.utf8 | en_US.utf8 |            |           |
     books_2   | postgres | UTF8     | libc            | en_US.utf8 | en_US.utf8 |            |           |
     books_3   | postgres | UTF8     | libc            | en_US.utf8 | en_US.utf8 |            |           |
     postgres  | postgres | UTF8     | libc            | en_US.utf8 | en_US.utf8 |            |           |
     template0 | postgres | UTF8     | libc            | en_US.utf8 | en_US.utf8 |            |           | =c/postgres          +
               |          |          |                 |            |            |            |           | postgres=CTc/postgres
     template1 | postgres | UTF8     | libc            | en_US.utf8 | en_US.utf8 |            |           | =c/postgres          +
               |          |          |                 |            |            |            |           | postgres=CTc/postgres
     users_1   | postgres | UTF8     | libc            | en_US.utf8 | en_US.utf8 |            |           |
    (7 rows)
    postgres=# exit
> docker compose up

Merging genres:
> POST /api/genres/merge (librarian)
> { "redundantGenre": "Sci-Fi", "targetGenre": "Science Fiction" }
Moves every book of the redundant genre to the target one and answers how many were changed. In the same transaction it
stores a BOOK_UPDATED event for each book, for the other replicas, lms-books-query and lms-lending, and then a
GENRE_MERGED event, with which lms-reader-command changes the interests of the readers shortly after.
The redundant genre can no longer be used. Its row is kept in the table GENRE with the name of its replacement, so that
late events do not create it again. Repeating the same request changes nothing. If two replicas merge the same two
genres in opposite directions at the same time, the oldest merge is kept.
Known limitation: if two replicas merge the same genre into different ones at about the same time (A into B and A into C),
they all keep the oldest merge, but the books and the interests already moved by the other one stay in its target. To
correct it, change the genre of those books and the interests of those readers.

Contract of GENRE_MERGED (Pact):
> cd ../lms-reader-command && mvn test -Dtest=ReadersCDCDefinitionTest
> cp target/pacts/reader_genre_merged-consumer-genre_event-producer.json ../lms-books-command/src/test/resources/pacts/
> cd ../lms-books-command && mvn verify -DskipITs=false -Dtest=GenreTest -Dit.test=GenreMergeProducerCDCIT
lms-reader-command writes the contract and lms-books-command checks it. Copy the file only when the contract changes.
