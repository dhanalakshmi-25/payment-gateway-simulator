package dev.dhanalakshmi.paymentgateway.tokenization.domain;

public final class LuhnValidator {

    private LuhnValidator() {
    }

    public static boolean isValid(String digits) {
        if (digits == null || digits.isBlank() || !digits.chars().allMatch(Character::isDigit)) {
            return false;
        }

        int sum = 0;
        boolean doubleDigit = false;
        for (int i = digits.length() - 1; i >= 0; i--) {
            int digit = digits.charAt(i) - '0';
            if (doubleDigit) {
                digit *= 2;
                if (digit > 9) {
                    digit -= 9;
                }
            }
            sum += digit;
            doubleDigit = !doubleDigit;
        }
        return sum % 10 == 0;
    }
}
