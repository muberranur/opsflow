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

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
