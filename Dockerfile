# ===== FASE 1: BUILD =====
# Immagine con Maven + Java 21: serve SOLO per compilare e creare il .jar
# (esiste sia per Intel sia per ARM → va bene anche su Oracle)
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app

# prima solo il pom.xml: Docker "ricorda" le dipendenze scaricate,
# così se cambi solo il codice non le riscarica ogni volta
COPY pom.xml .
RUN mvn dependency:go-offline -B

# poi il codice e la build del jar (i test li lanci tu in IntelliJ prima del push)
COPY src ./src
RUN mvn package -DskipTests -B

# ===== FASE 2: RUN =====
# Immagine leggera con SOLO Java 21 (JRE): niente Maven, niente codice sorgente
FROM eclipse-temurin:21-jre
WORKDIR /app

# prendo dalla fase 1 solo il jar finale
COPY --from=build /app/target/*.jar app.jar

# l'app ascolta sulla porta 8080 (quella di Spring Boot)
EXPOSE 8080

# comando che parte quando avvii il container
ENTRYPOINT ["java", "-jar", "app.jar"]