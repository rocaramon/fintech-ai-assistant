# Lab 01 · Docker & Containerization

[Inicio](../../README.es.md) | [English](01-docker.md)

Laboratorio complementario: ejecutemos el asistente y Jaeger en contenedores, manteniendo Ollama en el host. No cambia la lógica de IA.

## 1. Empaquetemos la aplicación

Con Java 21 y Maven, crea el siguiente Dockerfile en la raíz si todavía no existe.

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

## 2. Conectemos los servicios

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

Usa Docker Desktop y Ollama activo en el host. Si ya existen contenedores con esos nombres, detén y elimina los anteriores antes de recrearlos. El nombre jaeger se resuelve dentro de la red Docker; host.docker.internal apunta al host.

## 3. Verifiquemos

```bash
docker ps
docker logs fintech-assistant
curl http://localhost:8080/actuator/health
```

Continúa con [Unit 05 · AI Observability](../tutorial/05-observability.es.md).

Solo datos sintéticos. Multi-stage y Compose quedan para ejercicios futuros.
