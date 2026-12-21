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
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;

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

    public static void main(String[] args) throws Exception {
        String target = null;
        String modJar = null;
        String libsDir = null;
        String srgFile = null;
        String mixinConfig = null;
        String refmapFile = null;

        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--target" -> target = args[++i];
                case "--mod-jar" -> modJar = args[++i];
                case "--libs-dir" -> libsDir = args[++i];
                case "--srg-mappings" -> srgFile = args[++i];
                case "--mixin-config" -> mixinConfig = args[++i];
                case "--refmap" -> refmapFile = args[++i];
                default -> throw new IllegalArgumentException("Unknown argument: " + args[i]);
            }
        }

        if (target == null || modJar == null || libsDir == null) {
            System.err.println("Usage: BytecodeLinkVerifier --target <neoforge|forge> --mod-jar <jar> --libs-dir <dir> [--srg-mappings <tiny>] [--mixin-config <json>] [--refmap <json>]");
            System.exit(2);
        }

        BytecodeLinkVerifier verifier = new BytecodeLinkVerifier();
        boolean ok = verifier.run(target, Path.of(modJar), Path.of(libsDir),
                srgFile != null && !srgFile.isEmpty() ? Path.of(srgFile) : null,
                mixinConfig, refmapFile);
        System.exit(ok ? 0 : 1);
    }

    private boolean run(String target, Path modJar, Path libsDir, Path srgPath,
                        String mixinConfig, String refmapFile) throws Exception {
        SrgMappings srg = (srgPath != null) ? loadTinyV2SrgMappings(srgPath) : null;

        // 1. Index dependency JARs (on Forge, keep named MC jar marked so we translate its symbols to SRG)
        List<File> depJars = collectDependencyJars(target, libsDir);
        for (File jar : depJars) {
            boolean isNamedMc = "forge".equals(target) && jar.getName().equals("forge-1.20.1-minecraft-merged.jar");
            indexJar(jar.toPath(), isNamedMc, false);
        }

        // 2. Translate named Forge MC merged jar symbols into true runtime SRG symbols
        if (srg != null) {
            remapNamedMcClassesToSrg(srg);
        }

        // 3. Index mod JAR itself (mod classes are already in target runtime namespace)
        List<ClassNode> modClassNodes = indexJar(modJar, false, true);

        // 4. Verify every instruction and hierarchy edge in every mod class
        for (ClassNode cn : modClassNodes) {
            verifyModClass(cn);
        }

        // 5. Verify Mixin targets and refmap entries
        if (mixinConfig != null && !mixinConfig.isEmpty()) {
            verifyMixins(modJar, modClassNodes, mixinConfig, refmapFile);
        }

        if (errors.isEmpty()) {
            System.out.printf(
                    "OK: Verified %d classes, %d method refs, %d field refs, %d mixin targets (0 broken links; %d unindexed non-core owners)%n",
                    checkedClasses, checkedMethodRefs, checkedFieldRefs, checkedMixinTargets, unindexedExternalOwners.size());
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
