plugins {
    id("org.springframework.boot")
}

dependencies {
    implementation(platform("org.springframework.cloud:spring-cloud-dependencies:2023.0.0"))

    // JwtSupport/Role — verification only, gateway never issues tokens.
    implementation(project(":common"))

    implementation("org.springframework.cloud:spring-cloud-starter-gateway")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("io.micrometer:micrometer-registry-prometheus")
}
