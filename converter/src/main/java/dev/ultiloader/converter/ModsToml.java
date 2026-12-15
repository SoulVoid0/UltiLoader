package dev.ultiloader.converter;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Rewrites a Forge {@code META-INF/mods.toml} into a NeoForge
 * {@code META-INF/neoforge.mods.toml}.
 *
 * <p>This is a line-level rewrite, not a re-serialisation: every key the
 * converter does not understand is kept byte-for-byte, and the contents of
 * multi-line strings are never touched.
 */
public final class ModsToml {
    public static final String COMPAT_MOD_ID = "ultiloader_forgecompat";
    static final Pattern KV = Pattern.compile("^(\\s*)([A-Za-z0-9_]+)\\s*=\\s*(.*)$");
    static final Pattern TABLE = Pattern.compile("^\\s*\\[\\[?\\s*([^\\]]+?)\\s*\\]\\]?\\s*(#.*)?$");

    public record Result(String toml, List<String> modIds, String minecraftRange) {}

    private ModsToml() {}

    public static Result convert(String source, List<String> mixinConfigs, boolean hasAccessTransformer) {
        List<String> out = new ArrayList<>();
        Set<String> modIds = new LinkedHashSet<>();
        String table = "";
        String depModId = null;
        String mcRange = null;
        String multiline = null;

        String[] lines = source.replace("\r\n", "\n").split("\n", -1);
        for (String line : lines) {
            if (multiline != null) {
                out.add(line);
                if (line.contains(multiline)) multiline = null;
                continue;
            }
            Matcher t = TABLE.matcher(line);
            if (!line.strip().startsWith("#") && t.matches() && !line.contains("=")) {
                table = t.group(1).strip();
                depModId = null;
                out.add(line);
                continue;
            }
            Matcher kv = KV.matcher(line);
            if (!kv.matches()) { out.add(line); continue; }
            String indent = kv.group(1), key = kv.group(2), value = kv.group(3).strip();
            String opener = openMultiline(value);
            if (opener != null) { multiline = opener; out.add(line); continue; }

            if (table.isEmpty() && key.equals("loaderVersion")) {
                out.add(indent + "loaderVersion = \"[1,)\"");
            } else if (table.equals("mods") && key.equals("modId")) {
                modIds.add(unquote(value));
                out.add(line);
            } else if (table.startsWith("dependencies")) {
                switch (key) {
                    case "modId" -> {
                        depModId = unquote(value);
                        out.add(depModId.equals("forge") ? indent + "modId = \"neoforge\"" : line);
                    }
                    case "mandatory" -> out.add(indent + "type = \"" + (value.startsWith("true") ? "required" : "optional") + "\"");
                    case "versionRange" -> {
                        if ("forge".equals(depModId)) out.add(indent + "versionRange = \"[21.1,)\"");
                        else {
                            if ("minecraft".equals(depModId)) mcRange = unquote(value);
                            out.add(line);
                        }
                    }
                    default -> out.add(line);
                }
            } else {
                out.add(line);
            }
        }

        StringBuilder b = new StringBuilder(String.join("\n", out));
        if (!b.toString().endsWith("\n")) b.append('\n');
        b.append("\n# --- added by UltiLoader (Forge -> NeoForge conversion) ---\n");
        for (String id : modIds) {
            b.append("[[dependencies.").append(id).append("]]\n")
             .append("modId = \"").append(COMPAT_MOD_ID).append("\"\n")
             .append("type = \"required\"\n")
             .append("versionRange = \"[0.1,)\"\n")
             .append("ordering = \"AFTER\"\n")
             .append("side = \"BOTH\"\n\n");
        }
        for (String mixin : mixinConfigs) {
            b.append("[[mixins]]\nconfig = \"").append(mixin).append("\"\n\n");
        }
        if (hasAccessTransformer) {
            b.append("[[accessTransformers]]\nfile = \"META-INF/accesstransformer.cfg\"\n");
        }
        return new Result(b.toString(), List.copyOf(modIds), mcRange);
    }

    private static String openMultiline(String value) {
        for (String q : new String[] {"'''", "\"\"\""}) {
            if (value.startsWith(q) && value.indexOf(q, 3) < 0) return q;
        }
        return null;
    }

    static String unquote(String v) {
        int hash = v.indexOf(" #");
        if (hash > 0) v = v.substring(0, hash);
        v = v.strip();
        if (v.length() >= 2 && (v.charAt(0) == '"' || v.charAt(0) == '\'')) return v.substring(1, v.length() - 1);
        return v;
    }
}
