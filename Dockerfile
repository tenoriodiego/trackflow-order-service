
# =============================================
# BUILD STAGE
# =============================================

FROM maven:3.9-eclipse-temurin-21 AS build

WORKDIR /app

# Verifica a conectividade com o Maven Central
RUN jshell --feedback concise <<'EOF'
import java.net.*;
import java.io.*;

String[] urls = {
    "https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot-starter-parent/4.1.1/spring-boot-starter-parent-4.1.1.pom",
    "https://repo1.maven.org/maven2/org/springframework/boot/spring-boot-starter-parent/4.1.1/spring-boot-starter-parent-4.1.1.pom"
};

for (String address : urls) {
    System.out.println("\nTESTANDO: " + address);

    HttpURLConnection connection =
        (HttpURLConnection) new URL(address).openConnection();

    connection.setConnectTimeout(15000);
    connection.setReadTimeout(15000);

    int status = connection.getResponseCode();

    System.out.println("HTTP STATUS: " + status);
    System.out.println("SERVER: " + connection.getHeaderField("Server"));
    System.out.println("CONTENT-TYPE: " + connection.getContentType());

    InputStream stream = status >= 400
        ? connection.getErrorStream()
        : connection.getInputStream();

    if (stream != null) {
        System.out.println("RESPONSE:");

        try (BufferedReader reader =
                 new BufferedReader(new InputStreamReader(stream))) {
            reader.lines().limit(15).forEach(System.out::println);
        }
    }

    connection.disconnect();
}
EOF \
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
