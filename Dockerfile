FROM maven:3.9-eclipse-temurin-21 AS build

WORKDIR /workspace
COPY pom.xml .
COPY src ./src
RUN mvn --batch-mode --no-transfer-progress -Pdocker-build clean verify

FROM tomcat:10.1-jdk21-temurin

ENV LANG=C.UTF-8 \
    LC_ALL=C.UTF-8 \
    JAVA_OPTS="-Dfile.encoding=UTF-8 -Dsun.jnu.encoding=UTF-8"

COPY --from=build /workspace/target/techstore.war /usr/local/tomcat/webapps/ROOT.war

EXPOSE 8080