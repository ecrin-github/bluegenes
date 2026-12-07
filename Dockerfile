# syntax=docker/dockerfile:1
FROM node:lts-alpine AS bluegenes_build

WORKDIR /bluegenes
COPY . .

RUN apk update && \
    apk add openjdk11 leiningen git;
# No ENV JAVA_HOME override here: apk's openjdk11 puts `java` on PATH already,
# and the Debian-style "-amd64" path previously hardcoded here doesn't exist
# on this Alpine-based image, which broke `lein`'s own java invocation.

RUN npm install;

RUN lein uberjar;

EXPOSE 5000
# Reset WORKDIR to / (matching the original distroless-based Dockerfile) so relative
# paths BlueGenes resolves at runtime (e.g. "./tools") match compose.yaml's mount
# target of /tools, instead of resolving under /bluegenes and never touching it.
WORKDIR /
CMD ["java", "-jar", "/bluegenes/target/bluegenes.jar"]
