package dev.dhanalakshmi.paymentgateway.tokenization.infrastructure;

import dev.dhanalakshmi.paymentgateway.tokenization.domain.BinLookup;
import dev.dhanalakshmi.paymentgateway.tokenization.domain.CardNetwork;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class StaticBinLookup implements BinLookup {

    private final List<Map.Entry<String, CardNetwork>> prefixesByLengthDescending;

    public StaticBinLookup() {
        Map<String, CardNetwork> prefixes = new LinkedHashMap<>();
        prefixes.put("411111", CardNetwork.VISA);
        prefixes.put("4", CardNetwork.VISA);
        prefixes.put("555555", CardNetwork.MASTERCARD);
        prefixes.put("51", CardNetwork.MASTERCARD);
        prefixes.put("52", CardNetwork.MASTERCARD);
        prefixes.put("53", CardNetwork.MASTERCARD);
        prefixes.put("54", CardNetwork.MASTERCARD);
        prefixes.put("55", CardNetwork.MASTERCARD);
        prefixes.put("508500", CardNetwork.RUPAY);
        prefixes.put("6521", CardNetwork.RUPAY);
        prefixes.put("340000", CardNetwork.AMEX);
        prefixes.put("34", CardNetwork.AMEX);
        prefixes.put("37", CardNetwork.AMEX);
        prefixes.put("300000", CardNetwork.DINERS);
        prefixes.put("36", CardNetwork.DINERS);

        this.prefixesByLengthDescending = prefixes.entrySet().stream()
                .sorted(Comparator.<Map.Entry<String, CardNetwork>>comparingInt(e -> e.getKey().length()).reversed())
                .toList();
    }

    @Override
    public CardNetwork lookup(String pan) {
        for (Map.Entry<String, CardNetwork> entry : prefixesByLengthDescending) {
            if (pan.startsWith(entry.getKey())) {
                return entry.getValue();
            }
        }
        return CardNetwork.UNKNOWN;
    }
}
