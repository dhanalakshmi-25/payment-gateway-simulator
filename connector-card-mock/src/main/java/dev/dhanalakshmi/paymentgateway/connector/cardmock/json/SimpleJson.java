package dev.dhanalakshmi.paymentgateway.connector.cardmock.json;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Hand-rolled encode/decode for the flat, both-ends-owned JSON wire protocol between
 * {@code RestCardConnector} and the bundled mock bank — not a general-purpose JSON library,
 * and never used to parse anything from outside this module.
 */
public final class SimpleJson {

    private static final Pattern FIELD_PATTERN = Pattern.compile(
            "\"(\\w+)\"\\s*:\\s*(?:\"((?:[^\"\\\\]|\\\\.)*)\"|(-?\\d+(?:\\.\\d+)?)|null)");

    private SimpleJson() {
    }

    public static String toJson(Map<String, Object> fields) {
        StringBuilder json = new StringBuilder("{");
        boolean first = true;
        for (Map.Entry<String, Object> entry : fields.entrySet()) {
            if (!first) {
                json.append(",");
            }
            first = false;
            json.append('"').append(entry.getKey()).append("\":");
            Object value = entry.getValue();
            if (value == null) {
                json.append("null");
            } else if (value instanceof Number) {
                json.append(value);
            } else {
                json.append('"').append(escape(value.toString())).append('"');
            }
        }
        return json.append("}").toString();
    }

    public static Map<String, String> parseFlatObject(String json) {
        Map<String, String> fields = new LinkedHashMap<>();
        Matcher matcher = FIELD_PATTERN.matcher(json);
        while (matcher.find()) {
            String key = matcher.group(1);
            String stringValue = matcher.group(2);
            String numberValue = matcher.group(3);
            if (stringValue != null) {
                fields.put(key, unescape(stringValue));
            } else if (numberValue != null) {
                fields.put(key, numberValue);
            }
        }
        return fields;
    }

    private static String escape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private static String unescape(String value) {
        return value.replace("\\\"", "\"").replace("\\\\", "\\");
    }
}
