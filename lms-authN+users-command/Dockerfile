# Java 21 runtime (the openjdk images are no longer available)
FROM eclipse-temurin:21-jre

# curl is used by the health check of the rollout
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/*

# Set a working directory inside the container
WORKDIR /app

# Copy the JAR file into the container
COPY target/LMSUsersCommand-*.jar /app/app.jar

# Informative only; it has no influence in the port effectively exposed by the container.
#EXPOSE 8080

# Set the command to run the JAR file
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
