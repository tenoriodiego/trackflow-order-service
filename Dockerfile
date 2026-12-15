
# =============================================
# BUILD STAGE
# =============================================

FROM maven:3.9-eclipse-temurin-21 AS build

WORKDIR /app

# Diagnóstico de conectividade com o Maven Central
RUN jshell --feedback concise -e 'var urls = new String[]{"https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot-starter-parent/4.1.1/spring-boot-starter-parent-4.1.1.pom", "https://repo1.maven.org/maven2/org/springframework/boot/spring-boot-starter-parent/4.1.1/spring-boot-starter-parent-4.1.1.pom"}; for (var address : urls) { try { var connection = (java.net.HttpURLConnection) new java.net.URL(address).openConnection(); connection.setConnectTimeout(15000); connection.setReadTimeout(15000); var status = connection.getResponseCode(); System.out.println("URL: " + address + " | HTTP STATUS: " + status + " | SERVER: " + connection.getHeaderField("Server")); var stream = status >= 400 ? connection.getErrorStream() : connection.getInputStream(); if (stream != null) { try (var reader = new java.io.BufferedReader(new java.io.InputStreamReader(stream))) { reader.lines().limit(10).forEach(System.out::println); } } connection.disconnect(); } catch (Exception exception) { System.out.println("ERRO: " + exception.getMessage()); } }'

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
