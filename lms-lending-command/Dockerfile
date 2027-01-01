FROM eclipse-temurin:21-jre

WORKDIR /app

# Build the JAR first with: mvn package
COPY target/LMSLendingCommand-2.0.2.jar /app/app.jar

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
