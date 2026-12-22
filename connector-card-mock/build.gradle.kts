plugins {
    `java-library`
}

description = "REST AcquirerConnector implementation + its bundled mock bank."

dependencies {
    api(project(":connector-spi"))
    implementation(libs.spring.boot.starter.web)
}
