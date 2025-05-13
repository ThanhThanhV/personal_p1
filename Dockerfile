FROM registry.xdp.vn:5000/openjdk:19-jdk-alpine-msfonts
LABEL maintainer="ducta286@gmail.com"

COPY build/libs/*.jar /ngs/
COPY build/resources/main/* /ngs/config/
ENTRYPOINT exec java $JAVA_OPTS -Djava.security.egd=file:/dev/./urandom -jar /ngs/application-1.0.0.jar
