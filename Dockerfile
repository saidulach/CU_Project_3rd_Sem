# Build stage: compile the zero-dependency Java code.
FROM eclipse-temurin:17-jdk AS build
WORKDIR /app
COPY src ./src
RUN mkdir -p out && javac -d out $(find src -name "*.java")

# Run stage: small JRE image, same code, same data layout.
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/out ./out
COPY web ./web
COPY data ./data
EXPOSE 8080
CMD ["java", "-cp", "out", "com.logismart.Main"]
