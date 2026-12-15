package dev.ultiloader.converter;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.jar.Attributes;
import java.util.jar.Manifest;

import static org.junit.jupiter.api.Assertions.*;

class ConverterTest {
    static final String MODS_TOML = """
            modLoader="javafml"
            loaderVersion="[52,)"
            license="MIT"
            [[mods]]
            modId="examplemod"
            version="1.0"
            description='''
            modId="not-a-real-key"
            '''
            [[dependencies.examplemod]]
                modId="forge"
                mandatory=true
                versionRange="[52,)"
                ordering="NONE"
                side="BOTH"
            [[dependencies.examplemod]]
                modId="minecraft"
                mandatory=true
                versionRange="[1.21,1.21.2)"
                ordering="NONE"
                side="BOTH"
            """;

    /** A Forge-1.21.1-shaped mod: ctor takes FMLJavaModLoadingContext, uses registries and the event bus. */
    static byte[] modClass() {
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        cw.visit(Opcodes.V21, Opcodes.ACC_PUBLIC, "com/example/ExampleMod", null, "java/lang/Object", null);
        cw.visitAnnotation("Lnet/minecraftforge/fml/common/Mod;", true).visit("value", "examplemod");
        MethodVisitor mv = cw.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "(Lnet/minecraftforge/fml/javafmlmod/FMLJavaModLoadingContext;)V", null, null);
        mv.visitCode();
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
        // DeferredRegister.create(ForgeRegistries.ITEMS, "examplemod").register(ctx.getModEventBus())
        mv.visitFieldInsn(Opcodes.GETSTATIC, "net/minecraftforge/registries/ForgeRegistries", "ITEMS", "Lnet/minecraftforge/registries/IForgeRegistry;");
        mv.visitLdcInsn("examplemod");
        mv.visitMethodInsn(Opcodes.INVOKESTATIC, "net/minecraftforge/registries/DeferredRegister", "create",
                "(Lnet/minecraftforge/registries/IForgeRegistry;Ljava/lang/String;)Lnet/minecraftforge/registries/DeferredRegister;", false);
        mv.visitVarInsn(Opcodes.ALOAD, 1);
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "net/minecraftforge/fml/javafmlmod/FMLJavaModLoadingContext", "getModEventBus",
                "()Lnet/minecraftforge/eventbus/api/IEventBus;", false);
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "net/minecraftforge/registries/DeferredRegister", "register",
                "(Lnet/minecraftforge/eventbus/api/IEventBus;)V", false);
        // MinecraftForge.EVENT_BUS.post(null)
        mv.visitFieldInsn(Opcodes.GETSTATIC, "net/minecraftforge/common/MinecraftForge", "EVENT_BUS", "Lnet/minecraftforge/eventbus/api/IEventBus;");
        mv.visitInsn(Opcodes.ACONST_NULL);
        mv.visitMethodInsn(Opcodes.INVOKEINTERFACE, "net/minecraftforge/eventbus/api/IEventBus", "post",
                "(Lnet/minecraftforge/eventbus/api/Event;)Z", true);
        mv.visitInsn(Opcodes.POP);
        mv.visitInsn(Opcodes.RETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
        cw.visitEnd();
        return cw.toByteArray();
    }

    static byte[] cancelableEvent() {
        ClassWriter cw = new ClassWriter(0);
        cw.visit(Opcodes.V21, Opcodes.ACC_PUBLIC, "com/example/MyEvent", null, "net/minecraftforge/eventbus/api/Event", null);
        cw.visitAnnotation("Lnet/minecraftforge/eventbus/api/Cancelable;", true).visitEnd();
        cw.visitEnd();
        return cw.toByteArray();
    }

    /** Uses Forge's TickEvent, which NeoForge replaced with a different class layout. */
    static byte[] tickListener() {
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        cw.visit(Opcodes.V21, Opcodes.ACC_PUBLIC, "com/example/Ticks", null, "java/lang/Object", null);
        MethodVisitor mv = cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "onTick", "(Lnet/minecraftforge/event/TickEvent$ServerTickEvent;)V", null, null);
        mv.visitCode();
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitFieldInsn(Opcodes.GETFIELD, "net/minecraftforge/event/TickEvent$ServerTickEvent", "phase", "Lnet/minecraftforge/event/TickEvent$Phase;");
        mv.visitInsn(Opcodes.POP);
        mv.visitInsn(Opcodes.RETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
        cw.visitEnd();
        return cw.toByteArray();
    }

    static byte[] jar(Map<String, byte[]> entries) throws Exception {
        return Converter.write(entries);
    }

    static Map<String, byte[]> baseMod() throws Exception {
        Manifest mf = new Manifest();
        mf.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
        mf.getMainAttributes().putValue("MixinConfigs", "examplemod.mixins.json");
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        mf.write(bos);
        Map<String, byte[]> m = new LinkedHashMap<>();
        m.put("META-INF/MANIFEST.MF", bos.toByteArray());
        m.put("META-INF/mods.toml", MODS_TOML.getBytes(StandardCharsets.UTF_8));
        m.put("com/example/ExampleMod.class", modClass());
        m.put("com/example/MyEvent.class", cancelableEvent());
        m.put("examplemod.mixins.json", "{}".getBytes(StandardCharsets.UTF_8));
        return m;
    }

    @Test
    void indexIsBundled() {
        assertFalse(ApiIndex.bundled().isEmpty(), "API index resource missing from the build");
    }

    @Test
    void convertsForgeModFully() throws Exception {
        Converter.Output out = new Converter().convert(jar(baseMod()));
        Converter.Report r = out.report();
        assertEquals(Converter.Loader.FORGE, r.loader);
        assertEquals(Converter.Verdict.CONVERTED, r.verdict, () -> "unresolved=" + r.unresolved + " problems=" + r.problems);
        assertTrue(r.entrypointPatched);
        assertEquals(java.util.List.of("examplemod"), r.modIds);

        Map<String, byte[]> conv = Converter.read(out.jar());
        assertFalse(conv.containsKey("META-INF/mods.toml"));
        String toml = new String(conv.get("META-INF/neoforge.mods.toml"), StandardCharsets.UTF_8);
        assertTrue(toml.contains("modId = \"neoforge\""), toml);
        assertTrue(toml.contains("versionRange = \"[21.1,)\""), toml);
        assertTrue(toml.contains("type = \"required\""), toml);
        assertFalse(toml.contains("mandatory"), toml);
        assertTrue(toml.contains("loaderVersion = \"[1,)\""), toml);
        assertTrue(toml.contains("modId=\"not-a-real-key\""), "multi-line strings must be left alone");
        assertTrue(toml.contains("modId = \"ultiloader_forgecompat\""), toml);
        assertTrue(toml.contains("config = \"examplemod.mixins.json\""), toml);

        ClassNode mod = node(conv.get("com/example/ExampleMod.class"));
        assertEquals("Lnet/neoforged/fml/common/Mod;", mod.visibleAnnotations.get(0).desc);
        long publicCtors = mod.methods.stream().filter(m -> m.name.equals("<init>") && (m.access & Opcodes.ACC_PUBLIC) != 0).count();
        assertEquals(1, publicCtors, "NeoForge requires exactly one public constructor");
        assertTrue(mod.methods.stream().anyMatch(m -> m.name.equals("<init>")
                && m.desc.equals("(Lnet/neoforged/bus/api/IEventBus;Lnet/neoforged/fml/ModContainer;)V")));
        String all = calls(mod);
        assertFalse(all.contains("net/minecraftforge"), all);
        assertTrue(all.contains("dev/ultiloader/forgecompat/shim/EventShims.post(Lnet/neoforged/bus/api/IEventBus;Lnet/neoforged/bus/api/Event;)Z"), all);
        assertTrue(all.contains("dev/ultiloader/forgecompat/shim/RegistryShims.create"), all);

        ClassNode event = node(conv.get("com/example/MyEvent.class"));
        assertEquals("net/neoforged/bus/api/Event", event.superName);
        assertTrue(event.interfaces.contains("net/neoforged/bus/api/ICancellableEvent"));
    }

    @Test
    void bridgesForgeTickEvents() throws Exception {
        Map<String, byte[]> m = baseMod();
        m.put("com/example/Ticks.class", tickListener());
        Converter.Report r = new Converter().convert(jar(m)).report();
        assertEquals(Converter.Verdict.CONVERTED, r.verdict, () -> "unresolved=" + r.unresolved);
    }

    @Test
    void reportsApisWithoutNeoForgeEquivalent() throws Exception {
        Map<String, byte[]> m = baseMod();
        m.put("com/example/Net.class", networkUser());
        Converter.Report r = new Converter().convert(jar(m)).report();
        assertEquals(Converter.Verdict.CONVERTED_PARTIAL, r.verdict);
        assertTrue(r.unresolved.stream().anyMatch(s -> s.contains("ChannelBuilder")), r.unresolved::toString);
    }

    /** Forge's networking API (ChannelBuilder) has no NeoForge counterpart yet. */
    static byte[] networkUser() {
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        cw.visit(Opcodes.V21, Opcodes.ACC_PUBLIC, "com/example/Net", null, "java/lang/Object", null);
        MethodVisitor mv = cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "init", "()V", null, null);
        mv.visitCode();
        mv.visitInsn(Opcodes.ACONST_NULL);
        mv.visitMethodInsn(Opcodes.INVOKESTATIC, "net/minecraftforge/network/ChannelBuilder", "named",
                "(Lnet/minecraft/resources/ResourceLocation;)Lnet/minecraftforge/network/ChannelBuilder;", false);
        mv.visitInsn(Opcodes.POP);
        mv.visitInsn(Opcodes.RETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
        cw.visitEnd();
        return cw.toByteArray();
    }

    @Test
    void rejectsOtherMinecraftVersions() throws Exception {
        Map<String, byte[]> m = baseMod();
        m.put("META-INF/mods.toml", MODS_TOML.replace("[1.21,1.21.2)", "[1.20.1,1.20.2)").getBytes(StandardCharsets.UTF_8));
        Converter.Report r = new Converter().convert(jar(m)).report();
        assertEquals(Converter.Verdict.UNSUPPORTED, r.verdict);
    }

    @Test
    void detectsEachLoader() throws Exception {
        Converter c = new Converter();
        assertEquals(Converter.Verdict.VIA_CONNECTOR, c.detect(jar(Map.of("fabric.mod.json", new byte[] {'{', '}'}))).verdict);
        assertEquals(Converter.Loader.QUILT, c.detect(jar(Map.of("quilt.mod.json", new byte[] {'{', '}'}))).loader);
        assertEquals(Converter.Verdict.NATIVE, c.detect(jar(Map.of("META-INF/neoforge.mods.toml", new byte[] {'x'}))).verdict);
        assertEquals(Converter.Loader.FORGE, c.detect(jar(Map.of("META-INF/mods.toml", MODS_TOML.getBytes(StandardCharsets.UTF_8)))).loader);
        assertEquals(Converter.Verdict.UNSUPPORTED, c.detect(jar(Map.of("mcmod.info", new byte[] {'['}))).verdict);
    }

    @Test
    void versionRanges() {
        assertTrue(VersionRange.contains("[1.21,1.21.2)", "1.21.1"));
        assertTrue(VersionRange.contains("[1.21.1]", "1.21.1"));
        assertTrue(VersionRange.contains("[1.21,)", "1.21.1"));
        assertFalse(VersionRange.contains("[1.20.1,1.20.2)", "1.21.1"));
        assertFalse(VersionRange.contains("[1.21.2,)", "1.21.1"));
        assertTrue(VersionRange.contains("[1.20,1.20.6),[1.21,1.22)", "1.21.1"));
    }

    static ClassNode node(byte[] b) {
        ClassNode n = new ClassNode();
        new ClassReader(b).accept(n, 0);
        return n;
    }

    static String calls(ClassNode n) {
        StringBuilder b = new StringBuilder();
        for (MethodNode m : n.methods) {
            for (var insn : m.instructions) {
                if (insn instanceof MethodInsnNode mi) b.append(mi.owner).append('.').append(mi.name).append(mi.desc).append('\n');
            }
        }
        return b.toString();
    }
}
