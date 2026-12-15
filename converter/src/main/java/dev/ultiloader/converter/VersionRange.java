package dev.ultiloader.converter;

/** Minimal Maven version-range check, enough for mods.toml {@code versionRange} values. */
public final class VersionRange {
    private VersionRange() {}

    /** Supports "1.21.1", "[1.21.1]", "[1.21,1.21.2)", "(,1.22)", "[1.21,)" and comma-joined unions of them. */
    public static boolean contains(String range, String version) {
        String r = range.strip();
        if (r.isEmpty() || r.equals("*")) return true;
        if (r.charAt(0) != '[' && r.charAt(0) != '(') return compare(r, version) <= 0; // soft "at least"
        int i = 0;
        while (i < r.length()) {
            int end = indexOfAny(r, i + 1);
            if (end < 0) return false;
            if (inInterval(r.substring(i, end + 1), version)) return true;
            i = end + 1;
            while (i < r.length() && (r.charAt(i) == ',' || r.charAt(i) == ' ')) i++;
        }
        return false;
    }

    private static int indexOfAny(String s, int from) {
        for (int i = from; i < s.length(); i++) if (s.charAt(i) == ']' || s.charAt(i) == ')') return i;
        return -1;
    }

    private static boolean inInterval(String iv, String v) {
        boolean loIncl = iv.charAt(0) == '[', hiIncl = iv.charAt(iv.length() - 1) == ']';
        String body = iv.substring(1, iv.length() - 1);
        int comma = body.indexOf(',');
        if (comma < 0) return compare(body.strip(), v) == 0;
        String lo = body.substring(0, comma).strip(), hi = body.substring(comma + 1).strip();
        if (!lo.isEmpty()) { int c = compare(v, lo); if (c < 0 || (c == 0 && !loIncl)) return false; }
        if (!hi.isEmpty()) { int c = compare(v, hi); if (c > 0 || (c == 0 && !hiIncl)) return false; }
        return true;
    }

    static int compare(String a, String b) {
        String[] x = a.split("[.\\-+]"), y = b.split("[.\\-+]");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            String p = i < x.length ? x[i] : "0", q = i < y.length ? y[i] : "0";
            int c;
            if (p.matches("\\d+") && q.matches("\\d+")) c = Long.compare(Long.parseLong(p), Long.parseLong(q));
            else c = p.compareTo(q);
            if (c != 0) return c;
        }
        return 0;
    }
}
