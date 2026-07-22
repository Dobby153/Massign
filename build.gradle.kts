plugins {
    id("java")
    id("com.gradleup.shadow") version "9.6.0"
}

group = "com.massign.scanner"
version = "1.0.0"

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(17))
    }
}

repositories {
    mavenCentral()
}

dependencies {
    compileOnly("net.portswigger.burp.extensions:montoya-api:2025.5")

    implementation("com.fasterxml.jackson.core:jackson-databind:2.17.2")

    testImplementation("net.portswigger.burp.extensions:montoya-api:2025.5")
    testImplementation(platform("org.junit:junit-bom:5.10.2"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
}

tasks.shadowJar {
    archiveBaseName.set("massign")
    archiveClassifier.set("")
    relocate("com.fasterxml.jackson", "com.massign.scanner.shaded.jackson")
}

tasks.build {
    dependsOn(tasks.shadowJar)
}
