
# =============================================
# BUILD STAGE
# =============================================

FROM maven:3.9-eclipse-temurin-21 AS build

WORKDIR /app

# Verifica a conectividade com o Maven Central
RUN printf '%s\n' \
    'import java.net.*;' \
    'var url = new URL("https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot-starter-parent/4.1.1/spring-boot-starter-parent-4.1.1.pom");' \
    'var connection = (HttpURLConnection) url.openConnection();' \
    'connection.setConnectTimeout(15000);' \
    'connection.setReadTimeout(15000);' \
    'System.out.println("MAVEN CENTRAL HTTP STATUS: " + connection.getResponseCode());' \
    | jshell --feedback concise -

COPY pom.xml .

COPY src ./src

RUN mvn -U clean package -DskipTests

# =============================================
# RUNTIME STAGE
# =============================================

FROM eclipse-temurin:21-jre

WORKDIR /app

COPY --from=build /app/target/*.jar app.jar

EXPOSE 8081

ENTRYPOINT ["java", "-jar", "app.jar"]
