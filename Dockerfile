FROM gradle:8.8-jdk17 AS build
WORKDIR /workspace
COPY . .
RUN gradle installDist --no-daemon

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /workspace/build/install/country-based-product-api/ /app/
EXPOSE 8080
CMD ["./bin/country-based-product-api"]

