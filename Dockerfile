# Spring 서버 (Railway 서비스 "spring", Root Directory: /)
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY gradlew settings.gradle build.gradle ./
COPY gradle gradle
COPY src src
RUN chmod +x gradlew && ./gradlew --no-daemon bootJar -x test

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/build/libs/*-SNAPSHOT.jar app.jar
# Railway는 쓴 메모리만큼 요금이 나가므로 힙 상한을 정해 둔다
CMD ["sh", "-c", "exec java -Xmx384m -Dserver.port=${PORT:-8080} -jar app.jar"]
