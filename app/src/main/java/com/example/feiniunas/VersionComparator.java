package com.example.feiniunas;

/** 小型语义版本比较器：接受 1.2.0、v1.2.0 和常见的预发布后缀。 */
public final class VersionComparator {
    private VersionComparator() {
    }

    public static int compare(String left, String right) {
        Version a = parse(left);
        Version b = parse(right);
        int length = Math.max(a.core.length, b.core.length);
        for (int i = 0; i < length; i++) {
            String x = i < a.core.length ? a.core[i] : "0";
            String y = i < b.core.length ? b.core[i] : "0";
            int result = compareNumeric(x, y);
            if (result != 0) return result;
        }
        if (a.preRelease.isEmpty() != b.preRelease.isEmpty()) {
            return a.preRelease.isEmpty() ? 1 : -1;
        }
        String[] x = a.preRelease.isEmpty() ? new String[0] : a.preRelease.split("\\.");
        String[] y = b.preRelease.isEmpty() ? new String[0] : b.preRelease.split("\\.");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            if (i >= x.length) return -1;
            if (i >= y.length) return 1;
            boolean xn = x[i].matches("[0-9]+");
            boolean yn = y[i].matches("[0-9]+");
            int result;
            if (xn && yn) result = compareNumeric(x[i], y[i]);
            else if (xn != yn) result = xn ? -1 : 1;
            else result = x[i].compareToIgnoreCase(y[i]);
            if (result != 0) return result;
        }
        return 0;
    }

    private static int compareNumeric(String left, String right) {
        String a = left.replaceFirst("^0+(?!$)", "");
        String b = right.replaceFirst("^0+(?!$)", "");
        if (a.length() != b.length()) return a.length() < b.length() ? -1 : 1;
        return a.compareTo(b);
    }

    private static Version parse(String value) {
        String text = value == null ? "0" : value.trim();
        if (text.length() > 1 && (text.charAt(0) == 'v' || text.charAt(0) == 'V')
                && Character.isDigit(text.charAt(1))) {
            text = text.substring(1);
        }
        int plus = text.indexOf('+');
        if (plus >= 0) text = text.substring(0, plus);
        String pre = "";
        int dash = text.indexOf('-');
        if (dash >= 0) {
            pre = text.substring(dash + 1);
            text = text.substring(0, dash);
        }
        String[] parts = text.split("\\.");
        String[] core = new String[parts.length];
        for (int i = 0; i < parts.length; i++) {
            int end = 0;
            while (end < parts[i].length() && Character.isDigit(parts[i].charAt(end))) end++;
            core[i] = end == 0 ? "0" : parts[i].substring(0, end);
        }
        return new Version(core, pre);
    }

    private static final class Version {
        final String[] core;
        final String preRelease;

        Version(String[] core, String preRelease) {
            this.core = core;
            this.preRelease = preRelease;
        }
    }
}
