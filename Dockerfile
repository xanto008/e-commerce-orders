# syntax=docker/dockerfile:1

# ===== Etapa 1: build =====
# Imagen con Maven + JDK 17 -- solo se usa para compilar. Multi-stage
# build: esta capa (pesada, Maven + JDK completo) se descarta despues,
# no viaja en la imagen final.
FROM maven:3.9-eclipse-temurin-17 AS build

WORKDIR /app

# Copiar solo el pom.xml primero y bajar dependencias en su propia capa:
# Docker cachea por capa -- si el pom.xml no cambio, esta capa (la mas
# pesada, todas las dependencias de Maven) no se vuelve a descargar en
# cada build aunque el codigo fuente si haya cambiado.
#
# --mount=type=cache reutiliza el repositorio local de Maven (~/.m2)
# entre builds a traves del cache de BuildKit, incluso cuando esta capa
# si se invalida (por ejemplo, al cambiar el pom.xml): las dependencias
# ya descargadas antes no se vuelven a bajar de la red.
COPY pom.xml .
RUN --mount=type=cache,target=/root/.m2 mvn dependency:go-offline -B

COPY src ./src

# -DskipTests: los tests de integracion necesitan una Postgres real
# corriendo, que no existe durante el build de la imagen -- se siguen
# corriendo aparte con "mvn test", como ya se hace en este proyecto.
RUN --mount=type=cache,target=/root/.m2 mvn clean package -DskipTests -B

# ===== Etapa 2: runtime =====
# Solo JRE, no JDK completo -- esta etapa no compila nada, solo ejecuta
# el jar ya armado. Imagen final mucho mas chica que si arrastrara Maven.
FROM eclipse-temurin:17-jre AS runtime

WORKDIR /app

COPY --from=build /app/target/*.jar app.jar

EXPOSE 9092

ENTRYPOINT ["java", "-jar", "app.jar"]
