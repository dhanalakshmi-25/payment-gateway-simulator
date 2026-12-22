FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace
COPY . .
RUN ./gradlew :connector-card-mock:installDist --no-daemon

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /workspace/connector-card-mock/build/install/connector-card-mock /app
EXPOSE 18081
ENTRYPOINT ["/app/bin/connector-card-mock"]
