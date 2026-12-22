FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace
COPY . .
RUN ./gradlew :mock-switch:installDist --no-daemon

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /workspace/mock-switch/build/install/mock-switch /app
EXPOSE 18583
ENTRYPOINT ["/app/bin/mock-switch"]
