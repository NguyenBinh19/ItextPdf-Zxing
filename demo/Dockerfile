FROM eclipse-temurin:21-jre-alpine
LABEL authors="justin"
EXPOSE 8080

COPY target/test-deploy.jar test-deploy.jar
ENTRYPOINT ["java", "-jar", "test-deploy.jar"]
