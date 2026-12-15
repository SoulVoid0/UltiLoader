package dev.ultiloader.converter;

import org.objectweb.asm.commons.Remapper;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Parsed remap rules (see {@code forge-1.21.1-to-neoforge-21.1.rules}). */
public final class Rules {
    public record Redirect(String shimOwner, String shimName) {}

    private final Map<String, String> classes = new HashMap<>();
    private final List<Map.Entry<String, String>> packages = new ArrayList<>();
    private final Map<String, Redirect> redirects = new HashMap<>();
    private final Map<String, Map<String, String>> enumValues = new HashMap<>();
    private final Map<String, String> cancelable = new HashMap<>();
    private final String sourcePrefix;

    private Rules(String sourcePrefix) { this.sourcePrefix = sourcePrefix; }

    public static Rules forgeToNeoForge() {
        try (InputStream in = Rules.class.getResourceAsStream("/ultiloader/forge-1.21.1-to-neoforge-21.1.rules")) {
            if (in == null) throw new IllegalStateException("rules resource missing");
            return parse(in, "net/minecraftforge/");
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    static Rules parse(InputStream in, String sourcePrefix) throws IOException {
        Rules r = new Rules(sourcePrefix);
        BufferedReader br = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        String line;
        int n = 0;
        while ((line = br.readLine()) != null) {
            n++;
            line = line.strip();
            if (line.isEmpty() || line.startsWith("#")) continue;
            String[] p = line.split("\\s+");
            switch (p[0]) {
                case "package" -> r.packages.add(Map.entry(p[1], p[2]));
                case "class" -> r.classes.put(p[1], p[2]);
                case "redirect" -> r.redirects.put(key(p[1], p[2], p[3]), new Redirect(p[4], p[5]));
                case "enumvalue" -> r.enumValues.computeIfAbsent(p[1], k -> new HashMap<>()).put(p[2], p[3]);
                case "cancelable" -> r.cancelable.put(p[1], p[2]);
                default -> throw new IOException("rules line " + n + ": unknown directive " + p[0]);
            }
        }
        r.packages.sort((a, b) -> b.getKey().length() - a.getKey().length());
        return r;
    }

    static String key(String owner, String name, String desc) { return owner + '.' + name + desc; }

    public boolean isSourceClass(String internalName) { return internalName.startsWith(sourcePrefix); }

    public Redirect redirect(String owner, String name, String desc) { return redirects.get(key(owner, name, desc)); }

    public String enumValue(String enumDesc, String value) {
        Map<String, String> m = enumValues.get(enumDesc);
        return m == null ? value : m.getOrDefault(value, value);
    }

    public Map<String, String> cancelableAnnotations() { return cancelable; }

    public String mapClass(String name) {
        String exact = classes.get(name);
        if (exact != null) return exact;
        int dollar = name.indexOf('$');
        while (dollar > 0) {
            String outer = classes.get(name.substring(0, dollar));
            if (outer != null) return outer + name.substring(dollar);
            dollar = name.indexOf('$', dollar + 1);
        }
        for (Map.Entry<String, String> e : packages) {
            if (name.startsWith(e.getKey())) return e.getValue() + name.substring(e.getKey().length());
        }
        return name;
    }

    public Remapper remapper() {
        return new Remapper() {
            @Override public String map(String internalName) { return mapClass(internalName); }
        };
    }
}
