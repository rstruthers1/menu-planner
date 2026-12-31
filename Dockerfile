# 1. Build the React screens
FROM node:22-alpine AS frontend
WORKDIR /frontend
COPY frontend/package*.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

# 2. Build the backend, with the screens inside it
FROM maven:3.9-eclipse-temurin-17 AS backend
WORKDIR /app
COPY pom.xml ./
COPY src ./src
COPY --from=frontend /frontend/dist ./src/main/resources/static
RUN mvn -B package

# 3. Keep only what's needed to run
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=backend /app/target/menu-planner-0.0.1-SNAPSHOT.jar app.jar
USER nobody
EXPOSE 8080
CMD ["java", "-jar", "app.jar"]