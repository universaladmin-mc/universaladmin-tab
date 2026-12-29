package dev.universaladmin.tab;

import dev.universaladmin.core.UniversalAdminProvider;

/** The extension API version of the UniversalAdmin that runs - what this extension may use of it. */
final class ApiVersion {

    private ApiVersion() {
    }

    /** Read at runtime: the compiler would copy the constant's value into this class otherwise. */
    static String running() {
        try {
            return (String) UniversalAdminProvider.class.getField("API_VERSION").get(null);
        } catch (ReflectiveOperationException e) {
            return "0";
        }
    }

    static boolean atLeast(String required) {
        return compare(running(), required) >= 0;
    }

    /** Compares "major.minor" version strings numerically; a suffix ("2.0-beta") does not count. */
    static int compare(String version, String required) {
        String[] have = version.split("\\.");
        String[] need = required.split("\\.");
        for (int i = 0; i < Math.max(have.length, need.length); i++) {
            int a = i < have.length ? number(have[i]) : 0;
            int b = i < need.length ? number(need[i]) : 0;
            if (a != b) {
                return Integer.compare(a, b);
            }
        }
        return 0;
    }

    private static int number(String part) {
        int end = 0;
        while (end < part.length() && end < 9 && Character.isDigit(part.charAt(end))) {
            end++;
        }
        return end == 0 ? 0 : Integer.parseInt(part.substring(0, end));
    }
}
