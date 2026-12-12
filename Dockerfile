# syntax=docker/dockerfile:1

# Imagem de build: JDK 21 + Maven. Necessaria porque a maquina host possui apenas o JDK 1.8.
# O codigo-fonte NAO e copiado para a imagem: o docker-compose.yml monta o projeto em
# /workspace, de modo que o container sempre compila a versao atual e grava o resultado
# (target/) no host. Assim a imagem e construida uma unica vez.
FROM maven:3.9-eclipse-temurin-21

ENV LANG=C.UTF-8 \
    MAVEN_OPTS="-Dfile.encoding=UTF-8"

WORKDIR /workspace

# javafx.classifier=win garante que o build (executado em Linux) resolva os binarios
# do JavaFX para Windows, que e a plataforma onde o app sera executado nativamente.
CMD ["mvn", "-B", "clean", "package", "-DskipTests", "-Djavafx.classifier=win"]
