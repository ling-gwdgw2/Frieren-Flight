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
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.LineNumberNode;
import org.objectweb.asm.tree.LocalVariableNode;
import org.objectweb.asm.tree.LookupSwitchInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.MultiANewArrayInsnNode;
import org.objectweb.asm.tree.TableSwitchInsnNode;
import org.objectweb.asm.tree.TryCatchBlockNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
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
 * Offline ASM 9.7.1 Bytecode Link & Mixin Target Verifier for Zoltraak: Cinematic Edition.
 *
 * Verifies every class, superclass, interface, method call, field access, invokedynamic handle,
 * and Mixin/refmap target inside the built NeoForge 1.21.1 or SRG-remapped Forge 1.20.1 JAR
 * against the actual runtime dependency classpath and Tiny v2 SRG mappings.
 */
public final class BytecodeLinkVerifier {

    private static final String[] STRICT_PREFIXES = {
            "com/frierenflight/",
            "net/minecraft/",
            "com/mojang/",
            "net/neoforged/",
            "net/minecraftforge/",
            "io/redspace/",
            "software/bernie/",
            "top/theillusivec4/",
            "net/caffeinemc/",
            "org/embeddedt/",
            "org/joml/",
            "org/lwjgl/",
            "org/spongepowered/",
            "java/",
            "javax/"
    };

    private static final Set<String> MIXIN_HOOK_ANNOTATIONS = Set.of(
            "Lorg/spongepowered/asm/mixin/injection/Inject;",
            "Lorg/spongepowered/asm/mixin/injection/Redirect;",
            "Lorg/spongepowered/asm/mixin/injection/ModifyArg;",
            "Lorg/spongepowered/asm/mixin/injection/ModifyArgs;",
            "Lorg/spongepowered/asm/mixin/injection/ModifyVariable;",
            "Lorg/spongepowered/asm/mixin/injection/ModifyConstant;",
            "Lorg/spongepowered/asm/mixin/Overwrite;"
    );

    private static final Set<String> SIG_POLY_OWNERS = Set.of(
            "java/lang/invoke/MethodHandle",
            "java/lang/invoke/VarHandle"
    );

    private static final class ClassInfo {
        final String name;
        String superName;
        final List<String> interfaces = new ArrayList<>();
        final Set<String> methods = new HashSet<>();      // "name" + desc
        final Set<String> methodNames = new HashSet<>();  // "name"
        final Set<String> fields = new HashSet<>();       // "name:" + desc
        final Set<String> fieldNames = new HashSet<>();   // "name"
        boolean fromNamedMcJar;

        ClassInfo(String name) {
            this.name = name;
        }
    }

    private static final class SrgMappings {
        final Map<String, Map<String, String>> namedMethodToSrg = new HashMap<>(); // cls -> (named+desc -> srg)
        final Map<String, Map<String, String>> namedFieldToSrg = new HashMap<>();  // cls -> (named:desc -> srg)
        final Map<String, Map<String, String>> namedFieldNameOnlyToSrg = new HashMap<>(); // cls -> (named -> srg)
    }

    private final Map<String, ClassInfo> index = new HashMap<>();
    private final Set<String> missingJdkLookups = new HashSet<>();
    private final List<String> errors = new ArrayList<>();
    private final Set<String> unindexedExternalOwners = new LinkedHashSet<>();

    private int checkedClasses = 0;
    private int checkedMethodRefs = 0;
    private int checkedFieldRefs = 0;
    private int checkedMixinTargets = 0;
    private int checkedBufferMethods = 0;
    private int checkedServerSafeClasses = 0;

    public static void main(String[] args) throws Exception {
        String target = null;
        String modJar = null;
        String libsDir = null;
        String srgFile = null;
        String mixinConfig = null;
        String refmapFile = null;
        List<Path> extraJars = new ArrayList<>();
        boolean bufferLifecycleOnly = false;
        boolean distLeakOnly = false;

        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--target" -> target = args[++i];
                case "--mod-jar" -> modJar = args[++i];
                case "--libs-dir" -> libsDir = args[++i];
                case "--extra-jar" -> extraJars.add(Path.of(args[++i]));
                case "--srg-mappings" -> srgFile = args[++i];
                case "--mixin-config" -> mixinConfig = args[++i];
                case "--refmap" -> refmapFile = args[++i];
                case "--buffer-lifecycle-only" -> bufferLifecycleOnly = true;
                case "--dist-leak-only" -> distLeakOnly = true;
                default -> throw new IllegalArgumentException("Unknown argument: " + args[i]);
            }
        }

        if (bufferLifecycleOnly) {
            if (modJar == null) {
                System.err.println("Usage: BytecodeLinkVerifier --buffer-lifecycle-only --mod-jar <jar>");
                System.exit(2);
            }
            BytecodeLinkVerifier verifier = new BytecodeLinkVerifier();
            boolean ok = verifier.runBufferLifecycleOnly(Path.of(modJar));
            System.exit(ok ? 0 : 1);
        }

        if (distLeakOnly) {
            if (modJar == null) {
                System.err.println("Usage: BytecodeLinkVerifier --dist-leak-only --mod-jar <jar> [--mixin-config <json>]");
                System.exit(2);
            }
            BytecodeLinkVerifier verifier = new BytecodeLinkVerifier();
            boolean ok = verifier.runDistLeakOnly(Path.of(modJar), mixinConfig);
            System.exit(ok ? 0 : 1);
        }

        if (target == null || modJar == null || libsDir == null) {
            System.err.println("Usage: BytecodeLinkVerifier --target <neoforge|forge> --mod-jar <jar> --libs-dir <dir> [--extra-jar <jar>] [--srg-mappings <tiny>] [--mixin-config <json>] [--refmap <json>]");
            System.exit(2);
        }

        BytecodeLinkVerifier verifier = new BytecodeLinkVerifier();
        boolean ok = verifier.run(target, Path.of(modJar), Path.of(libsDir), extraJars,
                srgFile != null && !srgFile.isEmpty() ? Path.of(srgFile) : null,
                mixinConfig, refmapFile);
        System.exit(ok ? 0 : 1);
    }

    private boolean runDistLeakOnly(Path modJar, String mixinConfig) throws Exception {
        List<ClassNode> modClassNodes = indexJar(modJar, false, true);
        Set<String> clientOnlyMixins = loadClientOnlyMixinNames(modJar, mixinConfig);
        for (ClassNode cn : modClassNodes) {
            checkedClasses++;
            verifyDedicatedServerDistSafety(cn, clientOnlyMixins);
        }
        if (errors.isEmpty()) {
            System.out.printf("OK: Verified dedicated-server dist safety across %d common classes (%d total classes, 0 client leaks)%n",
                    checkedServerSafeClasses, checkedClasses);
            return true;
        }
        System.out.printf("FAIL: %d dedicated-server dist-leak error(s) found across %d common classes:%n",
                errors.size(), checkedServerSafeClasses);
        for (String err : errors) {
            System.out.println("  - " + err);
        }
        return false;
    }

    private boolean runBufferLifecycleOnly(Path modJar) throws Exception {
        List<ClassNode> modClassNodes = indexJar(modJar, false, true);
        for (ClassNode cn : modClassNodes) {
            checkedClasses++;
            for (MethodNode mn : cn.methods) {
                verifyBufferSourceLifecycle(cn, mn);
            }
        }
        if (errors.isEmpty()) {
            System.out.printf("OK: Verified BufferSource lifecycle across %d classes (%d multi-buffer methods, 0 stale VertexConsumer uses)%n",
                    checkedClasses, checkedBufferMethods);
            return true;
        }
        System.out.printf("FAIL: %d BufferSource lifecycle error(s) found across %d classes:%n", errors.size(), checkedClasses);
        for (String err : errors) {
            System.out.println("  - " + err);
        }
        return false;
    }

    private boolean run(String target, Path modJar, Path libsDir, List<Path> extraJars, Path srgPath,
                        String mixinConfig, String refmapFile) throws Exception {
        SrgMappings srg = (srgPath != null) ? loadTinyV2SrgMappings(srgPath) : null;

        // 1. Index dependency JARs (on Forge, keep named MC jar marked so we translate its symbols to SRG)
        List<File> depJars = collectDependencyJars(target, libsDir);
        for (File jar : depJars) {
            boolean isNamedMc = "forge".equals(target) && jar.getName().equals("forge-1.20.1-minecraft-merged.jar");
            indexJar(jar.toPath(), isNamedMc, false);
        }
        for (Path extraJar : extraJars) {
            if (Files.isRegularFile(extraJar)) {
                indexJar(extraJar, false, false);
            }
        }

        // 2. Translate named Forge MC merged jar symbols into true runtime SRG symbols
        if (srg != null) {
            remapNamedMcClassesToSrg(srg);
        }

        // 3. Index mod JAR itself (mod classes are already in target runtime namespace)
        List<ClassNode> modClassNodes = indexJar(modJar, false, true);
        Set<String> clientOnlyMixins = loadClientOnlyMixinNames(modJar, mixinConfig);

        // 4. Verify every instruction, hierarchy edge, dist-safety boundary, and BufferSource lifecycle in every mod class
        for (ClassNode cn : modClassNodes) {
            verifyModClass(cn);
            verifyDedicatedServerDistSafety(cn, clientOnlyMixins);
            for (MethodNode mn : cn.methods) {
                verifyBufferSourceLifecycle(cn, mn);
            }
        }

        // 5. Verify Mixin targets and refmap entries
        if (mixinConfig != null && !mixinConfig.isEmpty()) {
            verifyMixins(modJar, modClassNodes, mixinConfig, refmapFile);
        }

        if (errors.isEmpty()) {
            System.out.printf(
                    "OK: Verified %d classes (%d server-safe), %d method refs, %d field refs, %d mixin targets, %d buffer methods (0 broken links; %d unindexed non-core owners)%n",
                    checkedClasses, checkedServerSafeClasses, checkedMethodRefs, checkedFieldRefs, checkedMixinTargets, checkedBufferMethods, unindexedExternalOwners.size());
            return true;
        }

        System.out.printf("FAIL: %d bytecode/mixin link error(s) found across %d classes:%n", errors.size(), checkedClasses);
        int limit = Math.min(errors.size(), 30);
        for (int i = 0; i < limit; i++) {
            System.out.println("  - " + errors.get(i));
        }
        if (errors.size() > limit) {
            System.out.printf("  ... and %d more error(s).%n", errors.size() - limit);
        }
        return false;
    }

    private static List<File> collectDependencyJars(String target, Path libsDir) {
        File[] raw = libsDir.toFile().listFiles((d, name) -> name.toLowerCase().endsWith(".jar"));
        if (raw == null) return Collections.emptyList();
        List<File> jars = new ArrayList<>(Arrays.asList(raw));
        jars.sort(Comparator.comparingInt((File f) -> {
            String n = f.getName().toLowerCase();
            if ("neoforge".equals(target)) {
                if (n.contains("neoforge-") && n.endsWith("-client.jar")) return 0;
                if (n.contains("neoforge-") && n.endsWith("-universal.jar")) return 1;
                if (n.startsWith("client-")) return 2;
                return 3;
            } else {
                // On Forge, load already-SRG jars first (forge-universal, mods), then named MC jar last
                if (n.equals("forge-1.20.1-minecraft-merged.jar")) return 10;
                if (n.equals("forge-universal.jar")) return 0;
                return 2;
            }
        }).thenComparing(File::getName));
        return jars;
    }

    private List<ClassNode> indexJar(Path jarPath, boolean isNamedMc, boolean collectNodes) throws IOException {
        List<ClassNode> collected = collectNodes ? new ArrayList<>() : Collections.emptyList();
        try (ZipFile zip = new ZipFile(jarPath.toFile())) {
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                String name = entry.getName();
                if (!name.endsWith(".class") || name.startsWith("META-INF/") || name.endsWith("module-info.class")) {
                    continue;
                }
                try (InputStream in = zip.getInputStream(entry)) {
                    byte[] bytes = in.readAllBytes();
                    ClassReader reader = new ClassReader(bytes);
                    ClassNode cn = new ClassNode();
                    int flags = collectNodes ? 0 : (ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
                    reader.accept(cn, flags);
                    if (collectNodes) {
                        collected.add(cn);
                    }
                    registerClassNode(cn, isNamedMc);
                }
            }
        }
        return collected;
    }

    private void registerClassNode(ClassNode cn, boolean isNamedMc) {
        ClassInfo existing = index.get(cn.name);
        if (existing != null) {
            // Merge any additional methods/fields (e.g., Forge patched MC classes in merged jar vs universal)
            // Keep existing SRG declarations if already loaded from a non-named jar unless this is also SRG.
            if (!isNamedMc) {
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
            }
            return;
        }
        ClassInfo info = new ClassInfo(cn.name);
        info.superName = cn.superName;
        if (cn.interfaces != null) {
            info.interfaces.addAll(cn.interfaces);
        }
        info.fromNamedMcJar = isNamedMc;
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
        // Lazy-load JDK standard library classes directly from the running JVM
        try (InputStream in = ClassLoader.getSystemResourceAsStream(internalName + ".class")) {
            if (in == null) {
                missingJdkLookups.add(internalName);
                return null;
            }
            ClassReader reader = new ClassReader(in.readAllBytes());
            ClassNode cn = new ClassNode();
            reader.accept(cn, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            registerClassNode(cn, false);
            return index.get(internalName);
        } catch (IOException ex) {
            missingJdkLookups.add(internalName);
            return null;
        }
    }

    private static SrgMappings loadTinyV2SrgMappings(Path path) throws IOException {
        List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);
        if (lines.isEmpty() || !lines.get(0).startsWith("tiny\t2\t")) {
            throw new IOException("Unsupported Tiny mapping file: " + path);
        }
        String[] header = lines.get(0).split("\t");
        int srgCol = -1;
        int namedCol = -1;
        for (int i = 3; i < header.length; i++) {
            if ("srg".equals(header[i])) srgCol = i - 3;
            if ("named".equals(header[i])) namedCol = i - 3;
        }
        if (srgCol < 0 || namedCol < 0) {
            throw new IOException("Tiny v2 header missing srg/named columns: " + lines.get(0));
        }

        // Pass 1: official internal class name -> named/srg class name
        Map<String, String> officialToNamedClass = new HashMap<>(16384);
        for (int i = 1; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line.startsWith("c\t")) {
                String[] parts = line.split("\t");
                if (parts.length > 1 + namedCol) {
                    String off = parts[1];
                    String named = parts[1 + namedCol];
                    if (named.isEmpty()) named = parts[1 + srgCol];
                    if (named.isEmpty()) named = off;
                    officialToNamedClass.put(off, named);
                }
            }
        }

        // Pass 2: collect named -> srg method & field mappings with descriptors remapped to named/srg
        SrgMappings out = new SrgMappings();
        String currentClass = null;
        for (int i = 1; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line.startsWith("c\t")) {
                String[] parts = line.split("\t");
                if (parts.length > 1 + namedCol) {
                    String named = parts[1 + namedCol];
                    if (named.isEmpty()) named = parts[1 + srgCol];
                    if (named.isEmpty()) named = parts[1];
                    currentClass = named;
                } else {
                    currentClass = null;
                }
            } else if (currentClass != null && line.startsWith("\tm\t")) {
                String[] parts = line.split("\t");
                if (parts.length > 2 + Math.max(srgCol, namedCol)) {
                    String offDesc = parts[2];
                    String srgName = parts[3 + srgCol];
                    String namedName = parts[3 + namedCol];
                    if (!srgName.isEmpty() && !namedName.isEmpty() && !srgName.equals(namedName)) {
                        String namedDesc = remapDescriptor(offDesc, officialToNamedClass);
                        out.namedMethodToSrg
                                .computeIfAbsent(currentClass, k -> new HashMap<>())
                                .put(namedName + namedDesc, srgName);
                    }
                }
            } else if (currentClass != null && line.startsWith("\tf\t")) {
                String[] parts = line.split("\t");
                if (parts.length > 2 + Math.max(srgCol, namedCol)) {
                    String offDesc = parts[2];
                    String srgName = parts[3 + srgCol];
                    String namedName = parts[3 + namedCol];
                    if (!srgName.isEmpty() && !namedName.isEmpty() && !srgName.equals(namedName)) {
                        String namedDesc = remapDescriptor(offDesc, officialToNamedClass);
                        out.namedFieldToSrg
                                .computeIfAbsent(currentClass, k -> new HashMap<>())
                                .put(namedName + ":" + namedDesc, srgName);
                        out.namedFieldNameOnlyToSrg
                                .computeIfAbsent(currentClass, k -> new HashMap<>())
                                .put(namedName, srgName);
                    }
                }
            }
        }
        return out;
    }

    private static String remapDescriptor(String desc, Map<String, String> classMap) {
        StringBuilder sb = new StringBuilder(desc.length());
        int i = 0;
        while (i < desc.length()) {
            char c = desc.charAt(i);
            if (c == 'L') {
                int semi = desc.indexOf(';', i + 1);
                if (semi < 0) {
                    sb.append(desc.substring(i));
                    break;
                }
                String off = desc.substring(i + 1, semi);
                String mapped = classMap.getOrDefault(off, off);
                sb.append('L').append(mapped).append(';');
                i = semi + 1;
            } else {
                sb.append(c);
                i++;
            }
        }
        return sb.toString();
    }

    private void remapNamedMcClassesToSrg(SrgMappings srg) {
        for (ClassInfo ci : new ArrayList<>(index.values())) {
            if (!ci.fromNamedMcJar) continue;

            // Collect all ancestor classes/interfaces so inherited MC overrides resolve their SRG names
            List<String> lineage = collectHierarchy(ci.name);

            Set<String> newMethods = new HashSet<>(ci.methods.size());
            Set<String> newMethodNames = new HashSet<>(ci.methodNames.size());
            for (String mKey : ci.methods) {
                int paren = mKey.indexOf('(');
                String mName = mKey.substring(0, paren);
                String mDesc = mKey.substring(paren);
                String mappedName = findSrgMethodInLineage(lineage, mKey, srg);
                String finalName = (mappedName != null) ? mappedName : mName;
                newMethods.add(finalName + mDesc);
                newMethodNames.add(finalName);
            }
            ci.methods.clear();
            ci.methods.addAll(newMethods);
            ci.methodNames.clear();
            ci.methodNames.addAll(newMethodNames);

            Set<String> newFields = new HashSet<>(ci.fields.size());
            Set<String> newFieldNames = new HashSet<>(ci.fieldNames.size());
            for (String fKey : ci.fields) {
                int colon = fKey.indexOf(':');
                String fName = fKey.substring(0, colon);
                String fDesc = fKey.substring(colon + 1);
                String mappedName = findSrgFieldInLineage(lineage, fKey, fName, srg);
                String finalName = (mappedName != null) ? mappedName : fName;
                newFields.add(finalName + ":" + fDesc);
                newFieldNames.add(finalName);
            }
            ci.fields.clear();
            ci.fields.addAll(newFields);
            ci.fieldNames.clear();
            ci.fieldNames.addAll(newFieldNames);
        }
    }

    private static String findSrgMethodInLineage(List<String> lineage, String namedKey, SrgMappings srg) {
        for (String cls : lineage) {
            Map<String, String> map = srg.namedMethodToSrg.get(cls);
            if (map != null) {
                String hit = map.get(namedKey);
                if (hit != null) return hit;
            }
        }
        return null;
    }

    private static String findSrgFieldInLineage(List<String> lineage, String namedKey, String fName, SrgMappings srg) {
        for (String cls : lineage) {
            Map<String, String> map = srg.namedFieldToSrg.get(cls);
            if (map != null) {
                String hit = map.get(namedKey);
                if (hit != null) return hit;
            }
            Map<String, String> nameOnly = srg.namedFieldNameOnlyToSrg.get(cls);
            if (nameOnly != null) {
                String hit = nameOnly.get(fName);
                if (hit != null) return hit;
            }
        }
        return null;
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

    private static boolean isStrictOwner(String internalName) {
        if (internalName == null) return false;
        if (internalName.startsWith("[")) {
            Type elem = Type.getType(internalName);
            while (elem.getSort() == Type.ARRAY) {
                elem = elem.getElementType();
            }
            if (elem.getSort() != Type.OBJECT) return false;
            internalName = elem.getInternalName();
        }
        for (String prefix : STRICT_PREFIXES) {
            if (internalName.startsWith(prefix)) return true;
        }
        return false;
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

    private void checkClassExists(String refFrom, String internalName) {
        if (internalName == null) return;
        String checkName = internalName;
        if (checkName.startsWith("[")) {
            Type t = Type.getType(checkName);
            while (t.getSort() == Type.ARRAY) {
                t = t.getElementType();
            }
            if (t.getSort() != Type.OBJECT) return;
            checkName = t.getInternalName();
        }
        if (resolveClass(checkName) == null) {
            if (isStrictOwner(checkName)) {
                errors.add(refFrom + " -> missing class " + checkName);
            } else {
                unindexedExternalOwners.add(checkName);
            }
        }
    }

    private void verifyModClass(ClassNode cn) {
        checkedClasses++;
        String clsCtx = cn.name;
        if (cn.superName != null) {
            checkClassExists(clsCtx + " (extends)", cn.superName);
        }
        if (cn.interfaces != null) {
            for (String itf : cn.interfaces) {
                checkClassExists(clsCtx + " (implements)", itf);
            }
        }

        for (MethodNode mn : cn.methods) {
            String mCtx = cn.name + "#" + mn.name + mn.desc;
            for (AbstractInsnNode insn = mn.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (insn instanceof TypeInsnNode tin) {
                    checkClassExists(mCtx, tin.desc);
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
        if (!hasMethod(owner, name, desc)) {
            // If an ancestor outside STRICT_PREFIXES wasn't indexed in libs/, avoid false positive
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
        if (!hasField(owner, name, desc)) {
            if (hasUnindexedNonStrictAncestor(owner)) {
                return;
            }
            errors.add(ctx + " -> unresolved field " + owner + "." + name + ":" + desc);
        }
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
    // Dedicated-Server Dist-Safety Bytecode Verification (Prevents Crash #2)
    // =========================================================================
    private static final String[] CLIENT_ONLY_OWNER_PREFIXES = {
            "net/minecraft/client/",
            "com/mojang/blaze3d/",
            "net/neoforged/neoforge/client/",
            "net/minecraftforge/client/",
            "org/lwjgl/",
            "net/caffeinemc/mods/sodium/",
            "org/embeddedt/embeddium/",
            "net/irisshaders/",
            "net/coderbot/",
            "io/redspace/ironsspellbooks/player/ClientMagicData",
            "com/frierenflight/zoltraakcinematic/client/",
            "com/frierenflight/zoltraakcinematic/forge/client/",
            "com/frierenflight/zoltraakcinematic/compat/sodium/",
            "com/frierenflight/zoltraakcinematic/forge/compat/ZoltraakEmbeddiumConfig"
    };

    private static final Pattern DESC_OR_SIG_CLASS_PATTERN = Pattern.compile("L([A-Za-z0-9_$/]+)[;<]");

    private static Set<String> loadClientOnlyMixinNames(Path modJar, String mixinConfig) throws IOException {
        Set<String> out = new HashSet<>();
        if (mixinConfig == null || mixinConfig.isEmpty()) {
            return out;
        }
        try (ZipFile zip = new ZipFile(modJar.toFile())) {
            ZipEntry entry = zip.getEntry(mixinConfig);
            if (entry == null) {
                return out;
            }
            String cfgText = new String(zip.getInputStream(entry).readAllBytes(), StandardCharsets.UTF_8);
            String pkg = extractJsonString(cfgText, "package").replace('.', '/');
            for (String shortName : extractJsonStringArray(cfgText, "client")) {
                out.add(pkg + "/" + shortName.replace('.', '/'));
            }
        }
        return out;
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

    private static boolean isClientOnlyClass(String internalName, Set<String> clientOnlyMixins) {
        if (internalName == null) return false;
        if (internalName.contains("/client/")
                || internalName.contains("/compat/sodium/")
                || internalName.contains("/compat/embeddium/")
                || internalName.contains("ZoltraakSodiumConfig")
                || internalName.contains("ZoltraakEmbeddiumConfig")
                || isLazyClientBridgeClass(internalName)) {
            return true;
        }
        for (String mixinCls : clientOnlyMixins) {
            if (internalName.equals(mixinCls) || internalName.startsWith(mixinCls + "$")) {
                return true;
            }
        }
        return false;
    }

    private static boolean isForbiddenClientSymbol(String internalName) {
        if (internalName == null) return false;
        String normalized = internalName;
        if (normalized.startsWith("[")) {
            Type t = Type.getType(normalized);
            while (t.getSort() == Type.ARRAY) {
                t = t.getElementType();
            }
            if (t.getSort() != Type.OBJECT) return false;
            normalized = t.getInternalName();
        }
        for (String prefix : CLIENT_ONLY_OWNER_PREFIXES) {
            if (normalized.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Verifies that a server-loadable (common) class contains zero references to client-only classes
     * across its hierarchy, fields, method descriptors (including synthetic lambdas), bytecode instructions,
     * try/catch blocks, and local variables. Prevents NeoForge/Forge RuntimeDistCleaner crashes on
     * DEDICATED_SERVER (e.g. Crash #2: Screen leaked via lambda in @Mod constructor).
     */
    private void verifyDedicatedServerDistSafety(ClassNode cn, Set<String> clientOnlyMixins) {
        if (isClientOnlyClass(cn.name, clientOnlyMixins)) {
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
    // BufferSource / VertexConsumer Stale-Handle Bytecode Lifecycle Verification
    // =========================================================================
    private static final String MULTI_BUFFER_SOURCE = "net/minecraft/client/renderer/MultiBufferSource";
    private static final String BUFFER_SOURCE = "net/minecraft/client/renderer/MultiBufferSource$BufferSource";
    private static final String GET_BUFFER_DESC = "(Lnet/minecraft/client/renderer/RenderType;)Lcom/mojang/blaze3d/vertex/VertexConsumer;";

    private static boolean isGetBufferCall(MethodInsnNode min) {
        if (!GET_BUFFER_DESC.equals(min.desc)) {
            return false;
        }
        if (!MULTI_BUFFER_SOURCE.equals(min.owner) && !BUFFER_SOURCE.equals(min.owner)) {
            return false;
        }
        return "getBuffer".equals(min.name) || "m_6299_".equals(min.name);
    }

    private static boolean isEndBatchCall(MethodInsnNode min) {
        if (BUFFER_SOURCE.equals(min.owner)) {
            return "endBatch".equals(min.name)
                    || "endLastBatch".equals(min.name)
                    || "m_109911_".equals(min.name)
                    || "m_109912_".equals(min.name)
                    || "m_109928_".equals(min.name);
        }
        if ("com/frierenflight/zoltraakcinematic/client/renderer/ZoltraakRenderPass".equals(min.owner)
                && "endBatchWithBloom".equals(min.name)) {
            return true;
        }
        return "com/frierenflight/zoltraakcinematic/client/renderer/ZoltraakRenderTypes".equals(min.owner)
                && "endIrisBatch".equals(min.name);
    }

    private static boolean isMetaInsn(AbstractInsnNode insn) {
        return insn instanceof LabelNode || insn instanceof LineNumberNode || insn instanceof FrameNode;
    }

    private static AbstractInsnNode nextRealInsn(AbstractInsnNode insn) {
        AbstractInsnNode cur = insn != null ? insn.getNext() : null;
        while (cur != null && isMetaInsn(cur)) {
            cur = cur.getNext();
        }
        return cur;
    }

    private static boolean isStoreOpcode(int op) {
        return op == Opcodes.ASTORE || op == Opcodes.ISTORE || op == Opcodes.LSTORE
                || op == Opcodes.FSTORE || op == Opcodes.DSTORE;
    }

    private static boolean isTerminator(AbstractInsnNode insn) {
        int op = insn.getOpcode();
        if (insn instanceof JumpInsnNode || insn instanceof TableSwitchInsnNode || insn instanceof LookupSwitchInsnNode) {
            return true;
        }
        return op == Opcodes.RETURN || op == Opcodes.IRETURN || op == Opcodes.LRETURN
                || op == Opcodes.FRETURN || op == Opcodes.DRETURN || op == Opcodes.ARETURN
                || op == Opcodes.ATHROW;
    }

    private static final class BasicBlock {
        final int id;
        final int startIdx;
        int endIdx; // inclusive
        final List<Integer> succs = new ArrayList<>();
        final List<Integer> preds = new ArrayList<>();

        BasicBlock(int id, int startIdx) {
            this.id = id;
            this.startIdx = startIdx;
            this.endIdx = startIdx;
        }
    }

    /**
     * Forward CFG must-stale dataflow over local variable slots holding {@code VertexConsumer} handles
     * returned by {@code MultiBufferSource.getBuffer(RenderType)}.
     *
     * In Minecraft 1.21.1, requesting a second unfixed RenderType from a {@code BufferSource} flushes and
     * closes the previously active shared {@code BufferBuilder} ({@code building = false}), so any
     * subsequent write to the old {@code VertexConsumer} throws {@code IllegalStateException: Not building!}.
     * On Forge 1.20.1, it silently writes vertices into the wrong format/primitive mode.
     */
    private void verifyBufferSourceLifecycle(ClassNode cn, MethodNode mn) {
        if (mn.instructions == null || mn.instructions.size() == 0) {
            return;
        }
        int getBufferCount = 0;
        int endBatchCount = 0;
        for (AbstractInsnNode insn = mn.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn instanceof MethodInsnNode min) {
                if (isGetBufferCall(min)) getBufferCount++;
                else if (isEndBatchCall(min)) endBatchCount++;
            }
        }
        if (getBufferCount == 0 || (getBufferCount < 2 && endBatchCount == 0)) {
            return;
        }
        checkedBufferMethods++;

        AbstractInsnNode[] insns = mn.instructions.toArray();
        int n = insns.length;
        Map<LabelNode, Integer> labelToInsn = new HashMap<>();
        int[] lineAt = new int[n];
        int curLine = -1;
        for (int i = 0; i < n; i++) {
            if (insns[i] instanceof LabelNode lbl) {
                labelToInsn.put(lbl, i);
            } else if (insns[i] instanceof LineNumberNode lnn) {
                curLine = lnn.line;
            }
            lineAt[i] = curLine;
        }

        // 1. Identify basic block leaders
        boolean[] isLeader = new boolean[n];
        isLeader[0] = true;
        for (int i = 0; i < n; i++) {
            AbstractInsnNode insn = insns[i];
            if (insn instanceof JumpInsnNode jin) {
                Integer tgt = labelToInsn.get(jin.label);
                if (tgt != null) isLeader[tgt] = true;
                if (i + 1 < n) isLeader[i + 1] = true;
            } else if (insn instanceof TableSwitchInsnNode tsin) {
                Integer dflt = labelToInsn.get(tsin.dflt);
                if (dflt != null) isLeader[dflt] = true;
                for (LabelNode l : tsin.labels) {
                    Integer t = labelToInsn.get(l);
                    if (t != null) isLeader[t] = true;
                }
                if (i + 1 < n) isLeader[i + 1] = true;
            } else if (insn instanceof LookupSwitchInsnNode lsin) {
                Integer dflt = labelToInsn.get(lsin.dflt);
                if (dflt != null) isLeader[dflt] = true;
                for (LabelNode l : lsin.labels) {
                    Integer t = labelToInsn.get(l);
                    if (t != null) isLeader[t] = true;
                }
                if (i + 1 < n) isLeader[i + 1] = true;
            } else if (isTerminator(insn) && i + 1 < n) {
                isLeader[i + 1] = true;
            }
        }
        if (mn.tryCatchBlocks != null) {
            for (TryCatchBlockNode tcb : mn.tryCatchBlocks) {
                Integer h = labelToInsn.get(tcb.handler);
                if (h != null) isLeader[h] = true;
            }
        }

        List<BasicBlock> blocks = new ArrayList<>();
        int[] insnToBlock = new int[n];
        for (int i = 0; i < n; i++) {
            if (isLeader[i]) {
                if (!blocks.isEmpty()) {
                    blocks.get(blocks.size() - 1).endIdx = i - 1;
                }
                blocks.add(new BasicBlock(blocks.size(), i));
            }
            insnToBlock[i] = blocks.size() - 1;
        }
        if (!blocks.isEmpty()) {
            blocks.get(blocks.size() - 1).endIdx = n - 1;
        }

        // 2. Wire CFG edges
        for (BasicBlock b : blocks) {
            AbstractInsnNode last = insns[b.endIdx];
            int op = last.getOpcode();
            if (last instanceof JumpInsnNode jin) {
                Integer tgt = labelToInsn.get(jin.label);
                if (tgt != null) addCfgEdge(blocks, b.id, insnToBlock[tgt]);
                if (op != Opcodes.GOTO && b.id + 1 < blocks.size()) {
                    addCfgEdge(blocks, b.id, b.id + 1);
                }
            } else if (last instanceof TableSwitchInsnNode tsin) {
                Integer dflt = labelToInsn.get(tsin.dflt);
                if (dflt != null) addCfgEdge(blocks, b.id, insnToBlock[dflt]);
                for (LabelNode l : tsin.labels) {
                    Integer t = labelToInsn.get(l);
                    if (t != null) addCfgEdge(blocks, b.id, insnToBlock[t]);
                }
            } else if (last instanceof LookupSwitchInsnNode lsin) {
                Integer dflt = labelToInsn.get(lsin.dflt);
                if (dflt != null) addCfgEdge(blocks, b.id, insnToBlock[dflt]);
                for (LabelNode l : lsin.labels) {
                    Integer t = labelToInsn.get(l);
                    if (t != null) addCfgEdge(blocks, b.id, insnToBlock[t]);
                }
            } else if (!isTerminator(last) && b.id + 1 < blocks.size()) {
                addCfgEdge(blocks, b.id, b.id + 1);
            }
        }
        if (mn.tryCatchBlocks != null) {
            for (TryCatchBlockNode tcb : mn.tryCatchBlocks) {
                Integer s = labelToInsn.get(tcb.start);
                Integer e = labelToInsn.get(tcb.end);
                Integer h = labelToInsn.get(tcb.handler);
                if (s == null || e == null || h == null) continue;
                int hBlock = insnToBlock[h];
                int startB = insnToBlock[s];
                int endB = insnToBlock[Math.max(s, Math.min(n - 1, e - 1))];
                for (int bid = startB; bid <= endB; bid++) {
                    addCfgEdge(blocks, bid, hBlock);
                }
            }
        }

        // 3. Find reachable blocks from entry block 0
        int bCount = blocks.size();
        boolean[] reachable = new boolean[bCount];
        Deque<Integer> work = new ArrayDeque<>();
        reachable[0] = true;
        work.add(0);
        while (!work.isEmpty()) {
            int cur = work.poll();
            for (int succ : blocks.get(cur).succs) {
                if (!reachable[succ]) {
                    reachable[succ] = true;
                    work.add(succ);
                }
            }
        }

        // 4. Forward dataflow:
        //    liveVc  = may-hold a VertexConsumer acquired from getBuffer (union at merges)
        //    staleVc = must-have-been-invalidated by a later getBuffer/endBatch (intersection at merges)
        List<Set<Integer>> inLive = new ArrayList<>(bCount);
        List<Set<Integer>> outLive = new ArrayList<>(bCount);
        List<Set<Integer>> inStale = new ArrayList<>(bCount);
        List<Set<Integer>> outStale = new ArrayList<>(bCount);
        boolean[] hasOut = new boolean[bCount];
        for (int i = 0; i < bCount; i++) {
            inLive.add(new HashSet<>());
            outLive.add(new HashSet<>());
            inStale.add(new HashSet<>());
            outStale.add(new HashSet<>());
        }

        boolean changed = true;
        int iterations = 0;
        while (changed && iterations++ < 256) {
            changed = false;
            for (int bid = 0; bid < bCount; bid++) {
                if (!reachable[bid]) continue;
                BasicBlock b = blocks.get(bid);

                Set<Integer> nextInLive = new HashSet<>();
                Set<Integer> nextInStale = null;
                if (bid == 0) {
                    nextInStale = new HashSet<>();
                } else {
                    for (int p : b.preds) {
                        if (!reachable[p] || !hasOut[p]) continue;
                        nextInLive.addAll(outLive.get(p));
                        if (nextInStale == null) {
                            nextInStale = new HashSet<>(outStale.get(p));
                        } else {
                            nextInStale.retainAll(outStale.get(p));
                        }
                    }
                    if (nextInStale == null) {
                        nextInStale = new HashSet<>();
                    }
                }

                Set<Integer> curLive = new HashSet<>(nextInLive);
                Set<Integer> curStale = new HashSet<>(nextInStale);
                stepBlockBufferState(insns, b, curLive, curStale, null, null, null);

                if (!hasOut[bid]
                        || !nextInLive.equals(inLive.get(bid))
                        || !nextInStale.equals(inStale.get(bid))
                        || !curLive.equals(outLive.get(bid))
                        || !curStale.equals(outStale.get(bid))) {
                    inLive.set(bid, nextInLive);
                    inStale.set(bid, nextInStale);
                    outLive.set(bid, curLive);
                    outStale.set(bid, curStale);
                    hasOut[bid] = true;
                    changed = true;
                }
            }
        }

        // 5. Propagate loop-carried staleness (for any back-edge p -> h where a slot is unconditionally
        //    stale at the end of the loop body and already live at loop header h) forward into the loop body.
        List<Set<Integer>> loopSeeds = new ArrayList<>(bCount);
        boolean anyLoopSeed = false;
        for (int bid = 0; bid < bCount; bid++) {
            Set<Integer> seed = new HashSet<>();
            if (reachable[bid]) {
                for (int p : blocks.get(bid).preds) {
                    if (p >= bid && reachable[p]) {
                        for (int slot : outStale.get(p)) {
                            if (inLive.get(bid).contains(slot)) {
                                seed.add(slot);
                                anyLoopSeed = true;
                            }
                        }
                    }
                }
            }
            loopSeeds.add(seed);
        }

        List<Set<Integer>> checkInStale = inStale;
        if (anyLoopSeed) {
            List<Set<Integer>> lIn = new ArrayList<>(bCount);
            List<Set<Integer>> lOut = new ArrayList<>(bCount);
            boolean[] lHasOut = new boolean[bCount];
            for (int i = 0; i < bCount; i++) {
                lIn.add(new HashSet<>(inStale.get(i)));
                lOut.add(new HashSet<>(outStale.get(i)));
            }
            boolean lChanged = true;
            int lIter = 0;
            while (lChanged && lIter++ < 256) {
                lChanged = false;
                for (int bid = 0; bid < bCount; bid++) {
                    if (!reachable[bid]) continue;
                    BasicBlock b = blocks.get(bid);
                    Set<Integer> nextIn = null;
                    if (bid == 0) {
                        nextIn = new HashSet<>(loopSeeds.get(0));
                    } else {
                        for (int p : b.preds) {
                            if (!reachable[p] || !lHasOut[p]) continue;
                            if (nextIn == null) {
                                nextIn = new HashSet<>(lOut.get(p));
                            } else {
                                nextIn.retainAll(lOut.get(p));
                            }
                        }
                        if (nextIn == null) {
                            nextIn = new HashSet<>();
                        }
                        nextIn.addAll(inStale.get(bid));
                        nextIn.addAll(loopSeeds.get(bid));
                    }
                    Set<Integer> curLive = new HashSet<>(inLive.get(bid));
                    Set<Integer> curStale = new HashSet<>(nextIn);
                    stepBlockBufferState(insns, b, curLive, curStale, null, null, null);
                    if (!lHasOut[bid] || !nextIn.equals(lIn.get(bid)) || !curStale.equals(lOut.get(bid))) {
                        lIn.set(bid, nextIn);
                        lOut.set(bid, curStale);
                        lHasOut[bid] = true;
                        lChanged = true;
                    }
                }
            }
            checkInStale = lIn;
        }

        // 6. Final reporting pass on converged states
        Set<String> reportedSites = new LinkedHashSet<>();
        for (int bid = 0; bid < bCount; bid++) {
            if (!reachable[bid]) continue;
            BasicBlock b = blocks.get(bid);
            Set<Integer> curLive = new HashSet<>(inLive.get(bid));
            Set<Integer> curStale = new HashSet<>(checkInStale.get(bid));
            stepBlockBufferState(insns, b, curLive, curStale, cn.name + "#" + mn.name, lineAt, reportedSites);
        }
        errors.addAll(reportedSites);
    }

    private static void addCfgEdge(List<BasicBlock> blocks, int from, int to) {
        BasicBlock bf = blocks.get(from);
        if (!bf.succs.contains(to)) {
            bf.succs.add(to);
            blocks.get(to).preds.add(from);
        }
    }

    private static void stepBlockBufferState(
            AbstractInsnNode[] insns,
            BasicBlock b,
            Set<Integer> liveVc,
            Set<Integer> staleVc,
            String methodCtx,
            int[] lineAt,
            Set<String> reportedSites
    ) {
        int i = b.startIdx;
        int firstRealIdx = nextRealIndex(insns, b.startIdx - 1, b.endIdx);
        while (i <= b.endIdx) {
            AbstractInsnNode insn = insns[i];
            if (isMetaInsn(insn)) {
                i++;
                continue;
            }

            if (insn instanceof MethodInsnNode min) {
                if (isGetBufferCall(min)) {
                    // Check if the returned VertexConsumer is immediately stored into a local slot
                    // (either directly inside this block or right at the join target of a ternary GOTO)
                    int destSlot = resolveImmediateStoreSlot(insns, i, b.endIdx);
                    staleVc.addAll(liveVc);
                    if (destSlot >= 0) {
                        liveVc.add(destSlot);
                        staleVc.remove(destSlot);
                        // Skip the immediate ASTORE inside this block so it doesn't get treated as a generic clobber
                        int nextIdx = nextRealIndex(insns, i, b.endIdx);
                        if (nextIdx >= 0 && insns[nextIdx] instanceof VarInsnNode vin
                                && vin.getOpcode() == Opcodes.ASTORE && vin.var == destSlot) {
                            i = nextIdx + 1;
                            continue;
                        }
                    }
                    i++;
                    continue;
                }
                if (isEndBatchCall(min)) {
                    staleVc.addAll(liveVc);
                    i++;
                    continue;
                }
            }

            if (insn instanceof VarInsnNode vin) {
                int op = vin.getOpcode();
                if (op == Opcodes.ALOAD) {
                    int slot = vin.var;
                    AbstractInsnNode next = nextRealInsn(insn);
                    if (next instanceof JumpInsnNode jin
                            && (jin.getOpcode() == Opcodes.IFNULL || jin.getOpcode() == Opcodes.IFNONNULL)) {
                        // Pure null-check (e.g. if (vc == null)) does not emit vertices
                        i++;
                        continue;
                    }
                    int copyDest = resolveImmediateStoreSlot(insns, i, b.endIdx);
                    if (copyDest >= 0) {
                        // Local-to-local copy (direct or ternary branch -> join ASTORE): propagate live/stale tracking
                        if (liveVc.contains(slot)) {
                            liveVc.add(copyDest);
                            if (staleVc.contains(slot)) {
                                staleVc.add(copyDest);
                            } else {
                                staleVc.remove(copyDest);
                            }
                        } else {
                            liveVc.remove(copyDest);
                            staleVc.remove(copyDest);
                        }
                        int nextIdx = nextRealIndex(insns, i, b.endIdx);
                        if (nextIdx >= 0 && insns[nextIdx] instanceof VarInsnNode dst
                                && dst.getOpcode() == Opcodes.ASTORE && dst.var == copyDest) {
                            i = nextIdx + 1;
                            continue;
                        }
                        i++;
                        continue;
                    }
                    if (reportedSites != null && staleVc.contains(slot)) {
                        int line = (lineAt != null && i < lineAt.length) ? lineAt[i] : -1;
                        String loc = line > 0 ? (methodCtx + ":" + line) : methodCtx;
                        reportedSites.add(loc + " -> stale VertexConsumer local slot #" + slot
                                + " used after another getBuffer() or endBatch() closed the shared BufferBuilder");
                    }
                } else if (isStoreOpcode(op)) {
                    // If the very first real instruction of a join block is ASTORE into a slot already populated
                    // across the incoming ternary stack edge, preserve its live/stale state.
                    if (i == firstRealIdx && op == Opcodes.ASTORE && liveVc.contains(vin.var)) {
                        i++;
                        continue;
                    }
                    // Non-getBuffer assignment (or javac slot reuse by another variable): slot no longer holds a stale VertexConsumer
                    liveVc.remove(vin.var);
                    staleVc.remove(vin.var);
                }
            }
            i++;
        }
    }

    private static int nextRealIndex(AbstractInsnNode[] insns, int fromExclusive, int maxInclusive) {
        for (int idx = fromExclusive + 1; idx <= maxInclusive; idx++) {
            if (!isMetaInsn(insns[idx])) {
                return idx;
            }
        }
        return -1;
    }

    private static int resolveImmediateStoreSlot(AbstractInsnNode[] insns, int callIdx, int blockEnd) {
        int nextIdx = nextRealIndex(insns, callIdx, blockEnd);
        if (nextIdx >= 0) {
            AbstractInsnNode next = insns[nextIdx];
            if (next instanceof VarInsnNode vin && vin.getOpcode() == Opcodes.ASTORE) {
                return vin.var;
            }
            if (next instanceof JumpInsnNode jin && jin.getOpcode() == Opcodes.GOTO) {
                AbstractInsnNode tgt = nextRealInsn(jin.label);
                if (tgt instanceof VarInsnNode vin && vin.getOpcode() == Opcodes.ASTORE) {
                    return vin.var;
                }
            }
        } else if (callIdx + 1 < insns.length) {
            // Fallthrough across block boundary directly into ASTORE (e.g. end of ternary false branch)
            AbstractInsnNode fall = nextRealInsn(insns[callIdx]);
            if (fall instanceof VarInsnNode vin && vin.getOpcode() == Opcodes.ASTORE) {
                return vin.var;
            }
        }
        return -1;
    }

    // =========================================================================
    // Mixin & Refmap Target Verification
    // =========================================================================
    private void verifyMixins(Path modJar, List<ClassNode> modClasses, String mixinConfig, String refmapFile) throws IOException {
        Map<String, ClassNode> byName = new HashMap<>();
        for (ClassNode cn : modClasses) {
            byName.put(cn.name, cn);
        }

        String cfgText;
        String refmapText = null;
        try (ZipFile zip = new ZipFile(modJar.toFile())) {
            ZipEntry cfgEntry = zip.getEntry(mixinConfig);
            if (cfgEntry == null) {
                errors.add("Mixin config missing from JAR: " + mixinConfig);
                return;
            }
            cfgText = new String(zip.getInputStream(cfgEntry).readAllBytes(), StandardCharsets.UTF_8);

            if (refmapFile != null && !refmapFile.isEmpty()) {
                ZipEntry refEntry = zip.getEntry(refmapFile);
                if (refEntry == null) {
                    errors.add("Forge mixin refmap missing from JAR: " + refmapFile);
                    return;
                }
                refmapText = new String(zip.getInputStream(refEntry).readAllBytes(), StandardCharsets.UTF_8);
            }
        }

        String pkg = extractJsonString(cfgText, "package").replace('.', '/');
        List<String> mixinEntries = new ArrayList<>();
        mixinEntries.addAll(extractJsonStringArray(cfgText, "mixins"));
        mixinEntries.addAll(extractJsonStringArray(cfgText, "client"));
        mixinEntries.addAll(extractJsonStringArray(cfgText, "server"));

        Map<String, Map<String, String>> topRefmap = refmapText != null ? parseRefmapSection(refmapText, "mappings") : null;
        Map<String, Map<String, String>> seargeRefmap = refmapText != null ? parseRefmapSection(refmapText, "searge") : null;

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
                List<AnnotationNode> anns = allAnnotations(mn.visibleAnnotations, mn.invisibleAnnotations);
                for (AnnotationNode an : anns) {
                    if (MIXIN_HOOK_ANNOTATIONS.contains(an.desc)) {
                        List<String> methodSpecs = extractAnnotationStringList(an, "method");
                        for (String spec : methodSpecs) {
                            checkedMixinTargets++;
                            verifyMixinMethodTarget(mixinInternal, mn.name, targetClasses, spec, topRefmap, seargeRefmap);
                        }
                    } else if ("Lorg/spongepowered/asm/mixin/Shadow;".equals(an.desc)) {
                        checkedMixinTargets++;
                        verifyMixinMethodTarget(mixinInternal, mn.name, targetClasses, mn.name + mn.desc, topRefmap, seargeRefmap);
                    }
                }
            }

            for (FieldNode fn : mixinCn.fields) {
                List<AnnotationNode> anns = allAnnotations(fn.visibleAnnotations, fn.invisibleAnnotations);
                for (AnnotationNode an : anns) {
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
                            errors.add("Mixin " + mixinInternal + " @Shadow field not found on targets " + targetClasses + ": " + fn.name);
                        }
                    }
                }
            }
        }
    }

    private void verifyMixinMethodTarget(String mixinInternal, String handlerName, List<String> targetClasses,
                                         String spec, Map<String, Map<String, String>> topRefmap,
                                         Map<String, Map<String, String>> seargeRefmap) {
        if (topRefmap != null) {
            Map<String, String> topMap = topRefmap.getOrDefault(mixinInternal, Collections.emptyMap());
            Map<String, String> srgMap = seargeRefmap.getOrDefault(mixinInternal, Collections.emptyMap());
            String mappedTop = topMap.get(spec);
            String mappedSrg = srgMap.get(spec);
            if (mappedTop == null || mappedSrg == null || !mappedTop.equals(mappedSrg)) {
                errors.add("Mixin " + mixinInternal + "#" + handlerName + " target '" + spec
                        + "' missing or mismatched in refmap (mappings=" + mappedTop + ", searge=" + mappedSrg + ")");
                return;
            }
            verifyResolvedMethodSpec(mixinInternal + "#" + handlerName + " (refmap)", targetClasses, mappedSrg);
        } else {
            verifyResolvedMethodSpec(mixinInternal + "#" + handlerName, targetClasses, spec);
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
            errors.add(ctx + " -> target owner class does not exist: " + ownerOverride);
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

    private static Map<String, Map<String, String>> parseRefmapSection(String json, String sectionKey) {
        Map<String, Map<String, String>> out = new LinkedHashMap<>();
        int idx = json.indexOf("\"" + sectionKey + "\"");
        if (idx < 0) return out;
        int braceStart = json.indexOf('{', idx);
        if (braceStart < 0) return out;
        String sectionBody = extractBalancedBraces(json, braceStart);
        if (sectionBody == null) return out;

        int pos = 1;
        while (pos < sectionBody.length()) {
            int q1 = sectionBody.indexOf('"', pos);
            if (q1 < 0) break;
            int q2 = sectionBody.indexOf('"', q1 + 1);
            if (q2 < 0) break;
            String clsKey = sectionBody.substring(q1 + 1, q2);
            int objStart = sectionBody.indexOf('{', q2 + 1);
            if (objStart < 0) break;
            String objBody = extractBalancedBraces(sectionBody, objStart);
            if (objBody == null) break;

            Map<String, String> entries = new LinkedHashMap<>();
            Matcher kv = Pattern.compile("\"([^\"]+)\"\\s*:\\s*\"([^\"]+)\"").matcher(objBody);
            while (kv.find()) {
                entries.put(kv.group(1), kv.group(2));
            }
            out.put(clsKey, entries);
            pos = objStart + objBody.length();
        }
        return out;
    }

    private static String extractBalancedBraces(String s, int openIdx) {
        int depth = 0;
        boolean inStr = false;
        for (int i = openIdx; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"' && (i == 0 || s.charAt(i - 1) != '\\')) {
                inStr = !inStr;
            } else if (!inStr) {
                if (c == '{') depth++;
                else if (c == '}') {
                    depth--;
                    if (depth == 0) {
                        return s.substring(openIdx, i + 1);
                    }
                }
            }
        }
        return null;
    }
}
