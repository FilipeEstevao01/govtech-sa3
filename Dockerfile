FROM maven:3.9.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN mvn -B -DskipTests package
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/target/govtech.jar /app/govtech.jar
USER 10001:10001
ENTRYPOINT ["java","-cp","/app/govtech.jar"]
CMD ["br.govtech.Server"]
