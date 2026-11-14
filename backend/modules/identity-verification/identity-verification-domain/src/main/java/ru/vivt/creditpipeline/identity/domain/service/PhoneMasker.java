package ru.vivt.creditpipeline.identity.domain.service;

/** Маска телефона для ответа {@code start}: {@code +7 *** 45-67}. */
public final class PhoneMasker {

    public static String mask(String phone) {
        if (phone == null || phone.isBlank()) {
            return "***";
        }
        String digits = phone.replaceAll("\\D", "");
        if (digits.length() < 4) {
            return "***";
        }
        String tail = digits.substring(digits.length() - 4);
        String grouped = tail.substring(0, 2) + "-" + tail.substring(2);
        if (digits.length() == 11 && digits.charAt(0) == '7') {
            return "+7 *** " + grouped;
        }
        return "*** " + grouped;
    }

    private PhoneMasker() {}
}
