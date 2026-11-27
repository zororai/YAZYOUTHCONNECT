# Youth Connect - Java API
# Build stage: compile and package with the Maven wrapper
FROM eclipse-temurin:17-jdk AS build
WORKDIR /src
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -B -q dependency:go-offline
COPY src/ src/
RUN ./mvnw -B -q package -DskipTests && cp target/youthconnect-*.jar /app.jar

# Runtime stage: small JRE image, non-root user
FROM eclipse-temurin:17-jre
WORKDIR /app
RUN useradd --system --uid 1001 youthconnect && mkdir -p /app/media && chown youthconnect /app/media
COPY --from=build /app.jar /app/app.jar
USER youthconnect
ENV PORT=8000 \
    MEDIA_ROOT=/app/media \
    JAVA_OPTS="-XX:MaxRAMPercentage=75"
EXPOSE 8000
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
