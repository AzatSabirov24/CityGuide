# Образ Ktor-сервера. Jar собирается на компьютере разработчика (deploy/deploy.sh):
# в Docker пришлось бы ставить Android SDK, без него Gradle не открывает проект.
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY server.jar /app/server.jar
# Половина памяти сервера под JVM: остальное нужно базе и маршрутам
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=50"
EXPOSE 8080
CMD ["java", "-jar", "/app/server.jar"]
