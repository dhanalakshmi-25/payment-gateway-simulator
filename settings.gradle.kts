rootProject.name = "payment-gateway-simulator"

include(
    "gateway-api",
    "gateway-core",
    "connector-spi",
    "connector-card-mock",
    "connector-iso8583",
    "tokenization",
    "mock-switch",
)
