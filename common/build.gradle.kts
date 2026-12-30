plugins {
    `java-library`
}

dependencies {
    // ApiResponse/ErrorCode/GlobalExceptionHandler use Spring MVC + Jackson types.
    api("org.springframework:spring-web")
    implementation("org.springframework:spring-context")
    implementation("com.fasterxml.jackson.core:jackson-databind")
    implementation("org.slf4j:slf4j-api")

    // JwtSupport: shared by auth-service (issue) and api-gateway (verify).
    api("io.jsonwebtoken:jjwt-api:0.12.6")
    runtimeOnly("io.jsonwebtoken:jjwt-impl:0.12.6")
    runtimeOnly("io.jsonwebtoken:jjwt-jackson:0.12.6")
}
