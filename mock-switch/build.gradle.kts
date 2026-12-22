plugins {
    `java-library`
}

description = "Standalone TCP mock switch speaking this repo's own ISO 8583 field layout."

dependencies {
    implementation(libs.jpos)
}
