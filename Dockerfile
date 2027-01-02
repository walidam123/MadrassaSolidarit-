FROM maven:3.9-eclipse-temurin-17 AS build
ARG MODULE
ENV MAVEN_OPTS="-Xmx384m -XX:+UseSerialGC"
WORKDIR /build
COPY . .
RUN --mount=type=cache,target=/root/.m2 mvn -B -q -pl ${MODULE} -am package -DskipTests

FROM eclipse-temurin:17-jre-alpine
ARG MODULE
WORKDIR /app
RUN addgroup -S app && adduser -S app -G app
COPY --from=build /build/${MODULE}/target/${MODULE}-*.jar /tmp/
RUN mv /tmp/${MODULE}-1.0.0-SNAPSHOT.jar /app/app.jar && rm -rf /tmp/*.jar* && chown app:app /app/app.jar
USER app
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
