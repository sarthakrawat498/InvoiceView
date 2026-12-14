FROM node:22-alpine AS frontend-build
WORKDIR /workspace/frontend
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

FROM maven:3.9.11-eclipse-temurin-21 AS backend-build
WORKDIR /workspace/backend
COPY backend/pom.xml ./
RUN mvn -B dependency:go-offline
COPY backend/src ./src
COPY --from=frontend-build /workspace/frontend/dist ./src/main/resources/static
RUN mvn -B -DskipTests package

FROM eclipse-temurin:21-jre-jammy
RUN useradd --system --uid 10001 --create-home invoiceview
WORKDIR /app
COPY --from=backend-build /workspace/backend/target/invoiceview-backend-0.0.1-SNAPSHOT.jar ./invoiceview.jar
USER invoiceview
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/invoiceview.jar"]
