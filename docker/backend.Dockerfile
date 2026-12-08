# syntax=docker/dockerfile:1.6
# Uma só imagem com os JARs de todos os componentes; cada serviço do compose escolhe o seu (SERVICO).
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /src
COPY pom.xml .
COPY contratos/pom.xml contratos/
COPY cliente-googlemaps/pom.xml cliente-googlemaps/
COPY gateway/pom.xml gateway/
COPY servico-pedidos/pom.xml servico-pedidos/
COPY servico-recomendacao/pom.xml servico-recomendacao/
COPY servico-compra/pom.xml servico-compra/
COPY servico-gestao-municipal/pom.xml servico-gestao-municipal/
COPY servico-integracao/pom.xml servico-integracao/
COPY simuladores/pom.xml simuladores/
COPY . .
RUN --mount=type=cache,target=/root/.m2 mvn -B -ntp package -DskipTests=${SKIP_TESTS:-false} \
 && mkdir /out \
 && for m in gateway servico-pedidos servico-recomendacao servico-compra servico-gestao-municipal servico-integracao simuladores; do cp $m/target/$m.jar /out/; done

FROM eclipse-temurin:17-jre
RUN useradd -r -u 1001 parkride
WORKDIR /app
COPY --from=build /out/*.jar /app/
USER parkride
ENV JAVA_TOOL_OPTIONS="-XX:+UseSerialGC -Xss512k -XX:TieredStopAtLevel=1 -Xms64m -Xmx256m"
ENTRYPOINT ["sh", "-c", "exec java -jar /app/${SERVICO}.jar"]
