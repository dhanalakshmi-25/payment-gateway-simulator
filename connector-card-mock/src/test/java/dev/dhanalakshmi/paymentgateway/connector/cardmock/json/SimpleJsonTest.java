package dev.dhanalakshmi.paymentgateway.connector.cardmock.json;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class SimpleJsonTest {

    @Test
    void roundTripsStringAndNumberFields() {
        String json = SimpleJson.toJson(Map.of("status", "APPROVED", "code", 200));

        Map<String, String> parsed = SimpleJson.parseFlatObject(json);

        assertThat(parsed).containsEntry("status", "APPROVED").containsEntry("code", "200");
    }

    @Test
    void omitsNullFieldsFromTheParsedResult() {
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("status", "DECLINED");
        fields.put("declineReason", null);

        Map<String, String> parsed = SimpleJson.parseFlatObject(SimpleJson.toJson(fields));

        assertThat(parsed).containsEntry("status", "DECLINED");
        assertThat(parsed).doesNotContainKey("declineReason");
    }

    @Test
    void escapesAndUnescapesQuotesAndBackslashes() {
        String json = SimpleJson.toJson(Map.of("message", "said \"hi\" with a \\ backslash"));

        Map<String, String> parsed = SimpleJson.parseFlatObject(json);

        assertThat(parsed.get("message")).isEqualTo("said \"hi\" with a \\ backslash");
    }
}
