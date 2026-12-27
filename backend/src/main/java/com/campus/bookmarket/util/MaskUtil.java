package com.campus.bookmarket.util;

public final class MaskUtil {

    private MaskUtil() {
    }

    public static String phone(String phone) {
        if (phone == null || phone.length() < 7) {
            return phone == null ? "" : "***";
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }

    public static String email(String email) {
        if (email == null || !email.contains("@")) {
            return email == null ? "" : "***";
        }
        int at = email.indexOf('@');
        String name = email.substring(0, at);
        String prefix = name.length() <= 1 ? "*" : name.charAt(0) + "***";
        return prefix + email.substring(at);
    }
}
