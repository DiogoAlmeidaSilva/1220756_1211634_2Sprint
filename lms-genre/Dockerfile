# Use the official OpenJDK 21 slim image (Debian-based, Ubuntu-compatible)
FROM openjdk:21-jdk-slim

# Set a working directory inside the container
WORKDIR /app

# Copy the JAR file into the container (run "mvn package" first)
COPY target/LMSGenre.jar /app/app.jar

# Informative only; it has no influence in the port effectively exposed by the container.
#EXPOSE 8080

# Set the command to run the JAR file
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
