# Backend image for production (built from the repository root: docker build -f backend/Dockerfile .).
# Stage 1 builds the jar with the Maven wrapper (Maven Central only, see .mvn/settings.xml); tests run in CI.
FROM eclipse-temurin:25-jdk AS build
WORKDIR /build
COPY backend/.mvn .mvn
COPY backend/mvnw backend/pom.xml ./
RUN chmod +x mvnw && ./mvnw -B -ntp dependency:go-offline
COPY backend/src src
RUN ./mvnw -B -ntp -DskipTests package && cp target/gift-shop-backend-*.jar app.jar

# Stage 2: only the Java runtime and the jar, run as an unprivileged user.
FROM eclipse-temurin:25-jre
RUN useradd --system --uid 10001 --home-dir /app giftshop && mkdir -p /app/data && chown -R giftshop /app
WORKDIR /app
COPY --from=build /build/app.jar app.jar
USER giftshop
ENV SPRING_PROFILES_ACTIVE=prod \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=70 -XX:+ExitOnOutOfMemoryError" \
    MEDIA_FOLDER=/app/data/uploads
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
