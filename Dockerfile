FROM --platform=$BUILDPLATFORM gradle:9.9.4-jdk17-noble AS build

COPY --chown=gradle:gradle . /home/gradle/
WORKDIR /home/gradle/
# Replace project.version=staging with project.version=commit@hash
RUN git config --global --add safe.directory "*" \
    && rev=$(git rev-parse --short --verify HEAD) \
    && sed -i "s/\(project.version=\)staging$/\1commit@$rev/g" src/main/resources/application.properties \
    || echo "WARNING: could not set project.version from git, keeping the current value" >&2
# Build jar
RUN gradle shadowJar --no-daemon


FROM eclipse-temurin:21.0.13.1_2-jre-noble AS deploy

ENV PYTHONDONTWRITEBYTECODE=1 \
    PYTHONUNBUFFERED=1 \
    PATH="${PATH}:/scat/bin"

RUN groupadd -r -g 2000 java && useradd -m -d /home/java/ -s /bin/bash -u 2000 -r -g java java \
    && apt-get update \
    && apt-get upgrade -y \
    && apt-get install -y tshark python3 python3-venv --no-install-recommends \
    && rm -rf /var/lib/apt/lists/*

# Install scat
COPY requirements-scat.txt /tmp/
RUN python3 -m venv /scat \
    && /scat/bin/python -m pip install --no-cache-dir -r /tmp/requirements-scat.txt

# Last, so that a new jar doesn't invalidate the layers above.
# CI replaces the build stage with a prebuilt jar, keep this path in sync with docker.yaml
COPY --from=build /home/gradle/build/libs/*-all.jar /app/uecapabilityparser.jar

USER java
WORKDIR /home/java
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=70.0 -XX:+UnlockExperimentalVMOptions -XX:+UseShenandoahGC -XX:ShenandoahUncommitDelay=30000 -XX:ShenandoahGuaranteedGCInterval=60000"

ENTRYPOINT [ "java", "-jar", "/app/uecapabilityparser.jar" ]
