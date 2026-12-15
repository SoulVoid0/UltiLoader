package dev.ultiloader.converter;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Collection;
import java.util.Iterator;

/**
 * UltiLoader converter CLI.
 * <pre>
 *   detect  &lt;mod.jar&gt;               print the mod's loader and verdict as JSON
 *   convert &lt;in.jar&gt; &lt;out.jar&gt;     convert a Forge mod to NeoForge, print the report as JSON
 * </pre>
 * Exit codes: 0 ok, 1 usage error, 2 I/O or conversion failure, 3 mod unsupported.
 */
public final class Main {
    public static final String VERSION = Main.class.getPackage().getImplementationVersion() == null
            ? "dev" : Main.class.getPackage().getImplementationVersion();

    public static void main(String[] args) {
        System.exit(run(args));
    }

    static int run(String[] args) {
        if (args.length == 0 || args[0].equals("--help") || args[0].equals("-h")) {
            System.out.println("UltiLoader converter " + VERSION + "\nusage:\n  detect <mod.jar>\n  convert <in.jar> <out.jar>\n  version");
            return args.length == 0 ? 1 : 0;
        }
        try {
            Converter c = new Converter();
            switch (args[0]) {
                case "version" -> { System.out.println(VERSION); return 0; }
                case "detect" -> {
                    if (args.length != 2) return usage();
                    Converter.Report r = c.detect(Files.readAllBytes(Path.of(args[1])));
                    System.out.println(json(r));
                    return r.verdict == Converter.Verdict.UNSUPPORTED ? 3 : 0;
                }
                case "convert" -> {
                    if (args.length != 3) return usage();
                    Converter.Output o = c.convert(Files.readAllBytes(Path.of(args[1])));
                    if (o.jar() != null) {
                        Path out = Path.of(args[2]);
                        Path tmp = out.resolveSibling(out.getFileName() + ".part");
                        Files.write(tmp, o.jar());
                        Files.move(tmp, out, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                    }
                    System.out.println(json(o.report()));
                    return o.report().verdict == Converter.Verdict.UNSUPPORTED ? 3 : 0;
                }
                default -> { return usage(); }
            }
        } catch (Exception e) {
            System.out.println("{\"error\":" + str(e.toString()) + "}");
            return 2;
        }
    }

    private static int usage() {
        System.err.println("bad arguments; run with --help");
        return 1;
    }

    static String json(Converter.Report r) {
        StringBuilder b = new StringBuilder("{");
        b.append("\"converterVersion\":").append(str(VERSION));
        b.append(",\"loader\":").append(str(r.loader.name().toLowerCase()));
        b.append(",\"verdict\":").append(str(r.verdict.name().toLowerCase()));
        b.append(",\"modIds\":").append(arr(r.modIds));
        b.append(",\"minecraftRange\":").append(r.minecraftRange == null ? "null" : str(r.minecraftRange));
        b.append(",\"classes\":").append(r.classes);
        b.append(",\"forgeReferences\":").append(r.forgeReferences);
        b.append(",\"entrypointPatched\":").append(r.entrypointPatched);
        b.append(",\"unresolved\":").append(arr(r.unresolved));
        b.append(",\"problems\":").append(arr(r.problems));
        if (r.nestedPath != null) b.append(",\"path\":").append(str(r.nestedPath));
        b.append(",\"nested\":[");
        for (int i = 0; i < r.nested.size(); i++) b.append(i > 0 ? "," : "").append(json(r.nested.get(i)));
        return b.append("]}").toString();
    }

    private static String arr(Collection<String> c) {
        StringBuilder b = new StringBuilder("[");
        Iterator<String> it = c.iterator();
        while (it.hasNext()) { b.append(str(it.next())); if (it.hasNext()) b.append(','); }
        return b.append(']').toString();
    }

    static String str(String s) {
        StringBuilder b = new StringBuilder("\"");
        for (char ch : s.toCharArray()) {
            switch (ch) {
                case '"' -> b.append("\\\"");
                case '\\' -> b.append("\\\\");
                case '\n' -> b.append("\\n");
                case '\r' -> b.append("\\r");
                case '\t' -> b.append("\\t");
                default -> { if (ch < 0x20) b.append(String.format("\\u%04x", (int) ch)); else b.append(ch); }
            }
        }
        return b.append('"').toString();
    }
}
