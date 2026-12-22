package dev.dhanalakshmi.paymentgateway.tokenization.crypto;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PayloadCipherTest {

    @Test
    void decryptsExactlyWhatWasEncrypted() {
        PayloadCipher cipher = new PayloadCipher(PayloadCipher.generateKey());

        byte[] encrypted = cipher.encrypt("4111111111111111|12|2030");

        assertThat(cipher.decrypt(encrypted)).isEqualTo("4111111111111111|12|2030");
    }

    @Test
    void encryptingTheSamePlaintextTwiceProducesDifferentCiphertext() {
        PayloadCipher cipher = new PayloadCipher(PayloadCipher.generateKey());

        byte[] first = cipher.encrypt("same-plaintext");
        byte[] second = cipher.encrypt("same-plaintext");

        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void rejectsAKeyOfTheWrongLength() {
        assertThatThrownBy(() -> new PayloadCipher(new byte[16])).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void detectsTamperedCiphertext() {
        PayloadCipher cipher = new PayloadCipher(PayloadCipher.generateKey());
        byte[] encrypted = cipher.encrypt("4111111111111111|12|2030");
        encrypted[encrypted.length - 1] ^= 0x01;

        assertThatThrownBy(() -> cipher.decrypt(encrypted)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void cannotDecryptWithADifferentKey() {
        PayloadCipher encryptingCipher = new PayloadCipher(PayloadCipher.generateKey());
        PayloadCipher otherCipher = new PayloadCipher(PayloadCipher.generateKey());

        byte[] encrypted = encryptingCipher.encrypt("4111111111111111|12|2030");

        assertThatThrownBy(() -> otherCipher.decrypt(encrypted)).isInstanceOf(IllegalStateException.class);
    }
}
