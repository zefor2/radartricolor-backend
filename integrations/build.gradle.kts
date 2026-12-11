plugins {
    id("radar.java-conventions")
}

dependencies {
    api(project(":core"))
    implementation(libs.rome)
    implementation("org.springframework:spring-web")
    implementation(platform(libs.resilience4j.bom))
    implementation("io.github.resilience4j:resilience4j-retry")
    implementation("io.github.resilience4j:resilience4j-circuitbreaker")
    implementation("org.slf4j:slf4j-api")

    testImplementation(libs.wiremock)
    testRuntimeOnly("org.slf4j:slf4j-simple")
}
