plugins {
    `java-library`
    application
}

description = "REST AcquirerConnector implementation + its bundled mock bank."

application {
    mainClass.set("dev.dhanalakshmi.paymentgateway.connector.cardmock.mockbank.MockBankServerApp")
}

dependencies {
    api(project(":connector-spi"))
}
