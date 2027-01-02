// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.logic.geo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Immutable parsed Bedrock Geometry Model (format_version 1.12.0) with validated parent-child
 * hierarchy and guaranteed parent-before-child topological evaluation order.
 * Zero third-party, Minecraft, or LWJGL dependencies.
 */
public final class BedrockGeoModel {

    private final String formatVersion;
    private final String identifier;
    private final int textureWidth;
    private final int textureHeight;
    private final float visibleBoundsWidth;
    private final float visibleBoundsHeight;
    private final float visibleBoundsOffsetX;
    private final float visibleBoundsOffsetY;
    private final float visibleBoundsOffsetZ;
    private final List<BedrockBone> bones;
    private final Map<String, BedrockBone> bonesByName;
    private final Map<String, List<BedrockBone>> childrenByParent;
    private final List<BedrockBone> rootBones;
    private final List<String> topologicalOrder;
    private final int totalCubeCount;

    public BedrockGeoModel(
            String formatVersion,
            String identifier,
            int textureWidth,
            int textureHeight,
            float visibleBoundsWidth,
            float visibleBoundsHeight,
            float visibleBoundsOffsetX,
            float visibleBoundsOffsetY,
            float visibleBoundsOffsetZ,
            List<BedrockBone> bones
    ) {
        this.formatVersion = formatVersion;
        this.identifier = identifier;
        this.textureWidth = textureWidth;
        this.textureHeight = textureHeight;
        this.visibleBoundsWidth = visibleBoundsWidth;
        this.visibleBoundsHeight = visibleBoundsHeight;
        this.visibleBoundsOffsetX = visibleBoundsOffsetX;
        this.visibleBoundsOffsetY = visibleBoundsOffsetY;
        this.visibleBoundsOffsetZ = visibleBoundsOffsetZ;
        this.bones = List.copyOf(bones);

        Map<String, BedrockBone> byName = new LinkedHashMap<>();
        int cubes = 0;
        for (BedrockBone bone : this.bones) {
            if (byName.put(bone.name(), bone) != null) {
                throw new IllegalArgumentException("Duplicate bone name in Bedrock geo model: " + bone.name());
            }
            cubes += bone.cubeCount();
        }
        this.bonesByName = Collections.unmodifiableMap(byName);
        this.totalCubeCount = cubes;

        Map<String, List<BedrockBone>> children = new HashMap<>();
        List<BedrockBone> roots = new ArrayList<>();
        for (BedrockBone bone : this.bones) {
            if (bone.isRoot()) {
                roots.add(bone);
            } else {
                if (!byName.containsKey(bone.parentName())) {
                    throw new IllegalArgumentException(
                            "Bone '" + bone.name() + "' references unknown parent '" + bone.parentName() + "'");
                }
                children.computeIfAbsent(bone.parentName(), k -> new ArrayList<>()).add(bone);
            }
        }

        Map<String, List<BedrockBone>> immutableChildren = new HashMap<>();
        for (Map.Entry<String, List<BedrockBone>> entry : children.entrySet()) {
            immutableChildren.put(entry.getKey(), List.copyOf(entry.getValue()));
        }
        this.childrenByParent = Collections.unmodifiableMap(immutableChildren);
        this.rootBones = List.copyOf(roots);
        this.topologicalOrder = computeTopologicalOrder(this.bones, byName);
    }

    private static List<String> computeTopologicalOrder(List<BedrockBone> bones, Map<String, BedrockBone> byName) {
        List<String> order = new ArrayList<>(bones.size());
        Set<String> visited = new HashSet<>();
        Set<String> visiting = new HashSet<>();
        for (BedrockBone bone : bones) {
            visitTopo(bone, byName, visited, visiting, order);
        }
        return List.copyOf(order);
    }

    private static void visitTopo(
            BedrockBone bone,
            Map<String, BedrockBone> byName,
            Set<String> visited,
            Set<String> visiting,
            List<String> order
    ) {
        String name = bone.name();
        if (visited.contains(name)) {
            return;
        }
        if (!visiting.add(name)) {
            throw new IllegalArgumentException("Cyclic bone parent hierarchy detected involving '" + name + "'");
        }
        if (!bone.isRoot()) {
            visitTopo(byName.get(bone.parentName()), byName, visited, visiting, order);
        }
        visiting.remove(name);
        visited.add(name);
        order.add(name);
    }

    public String formatVersion() {
        return formatVersion;
    }

    public String identifier() {
        return identifier;
    }

    public int textureWidth() {
        return textureWidth;
    }

    public int textureHeight() {
        return textureHeight;
    }

    public float visibleBoundsWidth() {
        return visibleBoundsWidth;
    }

    public float visibleBoundsHeight() {
        return visibleBoundsHeight;
    }

    public float visibleBoundsOffsetX() {
        return visibleBoundsOffsetX;
    }

    public float visibleBoundsOffsetY() {
        return visibleBoundsOffsetY;
    }

    public float visibleBoundsOffsetZ() {
        return visibleBoundsOffsetZ;
    }

    public List<BedrockBone> bones() {
        return bones;
    }

    public int boneCount() {
        return bones.size();
    }

    public int totalCubeCount() {
        return totalCubeCount;
    }

    public BedrockBone bone(String name) {
        return bonesByName.get(name);
    }

    public boolean hasBone(String name) {
        return bonesByName.containsKey(name);
    }

    public List<BedrockBone> rootBones() {
        return rootBones;
    }

    public List<BedrockBone> childrenOf(String boneName) {
        return childrenByParent.getOrDefault(boneName, List.of());
    }

    /** Returns bone names in guaranteed parent-before-child topological evaluation order. */
    public List<String> topologicalOrder() {
        return topologicalOrder;
    }

    /** Returns {@code true} if {@code ancestorName} is an ancestor of {@code descendantName} in the bone tree. */
    public boolean isAncestorOf(String ancestorName, String descendantName) {
        if (ancestorName == null || descendantName == null) {
            return false;
        }
        BedrockBone cur = bonesByName.get(descendantName);
        while (cur != null && !cur.isRoot()) {
            if (ancestorName.equals(cur.parentName())) {
                return true;
            }
            cur = bonesByName.get(cur.parentName());
        }
        return false;
    }

    /** Returns {@code true} if every cube in every bone fits strictly inside {@code [0..textureWidth] x [0..textureHeight]}. */
    public boolean allCubesFitTextureBounds() {
        for (BedrockBone bone : bones) {
            for (BedrockCube cube : bone.cubes()) {
                if (!cube.fitsTextureBounds(textureWidth, textureHeight)) {
                    return false;
                }
            }
        }
        return true;
    }
}
