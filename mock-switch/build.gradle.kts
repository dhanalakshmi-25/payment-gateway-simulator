plugins {
    `java-library`
    application
}

description = "Standalone TCP mock switch speaking this repo's own ISO 8583 field layout."

application {
    mainClass.set("dev.dhanalakshmi.paymentgateway.mockswitch.MockSwitchServerApp")
}

dependencies {
    implementation(libs.jpos)
}
