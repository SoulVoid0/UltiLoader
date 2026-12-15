package dev.ultiloader.converter;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.tree.*;

import java.util.*;

/** Converts one Forge class file to NeoForge, and audits what it references afterwards. */
public final class ClassConverter {
    static final String FORGE_MOD = "Lnet/minecraftforge/fml/common/Mod;";
    static final String FORGE_CTX = "net/minecraftforge/fml/javafmlmod/FMLJavaModLoadingContext";
    static final String NEO_BUS = "net/neoforged/bus/api/IEventBus";
    static final String NEO_CONTAINER = "net/neoforged/fml/ModContainer";

    public record Result(byte[] bytes, int forgeRefs, Set<String> unresolved, boolean entrypointPatched) {}

    private final Rules rules;
    private final ApiIndex index;

    public ClassConverter(Rules rules, ApiIndex index) {
        this.rules = rules;
        this.index = index;
    }

    public Result convert(byte[] input) {
        ClassNode node = new ClassNode();
        new ClassReader(input).accept(node, 0);

        int forgeRefs = countForgeRefs(node);
        applyRedirects(node);
        rewriteAnnotationEnums(node);
        addCancelableInterfaces(node);
        boolean patched = patchModEntrypoint(node);

        ClassWriter cw = new ClassWriter(0);
        node.accept(new ClassRemapper(cw, rules.remapper()));
        byte[] out = cw.toByteArray();
        return new Result(out, forgeRefs, audit(out), patched);
    }

    // ---- passes -----------------------------------------------------------------

    private int countForgeRefs(ClassNode node) {
        int n = 0;
        for (MethodNode m : node.methods) {
            for (AbstractInsnNode insn : m.instructions) {
                if (insn instanceof MethodInsnNode mi && rules.isSourceClass(mi.owner)) n++;
                else if (insn instanceof FieldInsnNode fi && rules.isSourceClass(fi.owner)) n++;
                else if (insn instanceof TypeInsnNode ti && rules.isSourceClass(ti.desc)) n++;
            }
        }
        if (node.superName != null && rules.isSourceClass(node.superName)) n++;
        for (String i : node.interfaces) if (rules.isSourceClass(i)) n++;
        return n;
    }

    private void applyRedirects(ClassNode node) {
        for (MethodNode m : node.methods) {
            for (AbstractInsnNode insn : m.instructions) {
                if (!(insn instanceof MethodInsnNode mi)) continue;
                Rules.Redirect r = rules.redirect(mi.owner, mi.name, mi.desc);
                if (r == null) continue;
                if (mi.getOpcode() != Opcodes.INVOKESTATIC) {
                    mi.desc = "(L" + mi.owner + ";" + mi.desc.substring(1);
                }
                mi.setOpcode(Opcodes.INVOKESTATIC);
                mi.owner = r.shimOwner();
                mi.name = r.shimName();
                mi.itf = false;
            }
        }
    }

    private void rewriteAnnotationEnums(ClassNode node) {
        List<List<AnnotationNode>> all = new ArrayList<>();
        all.add(node.visibleAnnotations);
        all.add(node.invisibleAnnotations);
        for (MethodNode m : node.methods) {
            all.add(m.visibleAnnotations);
            all.add(m.invisibleAnnotations);
        }
        for (FieldNode f : node.fields) {
            all.add(f.visibleAnnotations);
            all.add(f.invisibleAnnotations);
        }
        for (List<AnnotationNode> list : all) {
            if (list == null) continue;
            for (AnnotationNode a : list) rewriteAnnotation(a);
        }
    }

    private void rewriteAnnotation(AnnotationNode a) {
        if (a.values == null) return;
        for (int i = 1; i < a.values.size(); i += 2) a.values.set(i, rewriteValue(a.values.get(i)));
    }

    private Object rewriteValue(Object v) {
        if (v instanceof String[] e && e.length == 2) return new String[] {e[0], rules.enumValue(e[0], e[1])};
        if (v instanceof AnnotationNode an) { rewriteAnnotation(an); return an; }
        if (v instanceof List<?> list) {
            List<Object> out = new ArrayList<>(list.size());
            for (Object o : list) out.add(rewriteValue(o));
            return out;
        }
        return v;
    }

    private void addCancelableInterfaces(ClassNode node) {
        for (Map.Entry<String, String> e : rules.cancelableAnnotations().entrySet()) {
            if (hasAnnotation(node, e.getKey()) && !node.interfaces.contains(e.getValue())) {
                node.interfaces.add(e.getValue());
            }
        }
    }

    /**
     * Forge 1.21.1 mods may take an {@code FMLJavaModLoadingContext} in their
     * constructor; NeoForge only injects IEventBus / ModContainer / Dist and wants
     * exactly one public constructor. Hide the original constructor and add a
     * public one that builds the shim context and delegates to it.
     */
    private boolean patchModEntrypoint(ClassNode node) {
        if (!hasAnnotation(node, FORGE_MOD)) return false;
        String ctxCtor = "(L" + FORGE_CTX + ";)V";
        MethodNode original = null;
        for (MethodNode m : node.methods) {
            if (m.name.equals("<init>") && m.desc.equals(ctxCtor) && (m.access & Opcodes.ACC_PUBLIC) != 0) original = m;
        }
        if (original == null) return false;
        for (MethodNode m : node.methods) {
            if (m.name.equals("<init>") && (m.access & Opcodes.ACC_PUBLIC) != 0) {
                m.access = (m.access & ~Opcodes.ACC_PUBLIC) | Opcodes.ACC_PRIVATE;
            }
        }
        String newDesc = "(L" + NEO_BUS + ";L" + NEO_CONTAINER + ";)V";
        MethodNode ctor = new MethodNode(Opcodes.ACC_PUBLIC, "<init>", newDesc, null, null);
        InsnList c = ctor.instructions;
        c.add(new VarInsnNode(Opcodes.ALOAD, 0));
        c.add(new VarInsnNode(Opcodes.ALOAD, 1));
        c.add(new VarInsnNode(Opcodes.ALOAD, 2));
        c.add(new MethodInsnNode(Opcodes.INVOKESTATIC, FORGE_CTX, "create",
                "(L" + NEO_BUS + ";L" + NEO_CONTAINER + ";)L" + FORGE_CTX + ";", false));
        c.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, node.name, "<init>", ctxCtor, false));
        c.add(new InsnNode(Opcodes.RETURN));
        ctor.maxStack = 3;
        ctor.maxLocals = 3;
        node.methods.add(ctor);
        return true;
    }

    private static boolean hasAnnotation(ClassNode node, String desc) {
        for (List<AnnotationNode> list : Arrays.asList(node.visibleAnnotations, node.invisibleAnnotations)) {
            if (list == null) continue;
            for (AnnotationNode a : list) if (a.desc.equals(desc)) return true;
        }
        return false;
    }

    // ---- audit ------------------------------------------------------------------

    private Set<String> audit(byte[] converted) {
        Set<String> unresolved = new TreeSet<>();
        if (index.isEmpty()) return unresolved;
        ClassNode node = new ClassNode();
        new ClassReader(converted).accept(node, ClassReader.SKIP_FRAMES);

        checkClass(node.superName, unresolved);
        for (String i : node.interfaces) checkClass(i, unresolved);
        for (MethodNode m : node.methods) {
            for (AbstractInsnNode insn : m.instructions) {
                if (insn instanceof MethodInsnNode mi) {
                    checkMember(mi.owner, "M " + mi.name + mi.desc, unresolved);
                } else if (insn instanceof FieldInsnNode fi) {
                    checkMember(fi.owner, "F " + fi.name + " " + fi.desc, unresolved);
                } else if (insn instanceof TypeInsnNode ti) {
                    checkClass(ti.desc, unresolved);
                } else if (insn instanceof LdcInsnNode ldc && ldc.cst instanceof Type t && t.getSort() == Type.OBJECT) {
                    checkClass(t.getInternalName(), unresolved);
                } else if (insn instanceof InvokeDynamicInsnNode indy) {
                    for (Object arg : indy.bsmArgs) {
                        if (arg instanceof Handle h) {
                            boolean field = h.getTag() <= Opcodes.H_PUTSTATIC;
                            checkMember(h.getOwner(), field ? "F " + h.getName() + " " + h.getDesc() : "M " + h.getName() + h.getDesc(), unresolved);
                        }
                    }
                }
            }
        }
        return unresolved;
    }

    private void checkClass(String name, Set<String> out) {
        if (name == null || name.startsWith("[")) return;
        if (index.covers(name) && !index.hasClass(name)) out.add(name.replace('/', '.'));
    }

    private void checkMember(String owner, String member, Set<String> out) {
        if (owner.startsWith("[") || !index.covers(owner)) return;
        if (!index.hasClass(owner)) {
            out.add(owner.replace('/', '.'));
        } else if (!index.resolves(owner, member)) {
            out.add(owner.replace('/', '.') + "#" + member.substring(2).replace(' ', ':'));
        }
    }
}
