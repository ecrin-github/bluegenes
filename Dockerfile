# syntax=docker/dockerfile:1
FROM node:lts-alpine AS bluegenes_build

WORKDIR /bluegenes
COPY . .

RUN apk update && \
    apk add openjdk11 leiningen git;
# No ENV JAVA_HOME override here: apk's openjdk11 puts `java` on PATH already,
# and the Debian-style "-amd64" path previously hardcoded here doesn't exist
# on this Alpine-based image, which broke `lein`'s own java invocation.

# Alpine's leiningen package ships /usr/bin/lein with LEIN_VERSION hardcoded to
# "2.12.1-SNAPSHOT", but the jar it actually installs is versioned after the
# real package (e.g. leiningen-2.13.1-standalone.jar), so `lein` can't find its
# own jar ("Could not find or load main class clojure.main"). Symlink whatever
# jar is actually installed to the filename the script expects.
RUN ln -sf /usr/share/java/leiningen-*-standalone.jar /usr/share/java/leiningen-2.12.1-SNAPSHOT-standalone.jar

RUN npm install;

RUN lein uberjar;

EXPOSE 5000
# Reset WORKDIR to / (matching the original distroless-based Dockerfile) so relative
# paths BlueGenes resolves at runtime (e.g. "./tools") match compose.yaml's mount
# target of /tools, instead of resolving under /bluegenes and never touching it.
WORKDIR /
CMD ["java", "-jar", "/bluegenes/target/bluegenes.jar"]
