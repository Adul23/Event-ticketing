package kz.kbtu.ticketing.booking.payment;

/** Small helpers for a card number. Nothing here stores or logs the number. */
public final class CardNumbers {

    private CardNumbers() {
    }

    /** "4000 0000 0000 0002" -> "4000000000000002" */
    public static String digitsOnly(String cardNumber) {
        return cardNumber == null ? "" : cardNumber.replaceAll("[\\s-]", "");
    }

    /** 12-19 digits and a correct Luhn check digit (catches typos). */
    public static boolean isWellFormed(String digits) {
        if (!digits.matches("\\d{12,19}")) {
            return false;
        }
        int sum = 0;
        boolean doubleIt = false;
        for (int i = digits.length() - 1; i >= 0; i--) {
            int d = digits.charAt(i) - '0';
            if (doubleIt) {
                d *= 2;
                if (d > 9) {
                    d -= 9;
                }
            }
            sum += d;
            doubleIt = !doubleIt;
        }
        return sum % 10 == 0;
    }

    public static String last4(String cardNumber) {
        String digits = digitsOnly(cardNumber);
        return digits.substring(digits.length() - 4);
    }
}
