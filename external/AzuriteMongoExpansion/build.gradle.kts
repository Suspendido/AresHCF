plugins {
    java
    id("com.github.johnrengelman.shadow") version "7.1.2"
}

group = "com.covapvp.azuritecross"
version = "1.0.0"

repositories {
    mavenCentral()
    maven("https://repo.extendedclip.com/content/repositories/placeholderapi/")
}

dependencies {
    compileOnly(files("../../libs/spigots/1.8.8.jar"))
    compileOnly("me.clip:placeholderapi:2.11.6")
    implementation("org.mongodb:mongo-java-driver:3.12.10")
}

tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
    sourceCompatibility = "1.8"
    targetCompatibility = "1.8"
}

tasks.jar {
    enabled = false
}

tasks.shadowJar {
    archiveBaseName.set("AzuriteMongoExpansion")
    archiveClassifier.set("")
    minimize()
}

tasks.build {
    dependsOn(tasks.shadowJar)
}
