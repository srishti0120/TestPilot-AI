FROM maven:3.9.9-eclipse-temurin-21

# Create unprivileged user for executing untrusted uploaded Java code
RUN groupadd -g 10001 testpilot && \
    useradd -u 10001 -g 10001 -m -s /bin/bash testpilot

# Pre-warm Maven repository cache so containers can execute with --network=none
WORKDIR /opt/cache-build
COPY pom-cache.xml /opt/cache-build/pom.xml
RUN mkdir -p /opt/cache-build/src/main/java/com/cache /opt/cache-build/src/test/java/com/cache && \
    printf 'package com.cache;\npublic class Warmup { public int add(int a, int b) { return a + b; } }\n' > /opt/cache-build/src/main/java/com/cache/Warmup.java && \
    printf 'package com.cache;\nimport org.junit.jupiter.api.Test;\nimport static org.junit.jupiter.api.Assertions.*;\nclass WarmupTest { @Test void adds() { assertEquals(3, new Warmup().add(1, 2)); } }\n' > /opt/cache-build/src/test/java/com/cache/WarmupTest.java && \
    mvn -B -Dmaven.repo.local=/opt/m2-repo test org.pitest:pitest-maven:mutationCoverage && \
    rm -rf /opt/cache-build && \
    chmod -R a+rX /opt/m2-repo

RUN mkdir -p /workspace && chown -R testpilot:testpilot /workspace

USER testpilot
WORKDIR /workspace

CMD ["mvn", "--version"]
