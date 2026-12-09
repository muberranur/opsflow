# ---- Build aşaması ----
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app

# Bağımlılıkları önce indir (kaynak kod değişince tekrar indirilmesin diye ayrı katman)
COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN chmod +x mvnw && ./mvnw -B dependency:go-offline

COPY src src
RUN ./mvnw -B package -DskipTests

# ---- Çalıştırma aşaması ----
FROM eclipse-temurin:21-jre
WORKDIR /app

# Uygulamayı root olmayan kullanıcıyla çalıştır
RUN groupadd --system app && useradd --system --gid app app
COPY --from=build /app/target/*.jar app.jar
USER app

# 8080: API, 8081: actuator (health, Prometheus metrikleri)
EXPOSE 8080 8081
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
