# Imagem de runtime dos executáveis. O jar é gerado fora do Docker porque o jOOQ precisa de um
# PostgreSQL (Testcontainers) durante o build:
#   ./gradlew :api-app:bootJar :collector-app:bootJar
# Uso: docker build --build-arg MODULE=api-app -t radar-api .
FROM eclipse-temurin:21-jre-alpine

ARG MODULE
RUN test -n "$MODULE" || (echo "Informe --build-arg MODULE=api-app|collector-app" && exit 1)

RUN addgroup -S radar && adduser -S radar -G radar
WORKDIR /app
COPY ${MODULE}/build/libs/${MODULE}.jar app.jar

USER radar
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
