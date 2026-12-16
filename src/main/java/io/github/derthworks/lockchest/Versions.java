package io.github.derthworks.lockchest;

public final class Versions {
    private Versions() {}

    // "1.10.0" > "1.9.2". Anything after a dash or plus is ignored.
    public static int compare(String a, String b) {
        String[] x = clean(a).split("\\."), y = clean(b).split("\\.");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int d = Integer.compare(part(x, i), part(y, i));
            if (d != 0) return d;
        }
        return 0;
    }

    public static boolean newer(String candidate, String current) {
        return compare(candidate, current) > 0;
    }

    // "1.21.4-R0.1-SNAPSHOT" and "26.4.build.71-alpha" both give the plain Minecraft version.
    public static String game(String bukkitVersion) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^\\d+(\\.\\d+)*").matcher(bukkitVersion);
        return m.find() ? m.group() : bukkitVersion;
    }

    private static String clean(String v) {
        return v.trim().replaceFirst("^[vV]", "").split("[-+ ]")[0];
    }

    private static int part(String[] parts, int i) {
        if (i >= parts.length) return 0;
        try {
            return Integer.parseInt(parts[i].replaceAll("\\D.*$", ""));
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
