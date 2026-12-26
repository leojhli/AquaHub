FROM node:22-alpine AS pages
WORKDIR /app
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

FROM maven:3.9-eclipse-temurin-21 AS server
WORKDIR /app
COPY backend/pom.xml ./
RUN mvn -q -B dependency:go-offline
COPY backend/src ./src
COPY --from=pages /app/dist ./src/main/resources/static
RUN mvn -q -B package -DskipTests

FROM eclipse-temurin:21-jre
RUN useradd --system club
WORKDIR /app
COPY --from=server /app/target/aquahub-*.jar /tmp/app.jar
# Starting once here saves the loaded classes to a file, which makes every later start much faster.
# The options must match the ones below, or Java ignores the file. No database is needed for it.
ENV JAVA_TOOL_OPTIONS="-XX:+UseSerialGC -XX:TieredStopAtLevel=1 -XX:MaxRAMPercentage=60"
RUN java -Djarmode=tools -jar /tmp/app.jar extract --destination . \
    && java -XX:ArchiveClassesAtExit=app.jsa -Dspring.context.exit=onRefresh \
        -Dspring.flyway.enabled=false -jar app.jar
USER club
EXPOSE 8080
ENTRYPOINT ["java", "-XX:SharedArchiveFile=app.jsa", "-jar", "app.jar"]
