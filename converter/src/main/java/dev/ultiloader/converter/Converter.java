package dev.ultiloader.converter;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.jar.Manifest;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/** Jar-level detection and Forge -> NeoForge conversion. */
public final class Converter {
    public static final String TARGET_MINECRAFT = "1.21.1";

    public enum Loader { FABRIC, QUILT, FORGE, NEOFORGE, LEGACY_FORGE, UNKNOWN }

    /**
     * NATIVE: runs on NeoForge as-is. VIA_CONNECTOR: Fabric/Quilt, loaded by
     * Sinytra Connector. CONVERTED: Forge, every loader reference resolved.
     * CONVERTED_PARTIAL: Forge, some references have no NeoForge equivalent yet;
     * the mod may crash when it reaches them. UNSUPPORTED: cannot run.
     */
    public enum Verdict { NATIVE, VIA_CONNECTOR, CONVERTED, CONVERTED_PARTIAL, UNSUPPORTED }

    public static final class Report {
        public Loader loader = Loader.UNKNOWN;
        public Verdict verdict = Verdict.UNSUPPORTED;
        public List<String> modIds = new ArrayList<>();
        public String minecraftRange;
        public int classes;
        public int forgeReferences;
        public boolean entrypointPatched;
        public Set<String> unresolved = new TreeSet<>();
        public List<String> problems = new ArrayList<>();
        public List<Report> nested = new ArrayList<>();
        public String nestedPath;
    }

    public record Output(Report report, byte[] jar) {}

    private final Rules rules;
    private final ClassConverter classes;

    public Converter() { this(Rules.forgeToNeoForge(), ApiIndex.bundled()); }

    public Converter(Rules rules, ApiIndex index) {
        this.rules = rules;
        this.classes = new ClassConverter(rules, index);
    }

    // ---- detection ----------------------------------------------------------------

    public Report detect(byte[] jar) throws IOException {
        Map<String, byte[]> entries = read(jar);
        Report r = new Report();
        r.loader = detectLoader(entries);
        switch (r.loader) {
            case NEOFORGE -> r.verdict = Verdict.NATIVE;
            case FABRIC, QUILT -> r.verdict = Verdict.VIA_CONNECTOR;
            case FORGE -> r.verdict = Verdict.CONVERTED; // refined by convert()
            case LEGACY_FORGE -> r.problems.add("Pre-1.13 Forge mod (mcmod.info): different Minecraft version, not runnable on " + TARGET_MINECRAFT);
            case UNKNOWN -> r.problems.add("No mod metadata found (fabric.mod.json, quilt.mod.json, mods.toml or neoforge.mods.toml)");
        }
        return r;
    }

    static Loader detectLoader(Map<String, byte[]> e) {
        if (e.containsKey("META-INF/neoforge.mods.toml")) return Loader.NEOFORGE;
        if (e.containsKey("quilt.mod.json")) return Loader.QUILT;
        if (e.containsKey("fabric.mod.json")) return Loader.FABRIC;
        if (e.containsKey("META-INF/mods.toml")) {
            String toml = new String(e.get("META-INF/mods.toml"), StandardCharsets.UTF_8);
            if (toml.matches("(?s).*modId\\s*=\\s*[\"']neoforge[\"'].*")) return Loader.NEOFORGE;
            return Loader.FORGE;
        }
        if (e.containsKey("mcmod.info")) return Loader.LEGACY_FORGE;
        return Loader.UNKNOWN;
    }

    // ---- conversion ---------------------------------------------------------------

    public Output convert(byte[] jar) throws IOException {
        Map<String, byte[]> in = read(jar);
        Report r = new Report();
        r.loader = detectLoader(in);
        if (r.loader != Loader.FORGE) {
            Report d = detect(jar);
            return new Output(d, null);
        }

        Map<String, byte[]> out = new LinkedHashMap<>();
        List<String> mixins = mixinConfigs(in.get("META-INF/MANIFEST.MF"));
        boolean hasAt = in.containsKey("META-INF/accesstransformer.cfg");

        for (Map.Entry<String, byte[]> e : in.entrySet()) {
            String name = e.getKey();
            byte[] data = e.getValue();
            if (name.equals("META-INF/mods.toml")) {
                ModsToml.Result t = ModsToml.convert(new String(data, StandardCharsets.UTF_8), mixins, hasAt);
                r.modIds.addAll(t.modIds());
                r.minecraftRange = t.minecraftRange();
                out.put("META-INF/neoforge.mods.toml", t.toml().getBytes(StandardCharsets.UTF_8));
            } else if (name.equals("META-INF/coremods.json")) {
                r.problems.add("Uses Forge JavaScript coremods (META-INF/coremods.json); NeoForge has no equivalent, those patches will not apply");
                out.put(name, data);
            } else if (name.endsWith(".class") && !name.startsWith("META-INF/versions/") && !name.endsWith("module-info.class")) {
                ClassConverter.Result c = classes.convert(data);
                r.classes++;
                r.forgeReferences += c.forgeRefs();
                r.unresolved.addAll(c.unresolved());
                r.entrypointPatched |= c.entrypointPatched();
                out.put(name, c.bytes());
            } else if (name.startsWith("META-INF/services/")) {
                String svc = name.substring("META-INF/services/".length());
                String mapped = rules.mapClass(svc.replace('.', '/')).replace('/', '.');
                out.put("META-INF/services/" + mapped, mapServiceFile(data));
            } else if (name.startsWith("META-INF/jarjar/") && name.endsWith(".jar")) {
                Output nested = convert(data);
                nested.report().nestedPath = name;
                if (nested.report().loader == Loader.FORGE) r.nested.add(nested.report());
                out.put(name, nested.jar() != null ? nested.jar() : data);
            } else if (isSignature(name)) {
                // Signatures cannot survive a rewrite; dropping them is what every remapping loader does.
            } else {
                out.put(name, data);
            }
        }

        if (r.minecraftRange != null && !VersionRange.contains(r.minecraftRange, TARGET_MINECRAFT)) {
            r.problems.add("Declares Minecraft " + r.minecraftRange + ", which does not include " + TARGET_MINECRAFT
                    + ". Cross-version mods are not supported.");
        }
        boolean nestedBroken = r.nested.stream().anyMatch(n -> n.verdict == Verdict.UNSUPPORTED);
        boolean nestedPartial = r.nested.stream().anyMatch(n -> n.verdict == Verdict.CONVERTED_PARTIAL);
        if (r.problems.stream().anyMatch(p -> p.startsWith("Declares Minecraft")) || nestedBroken) r.verdict = Verdict.UNSUPPORTED;
        else if (!r.unresolved.isEmpty() || !r.problems.isEmpty() || nestedPartial) r.verdict = Verdict.CONVERTED_PARTIAL;
        else r.verdict = Verdict.CONVERTED;
        return new Output(r, write(out));
    }

    private byte[] mapServiceFile(byte[] data) {
        StringBuilder b = new StringBuilder();
        for (String line : new String(data, StandardCharsets.UTF_8).split("\n", -1)) {
            String s = line.strip();
            if (s.isEmpty() || s.startsWith("#")) b.append(line);
            else b.append(rules.mapClass(s.replace('.', '/')).replace('/', '.'));
            b.append('\n');
        }
        return b.toString().stripTrailing().concat("\n").getBytes(StandardCharsets.UTF_8);
    }

    static List<String> mixinConfigs(byte[] manifest) throws IOException {
        if (manifest == null) return List.of();
        String v = new Manifest(new ByteArrayInputStream(manifest)).getMainAttributes().getValue("MixinConfigs");
        if (v == null || v.isBlank()) return List.of();
        List<String> out = new ArrayList<>();
        for (String s : v.split(",")) if (!s.isBlank()) out.add(s.strip());
        return out;
    }

    private static boolean isSignature(String name) {
        if (!name.startsWith("META-INF/") || name.indexOf('/', 9) >= 0) return false;
        String u = name.toUpperCase(Locale.ROOT);
        return u.endsWith(".SF") || u.endsWith(".RSA") || u.endsWith(".DSA") || u.endsWith(".EC");
    }

    // ---- zip io -------------------------------------------------------------------

    static Map<String, byte[]> read(byte[] jar) throws IOException {
        Map<String, byte[]> m = new LinkedHashMap<>();
        try (ZipInputStream zin = new ZipInputStream(new ByteArrayInputStream(jar))) {
            ZipEntry e;
            while ((e = zin.getNextEntry()) != null) {
                if (!e.isDirectory()) m.put(e.getName(), zin.readAllBytes());
            }
        }
        return m;
    }

    static byte[] write(Map<String, byte[]> entries) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try (ZipOutputStream zout = new ZipOutputStream(bos)) {
            // The manifest goes first, as JarInputStream expects.
            List<String> names = new ArrayList<>(entries.keySet());
            names.sort(Comparator.comparing((String n) -> !n.equals("META-INF/MANIFEST.MF")));
            for (String n : names) {
                ZipEntry e = new ZipEntry(n);
                e.setTime(0L);
                zout.putNextEntry(e);
                zout.write(entries.get(n));
                zout.closeEntry();
            }
        }
        return bos.toByteArray();
    }

    static byte[] readAll(InputStream in) throws IOException { return in.readAllBytes(); }
}
