# Migration Report: acp-test

## Summary

- **Strategy:** Spring Compatibility (`quarkus-spring-web`, `quarkus-spring-data-jpa`)
- **Agent:** Claude
- **Model:** claude-sonnet-4-6
- **Modules completed:** 4/4 (build, code, testing, cleanup)
- **Checks passed:** 6/6

## Changes by Module

| Module | Files changed | Key changes |
|--------|--------------|-------------|
| build | `pom.xml`, `application.properties`, `.gitignore` | Replaced Spring Boot parent with Quarkus 3.22.3 BOM; replaced starters with `quarkus-spring-web`, `quarkus-spring-data-jpa`, `quarkus-jdbc-h2`, `quarkus-rest-jackson`; replaced `spring-boot-maven-plugin` with `quarkus-maven-plugin`; added compiler/surefire plugins, native profile; migrated datasource/JPA properties |
| code | `SpringAcpTestApplication.java` | Removed `@SpringBootApplication` + `SpringApplication.run()` (replaced with empty stub); all other source files unchanged under Spring compat |
| testing | `GreetingControllerTest.java` | Replaced `@SpringBootTest` + `MockMvc` with `@QuarkusTest` + REST Assured |
| cleanup | — | No orphaned imports (Spring compat imports are intentional); no stale config |

## Validation Results

| Check | Result | Notes |
|-------|--------|-------|
| Builds | PASS | Requires `-Dnet.bytebuddy.experimental=true` (see Known Issues below) |
| No Spring deps | PASS | Zero `org.springframework` in pom.xml |
| Has Quarkus | PASS | Quarkus BOM 3.22.3 + 4 extensions |
| Tests pass | PASS | 3/3 tests pass (`@QuarkusTest` + REST Assured) |
| Starts up | PASS | Confirmed via test run: started in 3.274s on port 8081 |
| No leftover templates | PASS | No Thymeleaf/JSP templates in original project |

## Unmigrated Code (TODOs)

| File | Line | What | Why not migrated |
|------|------|------|-----------------|
| `application.properties` | 4 | `spring.h2.console.enabled` | No built-in H2 console in Quarkus; use `/q/dev-ui` in dev mode for database tooling |

## Removed Code

| File | What was removed | Justification |
|------|-----------------|---------------|
| `SpringAcpTestApplication.java` | `@SpringBootApplication` + `SpringApplication.run()` | Quarkus auto-generates a main class; no entry-point class required. File replaced with empty stub. |

## Known Issues

### Java 26 + Byte Buddy incompatibility

Quarkus 3.22.3 bundles Hibernate ORM which uses Byte Buddy for proxy generation. Byte Buddy in this version officially supports up to Java 24. Running on Java 26 requires:

```bash
# Add to MAVEN_OPTS permanently:
export MAVEN_OPTS="-Dnet.bytebuddy.experimental=true"

# Or pass on each Maven invocation:
mvn clean package -Dnet.bytebuddy.experimental=true
mvn test -Dnet.bytebuddy.experimental=true
```

This will be resolved when Quarkus ships with a Byte Buddy version that officially supports Java 26. The note is recorded in `pom.xml` as well.

## Skill Improvement Suggestions

- The `dependency-map.md` reference should note that `quarkus-spring-web` requires `quarkus-rest-jackson` (or `quarkus-resteasy-jackson`) as a mandatory companion dependency — this is not obvious and caused a build failure.
- Consider adding a note about Java 26 / Byte Buddy compatibility in the JDK module or build module.
