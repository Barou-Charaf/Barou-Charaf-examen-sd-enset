# Les JAR sont produits par mvn verify avant la construction des images.
FROM eclipse-temurin:17-jre-alpine
RUN addgroup -S app && adduser -S -u 10001 -G app app
WORKDIR /app
ARG MODULE
COPY ${MODULE}/target/${MODULE}-0.0.1-SNAPSHOT.jar app.jar
COPY config-repo/ /app/config-repo/
USER app
ENV JAVA_TOOL_OPTIONS="-Xms64m -Xmx384m"
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
