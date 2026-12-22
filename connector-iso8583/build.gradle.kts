plugins {
    `java-library`
}

description = "ISO 8583/jPOS AcquirerConnector implementation: channel pooling + heartbeat."

dependencies {
    api(project(":connector-spi"))
    implementation(libs.jpos)
    testImplementation(project(":mock-switch"))
}
