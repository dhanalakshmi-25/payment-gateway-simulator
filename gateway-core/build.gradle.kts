plugins {
    `java-library`
}

description = "Domain model: orders, payments, double-entry ledger, idempotency."

dependencies {
    api(project(":connector-spi"))
}
