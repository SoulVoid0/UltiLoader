package dev.ultiloader.converter;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * The public API surface of the target loader (NeoForge + FML + bus + the
 * UltiLoader shims), used to tell whether a converted mod's references resolve.
 *
 * <p>Lookups walk the superclass/interface chain. When the chain leaves the
 * index (a Minecraft or JDK class), the member is assumed to resolve: the index
 * only covers loader code, and vanilla references are identical on both loaders.
 */
public final class ApiIndex {
    record Cls(String superName, List<String> interfaces, Set<String> members) {}

    private final Map<String, Cls> classes;

    private ApiIndex(Map<String, Cls> classes) { this.classes = classes; }

    public static ApiIndex bundled() {
        try (InputStream in = ApiIndex.class.getResourceAsStream("/ultiloader/neoforge-21.1-api.idx.gz")) {
            if (in == null) return new ApiIndex(Map.of());
            return read(new GZIPInputStream(in));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public boolean isEmpty() { return classes.isEmpty(); }

    /** True when the index has an opinion about this class (it belongs to the loader API). */
    public boolean covers(String owner) {
        return owner.startsWith("net/neoforged/") || owner.startsWith("dev/ultiloader/forgecompat/");
    }

    public boolean hasClass(String name) { return classes.containsKey(name); }

    /** @param member {@code "M name(desc)"} or {@code "F name desc"} */
    public boolean resolves(String owner, String member) {
        Deque<String> todo = new ArrayDeque<>();
        Set<String> seen = new HashSet<>();
        todo.add(owner);
        while (!todo.isEmpty()) {
            String c = todo.poll();
            if (!seen.add(c)) continue;
            Cls cls = classes.get(c);
            if (cls == null) return true; // left the indexed API: vanilla/JDK, assume resolvable
            if (cls.members.contains(member)) return true;
            if (cls.superName != null) todo.add(cls.superName);
            todo.addAll(cls.interfaces);
        }
        return false;
    }

    // ---- format ---------------------------------------------------------------

    static ApiIndex read(InputStream in) throws IOException {
        Map<String, Cls> out = new HashMap<>();
        BufferedReader br = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        String line;
        Cls cur = null;
        while ((line = br.readLine()) != null) {
            if (line.startsWith("C ")) {
                String[] p = line.split(" ");
                List<String> ifs = p[3].equals("-") ? List.of() : List.of(p[3].split(","));
                cur = new Cls(p[2].equals("-") ? null : p[2], ifs, new HashSet<>());
                out.put(p[1], cur);
            } else if (cur != null && !line.isEmpty()) {
                cur.members.add(line);
            }
        }
        return new ApiIndex(out);
    }

    /** Builds the index from jars: {@code IndexGen <out.idx.gz> <jar>...}. */
    public static void main(String[] args) throws IOException {
        Path out = Path.of(args[0]);
        TreeMap<String, String> blocks = new TreeMap<>();
        for (int i = 1; i < args.length; i++) {
            try (ZipFile zip = new ZipFile(args[i])) {
                for (ZipEntry e : Collections.list(zip.entries())) {
                    String n = e.getName();
                    if (!n.endsWith(".class") || n.startsWith("META-INF/") || n.endsWith("module-info.class")) continue;
                    ClassReader cr = new ClassReader(zip.getInputStream(e));
                    StringBuilder b = new StringBuilder();
                    TreeSet<String> members = new TreeSet<>();
                    cr.accept(new ClassVisitor(Opcodes.ASM9) {
                        @Override public void visit(int v, int acc, String name, String sig, String sup, String[] ifs) {
                            b.append("C ").append(name).append(' ').append(sup == null ? "-" : sup).append(' ')
                             .append(ifs == null || ifs.length == 0 ? "-" : String.join(",", ifs)).append('\n');
                        }
                        @Override public FieldVisitor visitField(int acc, String name, String desc, String sig, Object val) {
                            if (visible(acc)) members.add("F " + name + " " + desc);
                            return null;
                        }
                        @Override public MethodVisitor visitMethod(int acc, String name, String desc, String sig, String[] ex) {
                            if (visible(acc)) members.add("M " + name + desc);
                            return null;
                        }
                    }, ClassReader.SKIP_CODE);
                    for (String m : members) b.append(m).append('\n');
                    blocks.put(cr.getClassName(), b.toString());
                }
            }
        }
        Files.createDirectories(out.toAbsolutePath().getParent());
        try (Writer w = new OutputStreamWriter(new GZIPOutputStream(Files.newOutputStream(out)), StandardCharsets.UTF_8)) {
            for (String b : blocks.values()) w.write(b);
        }
        System.out.println("indexed " + blocks.size() + " classes -> " + out);
    }

    private static boolean visible(int acc) {
        return (acc & (Opcodes.ACC_PUBLIC | Opcodes.ACC_PROTECTED)) != 0;
    }
}
