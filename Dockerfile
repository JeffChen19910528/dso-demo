# ---- build ----
FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B -q dependency:resolve-plugins dependency:resolve
COPY src ./src
RUN mvn -B -q package -DskipTests && \
    java -Djarmode=tools -jar target/demo-0.0.1-SNAPSHOT.jar extract --destination target/app && \
    mv target/app/demo-0.0.1-SNAPSHOT.jar target/app/demo.jar

# ---- runtime ----
FROM eclipse-temurin:25-jre-alpine
RUN apk upgrade --no-cache && \
    addgroup -S -g 10001 app && adduser -S -u 10001 -G app -H app
WORKDIR /app
COPY --from=build /app/target/app/ ./

# Container-aware JVM settings sized for small pods
ENV JVM_OPTS="-XX:+UseSerialGC -XX:MaxRAMPercentage=50 -XX:+UseCompactObjectHeaders -Xss512k -XX:+ExitOnOutOfMemoryError"

# Training run: records an AOT cache so startup is faster under tight CPU limits
RUN java $JVM_OPTS -XX:AOTCacheOutput=app.aot -Dspring.context.exit=onRefresh -jar demo.jar

USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["sh", "-c", "exec java $JVM_OPTS -XX:AOTCache=app.aot -jar demo.jar"]
