# Etapa 1: build com o Maven Wrapper do projeto.
FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace

# Baixa as dependências antes de copiar o código, para o Docker reaproveitar
# esta camada enquanto o pom.xml não mudar.
COPY mvnw pom.xml ./
COPY .mvn/ .mvn/
RUN ./mvnw -B -ntp dependency:go-offline

COPY src/ src/
RUN ./mvnw -B -ntp package -DskipTests

# Etapa 2: imagem final só com o JRE e o jar, rodando com usuário sem privilégios.
FROM eclipse-temurin:21-jre
WORKDIR /app

RUN groupadd --system ministryhub && useradd --system --gid ministryhub ministryhub
COPY --from=build /workspace/target/*.jar app.jar
USER ministryhub

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
