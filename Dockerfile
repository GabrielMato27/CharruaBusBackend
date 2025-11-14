# ----------------------
# Stage 1: build con Maven + JDK 21
# ----------------------
FROM maven:3.9.8-eclipse-temurin-21 AS builder

WORKDIR /app

COPY . .

# Ahora copiamos el código fuente y compilamos
RUN mvn clean package -DskipTests -B

# ----------------------
# Stage 2: runtime con JRE 21
# ----------------------
FROM eclipse-temurin:21-jre

WORKDIR /app

# Copiamos el JAR “fat” generado
COPY --from=builder /app/target/*.jar app.jar

# Creamos la carpeta donde volcaremos el JSON
RUN mkdir -p /app/secrets

# Indicamos al SDK dónde buscar las credenciales
ENV FIREBASE_SERVICE_ACCOUNT_PATH=/app/secrets/firebase-service-account.json

ENV PORT=${PORT:-8080}

# Exponemos el puerto que Railway pasa en $PORT
#ENV PORT=${PORT:-8080}
EXPOSE ${PORT}

# Arrancamos la app indicando el puerto dinámico
#ENTRYPOINT ["sh", "-c", "java -jar app.jar --server.port=${PORT}"]
ENTRYPOINT sh -c '\
  echo "$FIREBASE_SA_B64" | base64 -d > "$FIREBASE_SERVICE_ACCOUNT_PATH" && \
  exec java -jar app.jar --server.port="${PORT}"'
