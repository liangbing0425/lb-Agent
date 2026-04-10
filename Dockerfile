# 多阶段构建 - 第一阶段：编译
FROM maven:3.9-amazoncorretto-21 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN mvn clean package -DskipTests

# 第二阶段：运行
FROM amazoncorretto:21-alpine
WORKDIR /app
COPY --from=build /app/target/lb-ai-agent-0.0.1-SNAPSHOT.jar app.jar
COPY tmp ./tmp

EXPOSE 8123

ENV JAVA_OPTS="-Xms512m -Xmx1024m -XX:+UseG1GC"

CMD java $JAVA_OPTS -jar app.jar --spring.profiles.active=prod