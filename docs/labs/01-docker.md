# Lab 01 · Docker & Containerization

[Home](../../README.md) | [Español](01-docker.es.md)

Optional engineering lab: run the assistant and Jaeger in containers while keeping Ollama on the host. AI logic remains unchanged.

## 1. Package the application

With Java 21 and Maven, create the following Dockerfile in the root if it does not exist yet.

```dockerfile
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY target/fintech-ai-assistant-0.1.0.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
```

```bash
mvn clean package -DskipTests
docker build -t fintech-ai-assistant:1.0 .
```

## 2. Connect the services

```bash
docker network create fintech-network
docker run -d --name jaeger --network fintech-network \
  -p 127.0.0.1:16686:16686 -p 127.0.0.1:4318:4318 \
  cr.jaegertracing.io/jaegertracing/jaeger:2.23.0
docker run -d --name fintech-assistant --network fintech-network \
  -p 127.0.0.1:8080:8080 \
  -e SPRING_AI_OLLAMA_BASE_URL=http://host.docker.internal:11434 \
  -e OTEL_EXPORTER_OTLP_TRACES_ENDPOINT=http://jaeger:4318/v1/traces \
  fintech-ai-assistant:1.0
```

Use Docker Desktop with Ollama running on the host. If containers with these names already exist, stop and remove them before recreating them. The jaeger name resolves inside the Docker network; host.docker.internal points to the host.

## 3. Verify

```bash
docker ps
docker logs fintech-assistant
curl http://localhost:8080/actuator/health
```

Continue with [Unit 05 · AI Observability](../tutorial/05-observability.md).

Synthetic data only. Multi-stage builds and Compose are future exercises.
