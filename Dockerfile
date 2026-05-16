# Multi-stage: build fat JAR with Maven, run on a slim JRE-only image.
# Share this file + pom.xml + src/ (or the whole repo) so others can `docker build -t kbase-api .`

FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN mvn -q -e package -DskipTests

FROM eclipse-temurin:21-jre-jammy
WORKDIR /app
RUN groupadd --system kbase && useradd --system --gid kbase kbase
COPY --from=build /app/target/kbase-api-0.0.1-SNAPSHOT.jar app.jar
RUN chown kbase:kbase app.jar
USER kbase:kbase
EXPOSE 7070
ENV JAVA_OPTS=""
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
