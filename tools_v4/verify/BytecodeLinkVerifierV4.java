// Copyright (c) 2026 Aling7788565. All Rights Reserved.
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.LocalVariableNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.MultiANewArrayInsnNode;
import org.objectweb.asm.tree.TryCatchBlockNode;
import org.objectweb.asm.tree.TypeInsnNode;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Clean-room offline OW2 ASM 9.11 (Opcodes.ASM9, Java 25 major 69) bytecode verifier
 * for Zoltraak: Cinematic Edition v4.0 (Minecraft 26.4 / NeoForge 26.4 / Vulkan Renderpearl).
 *
 * Enforces:
 * 1. Full unobfuscated class, superclass, interface, method, field, and invokedynamic link verification
 *    against JDK 25 (jrt:/) + libs_26_4/ + optional compile-only libs_26_4/optional/ (flagged clearly).
 * 2. Zero Legacy & Zero-GL Hard Guard (bans org/lwjgl/opengl/*, GlStateManager, ShaderInstance,
 *    ResourceLocation, software/bernie/geckolib/*, Forge 1.20.1 packages, and io/redspace/ironsspellbooks/*
 *    outside the explicit optional bridge allowlist com/frierenflight/zoltraakcinematic/compat/iss/).
 * 3. Renderpearl Resource Lifecycle Guard (detects allocations of GpuTexture, GpuTextureView, GpuBuffer,
 *    MappableRingBuffer, and RenderPass without AutoCloseable/UncheckedAutoCloseable or close()/release()).
 * 4. Dedicated-Server Dist-Leak Check (bans non-client classes from referencing net/minecraft/client/*,
 *    com/mojang/renderpearl/*, com/mojang/blaze3d/*, org/lwjgl/*, or com/frierenflight/.../client/*).
 * 5. Bytecode Major Version (<= 69) & Zero SRG Reference Check (zero m_XXXX_ / f_XXXX_ / Forge 1.20.1).
 * 6. Optional unobfuscated Mixin target verification (when --mixin-config is supplied).
 */
public final class BytecodeLinkVerifierV4 {

    private static final int DEFAULT_MAX_CLASS_MAJOR = Opcodes.V25; // 69 (Java 25)

    private static final String ISS_BRIDGE_ALLOWLIST_PREFIX =
            "com/frierenflight/zoltraakcinematic/compat/iss/";

    private static final String[] STRICT_OWNER_PREFIXES = {
            "com/frierenflight/",
            "net/minecraft/",
            "com/mojang/",
            "net/neoforged/",
            "net/caffeinemc/",
            "net/irisshaders/",
            "org/joml/",
            "org/lwjgl/",
            "org/spongepowered/",
            "java/",
            "javax/",
            "com/google/",
            "it/unimi/dsi/fastutil/",
            "org/slf4j/"
    };

    private static final String[] CLIENT_ONLY_SYMBOL_PREFIXES = {
            "net/minecraft/client/",
            "com/mojang/renderpearl/",
            "com/mojang/blaze3d/",
            "net/neoforged/neoforge/client/",
            "org/lwjgl/",
            "net/caffeinemc/mods/sodium/",
            "net/irisshaders/",
            "com/frierenflight/zoltraakcinematic/client/",
            "com/frierenflight/zoltraakcinematic/compat/sodium/",
            "com/frierenflight/zoltraakcinematic/compat/iris/"
    };

    private static final Set<String> SIG_POLY_OWNERS = Set.of(
            "java/lang/invoke/MethodHandle",
            "java/lang/invoke/VarHandle"
    );

    private static final Set<String> MIXIN_HOOK_ANNOTATIONS = Set.of(
            "Lorg/spongepowered/asm/mixin/injection/Inject;",
            "Lorg/spongepowered/asm/mixin/injection/Redirect;",
            "Lorg/spongepowered/asm/mixin/injection/ModifyArg;",
            "Lorg/spongepowered/asm/mixin/injection/ModifyArgs;",
            "Lorg/spongepowered/asm/mixin/injection/ModifyVariable;",
            "Lorg/spongepowered/asm/mixin/injection/ModifyConstant;",
            "Lorg/spongepowered/asm/mixin/Overwrite;"
    );

    private static final Pattern DESC_OR_SIG_CLASS_PATTERN = Pattern.compile("L([A-Za-z0-9_$/]+)[;<]");
    private static final Pattern SRG_METHOD_PATTERN = Pattern.compile("^(?:m_\\d+_|func_\\d+_[A-Za-z0-9_]+)$");
    private static final Pattern SRG_FIELD_PATTERN = Pattern.compile("^(?:f_\\d+_|field_\\d+_[A-Za-z0-9_]+)$");

    private static final class ClassInfo {
        final String name;
        String superName;
        final List<String> interfaces = new ArrayList<>();
        final Set<String> methods = new HashSet<>();      // name + desc
        final Set<String> methodNames = new HashSet<>();  // name
        final Set<String> fields = new HashSet<>();       // name + ":" + desc
        final Set<String> fieldNames = new HashSet<>();   // name
        boolean optional;
        String sourceOrigin;

        ClassInfo(String name) {
            this.name = name;
        }
    }

    private final Map<String, ClassInfo> index = new HashMap<>();
    private final Set<String> missingJdkLookups = new HashSet<>();
    private final List<String> errors = new ArrayList<>();
    private final Set<String> unindexedExternalOwners = new LinkedHashSet<>();
    private final Map<String, Set<String>> optionalCompileRefs = new LinkedHashMap<>();

    private final FileSystem jrtFs;
    private final Map<String, List<String>> jrtPackageModulesCache = new HashMap<>();

    private int checkedClasses = 0;
    private int checkedServerSafeClasses = 0;
    private int checkedMethodRefs = 0;
    private int checkedFieldRefs = 0;
    private int checkedIndyRefs = 0;
    private int checkedRenderpearlClasses = 0;
    private int checkedMixinTargets = 0;
    private int maxObservedMajor = 0;

    public BytecodeLinkVerifierV4() {
        FileSystem fs = null;
        try {
            fs = FileSystems.getFileSystem(URI.create("jrt:/"));
        } catch (Throwable ignored) {
            // Fallback to system classloader resource lookup if jrt:/ is unavailable
        }
        this.jrtFs = fs;
    }

    public static void main(String[] args) throws Exception {
        Path modJar = null;
        Path libsDir = null;
        Path optionalLibsDir = null;
        List<Path> extraJars = new ArrayList<>();
        String mixinConfig = null;
        int maxMajor = DEFAULT_MAX_CLASS_MAJOR;
        boolean skipLinkCheck = false;

        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--mod-jar" -> modJar = Path.of(requireArg(args, ++i, "--mod-jar"));
                case "--libs-dir" -> libsDir = Path.of(requireArg(args, ++i, "--libs-dir"));
                case "--optional-libs-dir" -> optionalLibsDir = Path.of(requireArg(args, ++i, "--optional-libs-dir"));
                case "--extra-jar" -> extraJars.add(Path.of(requireArg(args, ++i, "--extra-jar")));
                case "--mixin-config" -> mixinConfig = requireArg(args, ++i, "--mixin-config");
                case "--max-major" -> maxMajor = Integer.parseInt(requireArg(args, ++i, "--max-major"));
                case "--skip-link-check" -> skipLinkCheck = true;
                default -> throw new IllegalArgumentException("Unknown argument: " + args[i]);
            }
        }

        if (modJar == null) {
            System.err.println(
                    "Usage: BytecodeLinkVerifierV4 --mod-jar <jar> [--libs-dir <dir>] "
                            + "[--optional-libs-dir <dir>] [--extra-jar <jar>] "
                            + "[--mixin-config <entry>] [--max-major <69>] [--skip-link-check]");
            System.exit(2);
        }

        if (optionalLibsDir == null && libsDir != null) {
            Path candidate = libsDir.resolve("optional");
            if (Files.isDirectory(candidate)) {
                optionalLibsDir = candidate;
            }
        }

        BytecodeLinkVerifierV4 verifier = new BytecodeLinkVerifierV4();
        boolean ok = verifier.run(modJar, libsDir, optionalLibsDir, extraJars, mixinConfig, maxMajor, skipLinkCheck);
        System.exit(ok ? 0 : 1);
    }

    private static String requireArg(String[] args, int index, String flag) {
        if (index >= args.length) {
            throw new IllegalArgumentException("Missing value for " + flag);
        }
        return args[index];
    }

    private boolean run(
            Path modJar,
            Path libsDir,
            Path optionalLibsDir,
            List<Path> extraJars,
            String mixinConfig,
            int maxMajor,
            boolean skipLinkCheck
    ) throws IOException {
        if (!Files.isRegularFile(modJar)) {
            System.out.println("FAIL: Mod JAR does not exist: " + modJar);
            return false;
        }

        // 1. Index required dependency JARs (libs_26_4/)
        int requiredJarCount = 0;
        if (libsDir != null && Files.isDirectory(libsDir)) {
            for (Path jar : collectJarsInDir(libsDir)) {
                indexJar(jar, false, false, jar.getFileName().toString());
                requiredJarCount++;
            }
        }

        // 2. Index optional compile-only dependency JARs (libs_26_4/optional/) and flag them clearly
        int optionalJarCount = 0;
        if (optionalLibsDir != null && Files.isDirectory(optionalLibsDir)) {
            for (Path jar : collectJarsInDir(optionalLibsDir)) {
                indexJar(jar, true, false, "optional/" + jar.getFileName());
                optionalJarCount++;
            }
        }

        // 3. Index any extra JARs (e.g., synthetic test stubs)
        for (Path extra : extraJars) {
            if (Files.isRegularFile(extra)) {
                indexJar(extra, false, false, extra.getFileName().toString());
            }
        }

        // 4. Index the mod JAR itself and collect full ClassNodes
        List<ClassNode> modClasses = indexJar(modJar, false, true, modJar.getFileName().toString());
        if (modClasses.isEmpty()) {
            errors.add("Mod JAR contains 0 compiled .class files: " + modJar);
        }

        MixinDistMetadata mixinMeta = loadMixinDistMetadata(modJar, mixinConfig);

        // 5. Run all 5 verification passes over every mod class
        for (ClassNode cn : modClasses) {
            checkedClasses++;
            verifyMajorVersionAndZeroSrg(cn, maxMajor);
            verifyZeroLegacyAndZeroGl(cn);
            verifyDedicatedServerDistSafety(cn, mixinMeta);
            verifyRenderpearlResourceLifecycle(cn);
            if (!skipLinkCheck) {
                verifyBytecodeLinks(cn);
            }
        }

        // 6. Optional unobfuscated Mixin target check
        if (mixinConfig != null && !mixinConfig.isEmpty()) {
            verifyUnobfuscatedMixins(modJar, modClasses, mixinConfig);
        }

        String optionalSummary = formatOptionalRefsSummary(optionalJarCount);
        if (errors.isEmpty()) {
            System.out.printf(
                    "OK: Verified %d classes (max major %d <= %d, %d server-safe, %d Renderpearl-allocating), "
                            + "%d method refs, %d field refs, %d indy refs, %d mixin targets "
                            + "(0 errors; %d libs + %d optional jars; %s; %d unindexed non-core owners)%n",
                    checkedClasses, maxObservedMajor, maxMajor, checkedServerSafeClasses, checkedRenderpearlClasses,
                    checkedMethodRefs, checkedFieldRefs, checkedIndyRefs, checkedMixinTargets,
                    requiredJarCount, optionalJarCount, optionalSummary, unindexedExternalOwners.size());
            return true;
        }

        System.out.printf("FAIL: %d bytecode verification error(s) found across %d classes:%n",
                errors.size(), checkedClasses);
        int limit = Math.min(errors.size(), 50);
        for (int i = 0; i < limit; i++) {
            System.out.println("  - " + errors.get(i));
        }
        if (errors.size() > limit) {
            System.out.printf("  ... and %d more error(s).%n", errors.size() - limit);
        }
        return false;
    }

    private String formatOptionalRefsSummary(int optionalJarCount) {
        if (optionalCompileRefs.isEmpty()) {
            return "0 optional compile-only refs";
        }
        int totalRefs = 0;
        for (Set<String> targets : optionalCompileRefs.values()) {
            totalRefs += targets.size();
        }
        return totalRefs + " optional compile-only ref(s) across " + optionalCompileRefs.size()
                + " jar(s) " + optionalCompileRefs.keySet();
    }

    private static List<Path> collectJarsInDir(Path dir) throws IOException {
        List<Path> jars = new ArrayList<>();
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir, "*.jar")) {
            for (Path p : stream) {
                if (Files.isRegularFile(p)) {
                    jars.add(p);
                }
            }
        }
        jars.sort(Comparator.comparingInt((Path p) -> {
            String n = p.getFileName().toString().toLowerCase();
            if (n.startsWith("minecraft-client-patched-")) return 0;
            if (n.startsWith("neoforge-") && n.endsWith("-universal.jar")) return 1;
            return 2;
        }).thenComparing(p -> p.getFileName().toString()));
        return jars;
    }

    private List<ClassNode> indexJar(Path jarPath, boolean optional, boolean collectNodes, String origin)
            throws IOException {
        List<ClassNode> collected = collectNodes ? new ArrayList<>() : Collections.emptyList();
        try (ZipFile zip = new ZipFile(jarPath.toFile())) {
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                String name = entry.getName();
                if (!name.endsWith(".class")
                        || name.startsWith("META-INF/")
                        || name.endsWith("module-info.class")
                        || name.endsWith("package-info.class")) {
                    continue;
                }
                try (InputStream in = zip.getInputStream(entry)) {
                    byte[] bytes = in.readAllBytes();
                    ClassReader reader = new ClassReader(bytes);
                    ClassNode cn = new ClassNode(Opcodes.ASM9);
                    int flags = collectNodes
                            ? 0
                            : (ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
                    reader.accept(cn, flags);
                    if (collectNodes) {
                        collected.add(cn);
                    }
                    registerClassNode(cn, optional, origin);
                }
            }
        }
        return collected;
    }

    private void registerClassNode(ClassNode cn, boolean optional, String origin) {
        ClassInfo existing = index.get(cn.name);
        if (existing != null) {
            for (MethodNode m : cn.methods) {
                existing.methods.add(m.name + m.desc);
                existing.methodNames.add(m.name);
            }
            for (FieldNode f : cn.fields) {
                existing.fields.add(f.name + ":" + f.desc);
                existing.fieldNames.add(f.name);
            }
            if (existing.superName == null && cn.superName != null) {
                existing.superName = cn.superName;
            }
            if (cn.interfaces != null) {
                for (String itf : cn.interfaces) {
                    if (!existing.interfaces.contains(itf)) {
                        existing.interfaces.add(itf);
                    }
                }
            }
            // If also present in a required JAR, do not treat as optional
            if (!optional) {
                existing.optional = false;
                existing.sourceOrigin = origin;
            }
            return;
        }

        ClassInfo info = new ClassInfo(cn.name);
        info.superName = cn.superName;
        if (cn.interfaces != null) {
            info.interfaces.addAll(cn.interfaces);
        }
        info.optional = optional;
        info.sourceOrigin = origin;
        for (MethodNode m : cn.methods) {
            info.methods.add(m.name + m.desc);
            info.methodNames.add(m.name);
        }
        for (FieldNode f : cn.fields) {
            info.fields.add(f.name + ":" + f.desc);
            info.fieldNames.add(f.name);
        }
        index.put(cn.name, info);
    }

    private ClassInfo resolveClass(String internalName) {
        if (internalName == null) return null;
        if (internalName.startsWith("[")) {
            internalName = "java/lang/Object";
        }
        ClassInfo info = index.get(internalName);
        if (info != null) {
            return info;
        }
        if (missingJdkLookups.contains(internalName)) {
            return null;
        }

        byte[] jdkBytes = readJdkClassBytes(internalName);
        if (jdkBytes == null) {
            missingJdkLookups.add(internalName);
            return null;
        }
        ClassReader reader = new ClassReader(jdkBytes);
        ClassNode cn = new ClassNode(Opcodes.ASM9);
        reader.accept(cn, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        registerClassNode(cn, false, "jrt:/");
        return index.get(internalName);
    }

    private byte[] readJdkClassBytes(String internalName) {
        // 1. Prefer explicit JDK 25 jrt:/ lookup via /packages/<pkg> -> /modules/<mod>/<internalName>.class
        if (jrtFs != null) {
            int lastSlash = internalName.lastIndexOf('/');
            if (lastSlash > 0) {
                String dottedPkg = internalName.substring(0, lastSlash).replace('/', '.');
                List<String> modules = jrtPackageModulesCache.computeIfAbsent(dottedPkg, this::lookupJrtModulesForPackage);
                for (String modName : modules) {
                    Path clsPath = jrtFs.getPath("/modules", modName, internalName + ".class");
                    if (Files.isRegularFile(clsPath)) {
                        try {
                            return Files.readAllBytes(clsPath);
                        } catch (IOException ignored) {
                            // Try next candidate
                        }
                    }
                }
            }
        }
        // 2. Fallback to system classloader resource stream
        try (InputStream in = ClassLoader.getSystemResourceAsStream(internalName + ".class")) {
            return in != null ? in.readAllBytes() : null;
        } catch (IOException ex) {
            return null;
        }
    }

    private List<String> lookupJrtModulesForPackage(String dottedPkg) {
        Path pkgDir = jrtFs.getPath("/packages", dottedPkg);
        if (!Files.isDirectory(pkgDir)) {
            return Collections.emptyList();
        }
        List<String> modules = new ArrayList<>();
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(pkgDir)) {
            for (Path entry : stream) {
                Path fn = entry.getFileName();
                if (fn != null) {
                    modules.add(fn.toString());
                }
            }
        } catch (IOException ignored) {
            return Collections.emptyList();
        }
        return modules;
    }

    private List<String> collectHierarchy(String start) {
        List<String> result = new ArrayList<>();
        Set<String> visited = new HashSet<>();
        Deque<String> queue = new ArrayDeque<>();
        queue.add(start);
        visited.add(start);
        while (!queue.isEmpty()) {
            String cur = queue.poll();
            result.add(cur);
            ClassInfo info = resolveClass(cur);
            if (info == null) continue;
            if (info.superName != null && visited.add(info.superName)) {
                queue.add(info.superName);
            }
            for (String itf : info.interfaces) {
                if (visited.add(itf)) {
                    queue.add(itf);
                }
            }
        }
        if (visited.add("java/lang/Object")) {
            result.add("java/lang/Object");
        }
        return result;
    }

    // =========================================================================
    // Check 1: Bytecode Major Version (<= 69) & Zero SRG / Forge 1.20.1
    // =========================================================================
    private void verifyMajorVersionAndZeroSrg(ClassNode cn, int maxMajor) {
        int major = cn.version & 0xFFFF;
        if (major > maxObservedMajor) {
            maxObservedMajor = major;
        }
        if (major > maxMajor) {
            errors.add(cn.name + " -> classfile major version " + major
                    + " exceeds Java 25 limit (" + maxMajor + ")");
        }

        Set<String> srgHits = new LinkedHashSet<>();
        for (FieldNode fn : cn.fields) {
            if (SRG_FIELD_PATTERN.matcher(fn.name).matches()) {
                srgHits.add(cn.name + "." + fn.name + " -> forbidden SRG field declaration");
            }
        }
        for (MethodNode mn : cn.methods) {
            if (SRG_METHOD_PATTERN.matcher(mn.name).matches()) {
                srgHits.add(cn.name + "#" + mn.name + " -> forbidden SRG method declaration");
            }
            if (mn.instructions == null) continue;
            for (AbstractInsnNode insn = mn.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (insn instanceof MethodInsnNode min) {
                    if (SRG_METHOD_PATTERN.matcher(min.name).matches()) {
                        srgHits.add(cn.name + "#" + mn.name + " -> forbidden SRG method ref "
                                + min.owner + "." + min.name + min.desc);
                    }
                } else if (insn instanceof FieldInsnNode fin) {
                    if (SRG_FIELD_PATTERN.matcher(fin.name).matches()) {
                        srgHits.add(cn.name + "#" + mn.name + " -> forbidden SRG field ref "
                                + fin.owner + "." + fin.name + ":" + fin.desc);
                    }
                } else if (insn instanceof InvokeDynamicInsnNode indy && indy.bsmArgs != null) {
                    for (Object arg : indy.bsmArgs) {
                        if (arg instanceof Handle h) {
                            if (SRG_METHOD_PATTERN.matcher(h.getName()).matches()
                                    || SRG_FIELD_PATTERN.matcher(h.getName()).matches()) {
                                srgHits.add(cn.name + "#" + mn.name + " -> forbidden SRG handle ref "
                                        + h.getOwner() + "." + h.getName() + h.getDesc());
                            }
                        }
                    }
                }
            }
        }
        errors.addAll(srgHits);
    }

    // =========================================================================
    // Check 2: Zero Legacy & Zero-GL Hard Guard
    // =========================================================================
    private static String classifyForbiddenLegacyOrGlSymbol(String className, String symbol) {
        if (symbol == null || symbol.isEmpty()) return null;
        String norm = unwrapArrayElementInternalName(symbol);
        if (norm == null) return null;

        if (norm.startsWith("org/lwjgl/opengl/")) {
            return "Zero-GL guard: forbidden raw OpenGL reference " + norm;
        }
        if (norm.equals("com/mojang/blaze3d/platform/GlStateManager")
                || norm.startsWith("com/mojang/blaze3d/platform/GlStateManager$")) {
            return "Zero-GL guard: forbidden GlStateManager reference " + norm;
        }
        if (norm.equals("net/minecraft/client/renderer/ShaderInstance")
                || norm.startsWith("net/minecraft/client/renderer/ShaderInstance$")) {
            return "Zero-Legacy guard: forbidden ShaderInstance reference " + norm;
        }
        if (norm.equals("net/minecraft/resources/ResourceLocation")
                || norm.startsWith("net/minecraft/resources/ResourceLocation$")) {
            return "Zero-Legacy guard: forbidden ResourceLocation reference (use net/minecraft/resources/Identifier) " + norm;
        }
        if (norm.startsWith("software/bernie/geckolib/")) {
            return "Zero-Legacy guard: forbidden GeckoLib reference " + norm;
        }
        if (norm.startsWith("io/redspace/ironsspellbooks/")) {
            if (!className.startsWith(ISS_BRIDGE_ALLOWLIST_PREFIX)) {
                return "Zero-Legacy guard: forbidden Iron's Spells reference outside compat/iss/ allowlist " + norm;
            }
            return null;
        }
        if (norm.startsWith("net/minecraftforge/") || norm.startsWith("cpw/mods/forge/")) {
            return "Zero-Legacy guard: forbidden Forge 1.20.1 package reference " + norm;
        }
        return null;
    }

    private void verifyZeroLegacyAndZeroGl(ClassNode cn) {
        Set<String> reported = new LinkedHashSet<>();

        checkForbiddenSymbol(cn.name, cn.name + " (extends)", cn.superName, reported);
        if (cn.interfaces != null) {
            for (String itf : cn.interfaces) {
                checkForbiddenSymbol(cn.name, cn.name + " (implements)", itf, reported);
            }
        }
        checkForbiddenDescriptor(cn.name, cn.name + " (signature)", cn.signature, reported);
        checkForbiddenAnnotations(cn.name, cn.name + " (annotation)", cn.visibleAnnotations, cn.invisibleAnnotations, reported);

        for (FieldNode fn : cn.fields) {
            String fCtx = cn.name + "." + fn.name;
            checkForbiddenDescriptor(cn.name, fCtx, fn.desc, reported);
            checkForbiddenDescriptor(cn.name, fCtx, fn.signature, reported);
            checkForbiddenAnnotations(cn.name, fCtx, fn.visibleAnnotations, fn.invisibleAnnotations, reported);
        }

        for (MethodNode mn : cn.methods) {
            String mCtx = cn.name + "#" + mn.name;
            checkForbiddenDescriptor(cn.name, mCtx + " (desc)", mn.desc, reported);
            checkForbiddenDescriptor(cn.name, mCtx + " (sig)", mn.signature, reported);
            checkForbiddenAnnotations(cn.name, mCtx, mn.visibleAnnotations, mn.invisibleAnnotations, reported);
            if (mn.exceptions != null) {
                for (String ex : mn.exceptions) {
                    checkForbiddenSymbol(cn.name, mCtx + " (throws)", ex, reported);
                }
            }
            if (mn.tryCatchBlocks != null) {
                for (TryCatchBlockNode tcb : mn.tryCatchBlocks) {
                    checkForbiddenSymbol(cn.name, mCtx + " (catch)", tcb.type, reported);
                }
            }
            if (mn.localVariables != null) {
                for (LocalVariableNode lv : mn.localVariables) {
                    checkForbiddenDescriptor(cn.name, mCtx + " (local " + lv.name + ")", lv.desc, reported);
                    checkForbiddenDescriptor(cn.name, mCtx + " (local " + lv.name + ")", lv.signature, reported);
                }
            }
            if (mn.instructions != null) {
                for (AbstractInsnNode insn = mn.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                    if (insn instanceof TypeInsnNode tin) {
                        checkForbiddenSymbol(cn.name, mCtx, tin.desc, reported);
                    } else if (insn instanceof MultiANewArrayInsnNode man) {
                        checkForbiddenDescriptor(cn.name, mCtx, man.desc, reported);
                    } else if (insn instanceof LdcInsnNode ldc && ldc.cst instanceof Type t) {
                        checkForbiddenDescriptor(cn.name, mCtx + " [ldc]", t.getDescriptor(), reported);
                    } else if (insn instanceof MethodInsnNode min) {
                        checkForbiddenSymbol(cn.name, mCtx, min.owner, reported);
                        checkForbiddenDescriptor(cn.name, mCtx, min.desc, reported);
                    } else if (insn instanceof FieldInsnNode fin) {
                        checkForbiddenSymbol(cn.name, mCtx, fin.owner, reported);
                        checkForbiddenDescriptor(cn.name, mCtx, fin.desc, reported);
                    } else if (insn instanceof InvokeDynamicInsnNode indy) {
                        checkForbiddenDescriptor(cn.name, mCtx + " [indy]", indy.desc, reported);
                        if (indy.bsm != null) {
                            checkForbiddenSymbol(cn.name, mCtx + " [bsm]", indy.bsm.getOwner(), reported);
                            checkForbiddenDescriptor(cn.name, mCtx + " [bsm]", indy.bsm.getDesc(), reported);
                        }
                        if (indy.bsmArgs != null) {
                            for (Object arg : indy.bsmArgs) {
                                if (arg instanceof Type t) {
                                    checkForbiddenDescriptor(cn.name, mCtx + " [indyArg]", t.getDescriptor(), reported);
                                } else if (arg instanceof Handle h) {
                                    checkForbiddenSymbol(cn.name, mCtx + " [handle]", h.getOwner(), reported);
                                    checkForbiddenDescriptor(cn.name, mCtx + " [handle]", h.getDesc(), reported);
                                }
                            }
                        }
                    }
                }
            }
        }
        errors.addAll(reported);
    }

    private static void checkForbiddenSymbol(String ownerClass, String ctx, String symbol, Set<String> reported) {
        String reason = classifyForbiddenLegacyOrGlSymbol(ownerClass, symbol);
        if (reason != null) {
            reported.add(ctx + " -> " + reason);
        }
    }

    private static void checkForbiddenDescriptor(String ownerClass, String ctx, String descOrSig, Set<String> reported) {
        if (descOrSig == null || descOrSig.isEmpty()) return;
        Matcher m = DESC_OR_SIG_CLASS_PATTERN.matcher(descOrSig);
        while (m.find()) {
            String reason = classifyForbiddenLegacyOrGlSymbol(ownerClass, m.group(1));
            if (reason != null) {
                reported.add(ctx + " -> " + reason);
            }
        }
    }

    private static void checkForbiddenAnnotations(
            String ownerClass,
            String ctx,
            List<AnnotationNode> visible,
            List<AnnotationNode> invisible,
            Set<String> reported
    ) {
        for (AnnotationNode an : allAnnotations(visible, invisible)) {
            checkForbiddenDescriptor(ownerClass, ctx, an.desc, reported);
            if (an.values != null) {
                for (int i = 1; i < an.values.size(); i += 2) {
                    scanAnnotationValueForForbidden(ownerClass, ctx, an.values.get(i), reported);
                }
            }
        }
    }

    private static void scanAnnotationValueForForbidden(
            String ownerClass, String ctx, Object val, Set<String> reported
    ) {
        if (val instanceof Type t) {
            checkForbiddenDescriptor(ownerClass, ctx, t.getDescriptor(), reported);
        } else if (val instanceof AnnotationNode nested) {
            checkForbiddenDescriptor(ownerClass, ctx, nested.desc, reported);
        } else if (val instanceof List<?> list) {
            for (Object item : list) {
                scanAnnotationValueForForbidden(ownerClass, ctx, item, reported);
            }
        }
    }

    // =========================================================================
    // Check 3: Renderpearl Resource Lifecycle Guard
    // =========================================================================
    private static String classifyRenderpearlResourceType(String internalName) {
        if (internalName == null) return null;
        String norm = unwrapArrayElementInternalName(internalName);
        if (norm == null) return null;
        boolean renderpearlOrRendererPkg = norm.startsWith("com/mojang/renderpearl/")
                || norm.startsWith("com/mojang/blaze3d/")
                || norm.startsWith("net/minecraft/client/renderer/");
        if (!renderpearlOrRendererPkg) {
            return null;
        }
        String simple = simpleName(norm);
        return switch (simple) {
            case "GpuTexture", "BaseGpuTexture", "VulkanGpuTexture", "GlTexture" -> "GpuTexture";
            case "GpuTextureView", "BaseGpuTextureView", "VulkanGpuTextureView", "GlTextureView" -> "GpuTextureView";
            case "GpuBuffer", "BaseGpuBuffer", "VulkanGpuBuffer", "GlBuffer" -> "GpuBuffer";
            case "MappableRingBuffer" -> "MappableRingBuffer";
            case "RenderPass", "FrontendRenderPass", "VulkanRenderPass", "GlRenderPass" -> "RenderPass";
            default -> null;
        };
    }

    private static String simpleName(String internalName) {
        int slash = internalName.lastIndexOf('/');
        String tail = slash >= 0 ? internalName.substring(slash + 1) : internalName;
        int dollar = tail.lastIndexOf('$');
        return dollar >= 0 ? tail.substring(dollar + 1) : tail;
    }

    private boolean implementsAutoCloseable(ClassNode cn) {
        for (String ancestor : collectHierarchy(cn.name)) {
            if ("java/lang/AutoCloseable".equals(ancestor)
                    || "java/io/Closeable".equals(ancestor)
                    || "com/mojang/renderpearl/util/UncheckedAutoCloseable".equals(ancestor)
                    || "UncheckedAutoCloseable".equals(simpleName(ancestor))) {
                return true;
            }
        }
        return false;
    }

    private void verifyRenderpearlResourceLifecycle(ClassNode cn) {
        Set<String> allocatedKinds = new LinkedHashSet<>();
        Set<String> closedKinds = new LinkedHashSet<>();
        boolean callsUncheckedSafeClose = false;

        for (MethodNode mn : cn.methods) {
            if (mn.instructions == null) continue;
            for (AbstractInsnNode insn = mn.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (insn instanceof TypeInsnNode tin && tin.getOpcode() == Opcodes.NEW) {
                    String kind = classifyRenderpearlResourceType(tin.desc);
                    if ("MappableRingBuffer".equals(kind)) {
                        allocatedKinds.add(kind);
                    }
                } else if (insn instanceof MethodInsnNode min) {
                    // Allocation detection
                    if ("<init>".equals(min.name)) {
                        String kind = classifyRenderpearlResourceType(min.owner);
                        if ("MappableRingBuffer".equals(kind)) {
                            allocatedKinds.add(kind);
                        }
                    } else if ("createTexture".equals(min.name)
                            || "createTextureView".equals(min.name)
                            || "createBuffer".equals(min.name)
                            || "createRenderPass".equals(min.name)) {
                        Type ret = Type.getReturnType(min.desc);
                        if (ret.getSort() == Type.OBJECT) {
                            String retKind = classifyRenderpearlResourceType(ret.getInternalName());
                            if (retKind != null) {
                                allocatedKinds.add(retKind);
                            }
                        }
                    }

                    // Cleanup detection (close() / release() / UncheckedAutoCloseable.safeClose())
                    if ("close".equals(min.name) || "release".equals(min.name)) {
                        String ownerKind = classifyRenderpearlResourceType(min.owner);
                        if (ownerKind != null) {
                            closedKinds.add(ownerKind);
                        } else if ("com/mojang/renderpearl/util/UncheckedAutoCloseable".equals(min.owner)
                                || "UncheckedAutoCloseable".equals(simpleName(min.owner))) {
                            callsUncheckedSafeClose = true;
                        }
                    } else if ("safeClose".equals(min.name)
                            && ("com/mojang/renderpearl/util/UncheckedAutoCloseable".equals(min.owner)
                            || "UncheckedAutoCloseable".equals(simpleName(min.owner)))) {
                        callsUncheckedSafeClose = true;
                    }
                }
            }
        }

        if (allocatedKinds.isEmpty()) {
            return;
        }
        checkedRenderpearlClasses++;

        if (implementsAutoCloseable(cn)) {
            return;
        }

        for (String kind : allocatedKinds) {
            boolean closed = closedKinds.contains(kind)
                    || (callsUncheckedSafeClose && !"MappableRingBuffer".equals(kind));
            if (!closed) {
                errors.add(cn.name + " -> Renderpearl resource lifecycle leak: allocates " + kind
                        + " without implementing AutoCloseable/UncheckedAutoCloseable or calling close()/release() on "
                        + kind);
            }
        }
    }

    // =========================================================================
    // Check 4: Dedicated-Server Dist-Leak Check
    // =========================================================================
    private static final class MixinDistMetadata {
        final Set<String> clientOnlyMixins = new HashSet<>();
        final Set<String> commonMixins = new HashSet<>();
        boolean hasConfig;
    }

    private static MixinDistMetadata loadMixinDistMetadata(Path modJar, String mixinConfig) throws IOException {
        MixinDistMetadata meta = new MixinDistMetadata();
        if (mixinConfig == null || mixinConfig.isEmpty()) {
            return meta;
        }
        try (ZipFile zip = new ZipFile(modJar.toFile())) {
            ZipEntry entry = zip.getEntry(mixinConfig);
            if (entry == null) {
                return meta;
            }
            meta.hasConfig = true;
            String cfgText = new String(zip.getInputStream(entry).readAllBytes(), StandardCharsets.UTF_8);
            String pkg = extractJsonString(cfgText, "package").replace('.', '/');
            for (String shortName : extractJsonStringArray(cfgText, "client")) {
                meta.clientOnlyMixins.add(pkg + "/" + shortName.replace('.', '/'));
            }
            for (String shortName : extractJsonStringArray(cfgText, "mixins")) {
                meta.commonMixins.add(pkg + "/" + shortName.replace('.', '/'));
            }
        }
        return meta;
    }

    private static boolean isLazyClientBridgeClass(String internalName) {
        if (internalName == null) return false;
        return internalName.endsWith("$ClientSetup")
                || internalName.endsWith("$ClientHandler")
                || internalName.endsWith("$ClientOnly")
                || internalName.contains("$ClientSetup$")
                || internalName.contains("$ClientHandler$")
                || internalName.contains("$ClientOnly$");
    }

    private static boolean isClientOnlyClass(String internalName, MixinDistMetadata mixinMeta) {
        if (internalName == null) return false;
        if (internalName.contains("/client/")
                || internalName.contains("/compat/sodium/")
                || internalName.contains("/compat/iris/")
                || isLazyClientBridgeClass(internalName)) {
            return true;
        }
        for (String clientMixin : mixinMeta.clientOnlyMixins) {
            if (internalName.equals(clientMixin) || internalName.startsWith(clientMixin + "$")) {
                return true;
            }
        }
        if (internalName.contains("/mixin/")) {
            // If mixin config explicitly lists this class in common "mixins", check it for server safety;
            // otherwise classes under .../mixin/... are exempt per dist-safety boundary rules.
            for (String commonMixin : mixinMeta.commonMixins) {
                if (internalName.equals(commonMixin) || internalName.startsWith(commonMixin + "$")) {
                    return false;
                }
            }
            return true;
        }
        return false;
    }

    private static boolean isForbiddenClientSymbol(String internalName) {
        String norm = unwrapArrayElementInternalName(internalName);
        if (norm == null) return false;
        for (String prefix : CLIENT_ONLY_SYMBOL_PREFIXES) {
            if (norm.startsWith(prefix)) {
                return true;
            }
        }
        return norm.startsWith("com/frierenflight/") && norm.contains("/client/");
    }

    private void verifyDedicatedServerDistSafety(ClassNode cn, MixinDistMetadata mixinMeta) {
        if (isClientOnlyClass(cn.name, mixinMeta)) {
            return;
        }
        checkedServerSafeClasses++;
        Set<String> reported = new LinkedHashSet<>();

        checkClientOwnerLeak(cn.name + " (extends)", cn.superName, reported);
        if (cn.interfaces != null) {
            for (String itf : cn.interfaces) {
                checkClientOwnerLeak(cn.name + " (implements)", itf, reported);
            }
        }
        checkClientDescriptorLeak(cn.name + " (signature)", cn.signature, reported);

        for (FieldNode fn : cn.fields) {
            String fCtx = cn.name + "." + fn.name;
            checkClientDescriptorLeak(fCtx, fn.desc, reported);
            checkClientDescriptorLeak(fCtx, fn.signature, reported);
        }

        for (MethodNode mn : cn.methods) {
            String mCtx = cn.name + "#" + mn.name;
            boolean isClinit = "<clinit>".equals(mn.name);
            checkClientDescriptorLeak(mCtx + " (desc)", mn.desc, reported);
            checkClientDescriptorLeak(mCtx + " (sig)", mn.signature, reported);
            if (mn.exceptions != null) {
                for (String ex : mn.exceptions) {
                    checkClientOwnerLeak(mCtx + " (throws)", ex, reported);
                }
            }
            if (mn.tryCatchBlocks != null) {
                for (TryCatchBlockNode tcb : mn.tryCatchBlocks) {
                    checkClientOwnerLeak(mCtx + " (catch)", tcb.type, reported);
                }
            }
            if (mn.localVariables != null) {
                for (LocalVariableNode lv : mn.localVariables) {
                    checkClientDescriptorLeak(mCtx + " (local " + lv.name + ")", lv.desc, reported);
                    checkClientDescriptorLeak(mCtx + " (local " + lv.name + ")", lv.signature, reported);
                }
            }
            if (mn.instructions != null) {
                for (AbstractInsnNode insn = mn.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                    if (insn instanceof TypeInsnNode tin) {
                        checkClientOwnerLeak(mCtx, tin.desc, reported);
                    } else if (insn instanceof MultiANewArrayInsnNode man) {
                        checkClientDescriptorLeak(mCtx, man.desc, reported);
                    } else if (insn instanceof LdcInsnNode ldc && ldc.cst instanceof Type t) {
                        checkClientDescriptorLeak(mCtx + " [ldc]", t.getDescriptor(), reported);
                    } else if (insn instanceof MethodInsnNode min) {
                        checkClientOwnerLeak(mCtx, min.owner, reported);
                        checkClientDescriptorLeak(mCtx, min.desc, reported);
                        if (isClinit && isLazyClientBridgeClass(min.owner)) {
                            reported.add(mCtx + " -> dedicated-server dist leak: static initializer invokes client bridge " + min.owner);
                        }
                    } else if (insn instanceof FieldInsnNode fin) {
                        checkClientOwnerLeak(mCtx, fin.owner, reported);
                        checkClientDescriptorLeak(mCtx, fin.desc, reported);
                        if (isClinit && isLazyClientBridgeClass(fin.owner)) {
                            reported.add(mCtx + " -> dedicated-server dist leak: static initializer accesses client bridge " + fin.owner);
                        }
                    } else if (insn instanceof InvokeDynamicInsnNode indy) {
                        checkClientDescriptorLeak(mCtx + " [indy]", indy.desc, reported);
                        if (indy.bsm != null) {
                            checkClientOwnerLeak(mCtx + " [bsm]", indy.bsm.getOwner(), reported);
                            checkClientDescriptorLeak(mCtx + " [bsm]", indy.bsm.getDesc(), reported);
                        }
                        if (indy.bsmArgs != null) {
                            for (Object arg : indy.bsmArgs) {
                                if (arg instanceof Type t) {
                                    checkClientDescriptorLeak(mCtx + " [indyArg]", t.getDescriptor(), reported);
                                } else if (arg instanceof Handle h) {
                                    checkClientOwnerLeak(mCtx + " [handle]", h.getOwner(), reported);
                                    checkClientDescriptorLeak(mCtx + " [handle]", h.getDesc(), reported);
                                    if (isClinit && isLazyClientBridgeClass(h.getOwner())) {
                                        reported.add(mCtx + " -> dedicated-server dist leak: static initializer binds client bridge " + h.getOwner());
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        errors.addAll(reported);
    }

    private static void checkClientOwnerLeak(String ctx, String internalName, Set<String> reported) {
        if (isForbiddenClientSymbol(internalName)) {
            reported.add(ctx + " -> dedicated-server dist leak referencing client-only class " + internalName);
        }
    }

    private static void checkClientDescriptorLeak(String ctx, String descOrSig, Set<String> reported) {
        if (descOrSig == null || descOrSig.isEmpty()) return;
        Matcher m = DESC_OR_SIG_CLASS_PATTERN.matcher(descOrSig);
        while (m.find()) {
            String internalName = m.group(1);
            if (isForbiddenClientSymbol(internalName)) {
                reported.add(ctx + " -> dedicated-server dist leak referencing client-only class " + internalName);
            }
        }
    }

    // =========================================================================
    // Check 5: Full Unobfuscated Bytecode Link Verification (JDK 25 + libs_26_4)
    // =========================================================================
    private void verifyBytecodeLinks(ClassNode cn) {
        if (cn.superName != null) {
            checkClassExists(cn.name + " (extends)", cn.superName);
        }
        if (cn.interfaces != null) {
            for (String itf : cn.interfaces) {
                checkClassExists(cn.name + " (implements)", itf);
            }
        }

        for (MethodNode mn : cn.methods) {
            if (mn.instructions == null) continue;
            String mCtx = cn.name + "#" + mn.name + mn.desc;
            for (AbstractInsnNode insn = mn.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (insn instanceof TypeInsnNode tin) {
                    checkClassExists(mCtx, tin.desc);
                } else if (insn instanceof MultiANewArrayInsnNode man) {
                    checkClassExists(mCtx, man.desc);
                } else if (insn instanceof LdcInsnNode ldc && ldc.cst instanceof Type t) {
                    if (t.getSort() == Type.OBJECT || t.getSort() == Type.ARRAY) {
                        checkClassExists(mCtx + " [ldc]", t.getInternalName());
                    }
                } else if (insn instanceof MethodInsnNode min) {
                    checkedMethodRefs++;
                    checkMethodRef(mCtx, min.owner, min.name, min.desc);
                } else if (insn instanceof FieldInsnNode fin) {
                    checkedFieldRefs++;
                    checkFieldRef(mCtx, fin.owner, fin.name, fin.desc);
                } else if (insn instanceof InvokeDynamicInsnNode indy) {
                    checkedIndyRefs++;
                    if (indy.bsm != null) {
                        checkedMethodRefs++;
                        checkMethodRef(mCtx + " [bsm]", indy.bsm.getOwner(), indy.bsm.getName(), indy.bsm.getDesc());
                    }
                    if (indy.bsmArgs != null) {
                        for (Object arg : indy.bsmArgs) {
                            if (arg instanceof Handle h) {
                                int tag = h.getTag();
                                if (tag >= Opcodes.H_INVOKEVIRTUAL && tag <= Opcodes.H_INVOKEINTERFACE) {
                                    checkedMethodRefs++;
                                    checkMethodRef(mCtx + " [handle]", h.getOwner(), h.getName(), h.getDesc());
                                } else if (tag >= Opcodes.H_GETFIELD && tag <= Opcodes.H_PUTSTATIC) {
                                    checkedFieldRefs++;
                                    checkFieldRef(mCtx + " [handle]", h.getOwner(), h.getName(), h.getDesc());
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private void recordOptionalIfNeeded(String refFrom, ClassInfo target) {
        if (target != null && target.optional) {
            String origin = target.sourceOrigin != null ? target.sourceOrigin : "optional";
            optionalCompileRefs
                    .computeIfAbsent(origin, k -> new LinkedHashSet<>())
                    .add(refFrom + " -> " + target.name);
        }
    }

    private static String unwrapArrayElementInternalName(String internalName) {
        if (internalName == null || internalName.isEmpty()) return null;
        if (!internalName.startsWith("[")) {
            return internalName;
        }
        Type t = Type.getType(internalName);
        while (t.getSort() == Type.ARRAY) {
            t = t.getElementType();
        }
        return (t.getSort() == Type.OBJECT) ? t.getInternalName() : null;
    }

    private static boolean isStrictOwner(String internalName) {
        String norm = unwrapArrayElementInternalName(internalName);
        if (norm == null) return false;
        for (String prefix : STRICT_OWNER_PREFIXES) {
            if (norm.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    private void checkClassExists(String refFrom, String internalName) {
        String norm = unwrapArrayElementInternalName(internalName);
        if (norm == null) return;
        ClassInfo info = resolveClass(norm);
        if (info == null) {
            if (isStrictOwner(norm)) {
                errors.add(refFrom + " -> missing class " + norm);
            } else {
                unindexedExternalOwners.add(norm);
            }
        } else {
            recordOptionalIfNeeded(refFrom, info);
        }
    }

    private void checkMethodRef(String ctx, String owner, String name, String desc) {
        if (owner.startsWith("[")) {
            if (!hasMethod("java/lang/Object", name, desc)) {
                errors.add(ctx + " -> missing array method " + owner + "." + name + desc);
            }
            return;
        }
        ClassInfo ownerInfo = resolveClass(owner);
        if (ownerInfo == null) {
            if (isStrictOwner(owner)) {
                errors.add(ctx + " -> missing method owner class " + owner + "." + name + desc);
            } else {
                unindexedExternalOwners.add(owner);
            }
            return;
        }
        recordOptionalIfNeeded(ctx, ownerInfo);
        if (!hasMethod(owner, name, desc)) {
            if (hasUnindexedNonStrictAncestor(owner)) {
                return;
            }
            errors.add(ctx + " -> unresolved method " + owner + "." + name + desc);
        }
    }

    private void checkFieldRef(String ctx, String owner, String name, String desc) {
        ClassInfo ownerInfo = resolveClass(owner);
        if (ownerInfo == null) {
            if (isStrictOwner(owner)) {
                errors.add(ctx + " -> missing field owner class " + owner + "." + name + ":" + desc);
            } else {
                unindexedExternalOwners.add(owner);
            }
            return;
        }
        recordOptionalIfNeeded(ctx, ownerInfo);
        if (!hasField(owner, name, desc)) {
            if (hasUnindexedNonStrictAncestor(owner)) {
                return;
            }
            errors.add(ctx + " -> unresolved field " + owner + "." + name + ":" + desc);
        }
    }

    private boolean hasMethod(String owner, String name, String desc) {
        if (owner.startsWith("[")) {
            owner = "java/lang/Object";
        }
        if (SIG_POLY_OWNERS.contains(owner)) {
            return true;
        }
        String key = name + desc;
        for (String cls : collectHierarchy(owner)) {
            ClassInfo info = resolveClass(cls);
            if (info != null && info.methods.contains(key)) {
                return true;
            }
        }
        return false;
    }

    private boolean hasMethodByName(String owner, String name) {
        if (owner.startsWith("[")) {
            owner = "java/lang/Object";
        }
        for (String cls : collectHierarchy(owner)) {
            ClassInfo info = resolveClass(cls);
            if (info != null && info.methodNames.contains(name)) {
                return true;
            }
        }
        return false;
    }

    private boolean hasField(String owner, String name, String desc) {
        String key = name + ":" + desc;
        for (String cls : collectHierarchy(owner)) {
            ClassInfo info = resolveClass(cls);
            if (info != null && info.fields.contains(key)) {
                return true;
            }
        }
        return false;
    }

    private boolean hasFieldByName(String owner, String name) {
        for (String cls : collectHierarchy(owner)) {
            ClassInfo info = resolveClass(cls);
            if (info != null && info.fieldNames.contains(name)) {
                return true;
            }
        }
        return false;
    }

    private boolean hasUnindexedNonStrictAncestor(String owner) {
        Set<String> visited = new HashSet<>();
        Deque<String> queue = new ArrayDeque<>();
        queue.add(owner);
        visited.add(owner);
        while (!queue.isEmpty()) {
            String cur = queue.poll();
            ClassInfo info = resolveClass(cur);
            if (info == null) {
                if (!isStrictOwner(cur)) {
                    unindexedExternalOwners.add(cur);
                    return true;
                }
                continue;
            }
            if (info.superName != null && visited.add(info.superName)) {
                queue.add(info.superName);
            }
            for (String itf : info.interfaces) {
                if (visited.add(itf)) {
                    queue.add(itf);
                }
            }
        }
        return false;
    }

    // =========================================================================
    // Check 6: Unobfuscated Mixin Target Verification (Zero Refmap)
    // =========================================================================
    private void verifyUnobfuscatedMixins(Path modJar, List<ClassNode> modClasses, String mixinConfig)
            throws IOException {
        Map<String, ClassNode> byName = new HashMap<>();
        for (ClassNode cn : modClasses) {
            byName.put(cn.name, cn);
        }

        String cfgText;
        try (ZipFile zip = new ZipFile(modJar.toFile())) {
            ZipEntry entry = zip.getEntry(mixinConfig);
            if (entry == null) {
                errors.add("Mixin config missing from JAR: " + mixinConfig);
                return;
            }
            cfgText = new String(zip.getInputStream(entry).readAllBytes(), StandardCharsets.UTF_8);
        }

        String pkg = extractJsonString(cfgText, "package").replace('.', '/');
        List<String> mixinEntries = new ArrayList<>();
        mixinEntries.addAll(extractJsonStringArray(cfgText, "mixins"));
        mixinEntries.addAll(extractJsonStringArray(cfgText, "client"));
        mixinEntries.addAll(extractJsonStringArray(cfgText, "server"));

        for (String shortName : mixinEntries) {
            String mixinInternal = pkg + "/" + shortName.replace('.', '/');
            ClassNode mixinCn = byName.get(mixinInternal);
            if (mixinCn == null) {
                errors.add("Mixin class listed in " + mixinConfig + " missing from JAR: " + mixinInternal);
                continue;
            }
            List<String> targetClasses = extractMixinTargetClasses(mixinCn);
            if (targetClasses.isEmpty()) {
                errors.add("Mixin " + mixinInternal + " has no @Mixin target classes");
                continue;
            }
            for (String targetCls : targetClasses) {
                checkedMixinTargets++;
                if (resolveClass(targetCls) == null) {
                    errors.add("Mixin " + mixinInternal + " targets missing class: " + targetCls);
                }
            }
            for (MethodNode mn : mixinCn.methods) {
                for (AnnotationNode an : allAnnotations(mn.visibleAnnotations, mn.invisibleAnnotations)) {
                    if (MIXIN_HOOK_ANNOTATIONS.contains(an.desc)) {
                        for (String spec : extractAnnotationStringList(an, "method")) {
                            checkedMixinTargets++;
                            verifyResolvedMethodSpec(mixinInternal + "#" + mn.name, targetClasses, spec);
                        }
                    } else if ("Lorg/spongepowered/asm/mixin/Shadow;".equals(an.desc)) {
                        checkedMixinTargets++;
                        verifyResolvedMethodSpec(mixinInternal + "#" + mn.name, targetClasses, mn.name + mn.desc);
                    }
                }
            }
            for (FieldNode fn : mixinCn.fields) {
                for (AnnotationNode an : allAnnotations(fn.visibleAnnotations, fn.invisibleAnnotations)) {
                    if ("Lorg/spongepowered/asm/mixin/Shadow;".equals(an.desc)) {
                        checkedMixinTargets++;
                        boolean matched = false;
                        for (String t : targetClasses) {
                            if (hasFieldByName(t, fn.name)) {
                                matched = true;
                                break;
                            }
                        }
                        if (!matched) {
                            errors.add("Mixin " + mixinInternal + " @Shadow field not found on targets "
                                    + targetClasses + ": " + fn.name);
                        }
                    }
                }
            }
        }
    }

    private void verifyResolvedMethodSpec(String ctx, List<String> defaultTargets, String spec) {
        String ownerOverride = null;
        String rest = spec;
        if (rest.startsWith("L")) {
            int semi = rest.indexOf(';');
            if (semi > 1) {
                ownerOverride = rest.substring(1, semi);
                rest = rest.substring(semi + 1);
            }
        }

        List<String> owners = (ownerOverride != null) ? List.of(ownerOverride) : defaultTargets;
        if (ownerOverride != null && resolveClass(ownerOverride) == null) {
            errors.add(ctx + " -> Mixin target owner class does not exist: " + ownerOverride);
            return;
        }

        int paren = rest.indexOf('(');
        if (paren > 0) {
            String mName = rest.substring(0, paren);
            String mDesc = rest.substring(paren);
            for (String owner : owners) {
                if (hasMethod(owner, mName, mDesc)) {
                    return;
                }
            }
            errors.add(ctx + " -> Mixin target method not found on " + owners + ": " + mName + mDesc);
        } else {
            for (String owner : owners) {
                if (hasMethodByName(owner, rest)) {
                    return;
                }
            }
            errors.add(ctx + " -> Mixin target method name not found on " + owners + ": " + rest);
        }
    }

    private static List<String> extractMixinTargetClasses(ClassNode cn) {
        List<String> targets = new ArrayList<>();
        for (AnnotationNode an : allAnnotations(cn.visibleAnnotations, cn.invisibleAnnotations)) {
            if (!"Lorg/spongepowered/asm/mixin/Mixin;".equals(an.desc) || an.values == null) continue;
            for (int i = 0; i + 1 < an.values.size(); i += 2) {
                String key = (String) an.values.get(i);
                Object val = an.values.get(i + 1);
                if ("value".equals(key) && val instanceof List<?> list) {
                    for (Object item : list) {
                        if (item instanceof Type t) {
                            targets.add(t.getInternalName());
                        }
                    }
                } else if ("targets".equals(key) && val instanceof List<?> list) {
                    for (Object item : list) {
                        if (item instanceof String s) {
                            targets.add(s.replace('.', '/'));
                        }
                    }
                }
            }
        }
        return targets;
    }

    private static List<AnnotationNode> allAnnotations(List<AnnotationNode> visible, List<AnnotationNode> invisible) {
        List<AnnotationNode> all = new ArrayList<>();
        if (visible != null) all.addAll(visible);
        if (invisible != null) all.addAll(invisible);
        return all;
    }

    private static List<String> extractAnnotationStringList(AnnotationNode an, String attrName) {
        List<String> out = new ArrayList<>();
        if (an.values == null) return out;
        for (int i = 0; i + 1 < an.values.size(); i += 2) {
            if (attrName.equals(an.values.get(i))) {
                Object val = an.values.get(i + 1);
                if (val instanceof String s) {
                    out.add(s);
                } else if (val instanceof List<?> list) {
                    for (Object item : list) {
                        if (item instanceof String s) out.add(s);
                    }
                }
            }
        }
        return out;
    }

    private static String extractJsonString(String json, String key) {
        Matcher m = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*\"([^\"]*)\"").matcher(json);
        return m.find() ? m.group(1) : "";
    }

    private static List<String> extractJsonStringArray(String json, String key) {
        List<String> out = new ArrayList<>();
        Matcher m = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*\\[(.*?)\\]", Pattern.DOTALL).matcher(json);
        if (m.find()) {
            Matcher item = Pattern.compile("\"([^\"]+)\"").matcher(m.group(1));
            while (item.find()) {
                out.add(item.group(1));
            }
        }
        return out;
    }
}
