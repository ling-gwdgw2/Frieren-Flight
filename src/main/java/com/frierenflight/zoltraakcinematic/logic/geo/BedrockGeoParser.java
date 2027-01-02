// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.logic.geo;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Clean-room zero-dependency parser for Bedrock {@code .geo.json} geometry assets
 * (format_version 1.12.0). Built-in zero-dependency geometry loader for MC 26.4 Vulkan.
 */
public final class BedrockGeoParser {

    private BedrockGeoParser() {}

    public static BedrockGeoModel parse(Path path) throws IOException {
        return parse(Files.readString(path, StandardCharsets.UTF_8));
    }

    public static BedrockGeoModel parse(InputStream stream) throws IOException {
        return parse(new String(stream.readAllBytes(), StandardCharsets.UTF_8));
    }

    public static BedrockGeoModel parse(String json) {
        Map<String, Object> root = MiniJson.asObject(MiniJson.parse(json), "geo root");
        String formatVersion = root.containsKey("format_version")
                ? MiniJson.asString(root.get("format_version"), "format_version")
                : "1.12.0";

        List<Object> geometries = MiniJson.asArray(root.get("minecraft:geometry"), "minecraft:geometry");
        if (geometries.isEmpty()) {
            throw new IllegalArgumentException("minecraft:geometry array must not be empty");
        }
        Map<String, Object> geo = MiniJson.asObject(geometries.get(0), "minecraft:geometry[0]");
        Map<String, Object> desc = MiniJson.asObject(geo.get("description"), "description");

        String identifier = MiniJson.asString(desc.get("identifier"), "description.identifier");
        int texW = MiniJson.asInt(desc.get("texture_width"), "description.texture_width");
        int texH = MiniJson.asInt(desc.get("texture_height"), "description.texture_height");
        float visW = desc.containsKey("visible_bounds_width")
                ? MiniJson.asFloat(desc.get("visible_bounds_width"), "description.visible_bounds_width") : 1.0f;
        float visH = desc.containsKey("visible_bounds_height")
                ? MiniJson.asFloat(desc.get("visible_bounds_height"), "description.visible_bounds_height") : 1.0f;
        float[] visOff = desc.containsKey("visible_bounds_offset")
                ? MiniJson.asFloat3(desc.get("visible_bounds_offset"), "description.visible_bounds_offset")
                : new float[]{0.0f, 0.0f, 0.0f};

        List<Object> rawBones = MiniJson.asArray(geo.get("bones"), "bones");
        List<BedrockBone> bones = new ArrayList<>(rawBones.size());
        for (int i = 0; i < rawBones.size(); i++) {
            Map<String, Object> bObj = MiniJson.asObject(rawBones.get(i), "bones[" + i + "]");
            String name = MiniJson.asString(bObj.get("name"), "bones[" + i + "].name");
            String parent = bObj.containsKey("parent") && bObj.get("parent") != null
                    ? MiniJson.asString(bObj.get("parent"), name + ".parent") : null;
            float[] pivot = bObj.containsKey("pivot")
                    ? MiniJson.asFloat3(bObj.get("pivot"), name + ".pivot")
                    : new float[]{0.0f, 0.0f, 0.0f};
            float[] rot = bObj.containsKey("rotation")
                    ? MiniJson.asFloat3(bObj.get("rotation"), name + ".rotation")
                    : new float[]{0.0f, 0.0f, 0.0f};

            List<BedrockCube> cubes = new ArrayList<>();
            if (bObj.containsKey("cubes") && bObj.get("cubes") != null) {
                List<Object> rawCubes = MiniJson.asArray(bObj.get("cubes"), name + ".cubes");
                for (int c = 0; c < rawCubes.size(); c++) {
                    String ctx = name + ".cubes[" + c + "]";
                    Map<String, Object> cObj = MiniJson.asObject(rawCubes.get(c), ctx);
                    float[] origin = MiniJson.asFloat3(cObj.get("origin"), ctx + ".origin");
                    float[] size = MiniJson.asFloat3(cObj.get("size"), ctx + ".size");
                    float[] uv = MiniJson.asFloat2(cObj.get("uv"), ctx + ".uv");
                    float inflate = cObj.containsKey("inflate") && cObj.get("inflate") != null
                            ? MiniJson.asFloat(cObj.get("inflate"), ctx + ".inflate") : 0.0f;
                    boolean hasCubePivot = cObj.containsKey("pivot") && cObj.get("pivot") != null;
                    float[] cPivot = hasCubePivot
                            ? MiniJson.asFloat3(cObj.get("pivot"), ctx + ".pivot")
                            : pivot;
                    float[] cRot = cObj.containsKey("rotation") && cObj.get("rotation") != null
                            ? MiniJson.asFloat3(cObj.get("rotation"), ctx + ".rotation")
                            : new float[]{0.0f, 0.0f, 0.0f};

                    cubes.add(new BedrockCube(
                            origin[0], origin[1], origin[2],
                            size[0], size[1], size[2],
                            uv[0], uv[1], inflate,
                            hasCubePivot, cPivot[0], cPivot[1], cPivot[2],
                            cRot[0], cRot[1], cRot[2]
                    ));
                }
            }
            bones.add(new BedrockBone(
                    name, parent,
                    pivot[0], pivot[1], pivot[2],
                    rot[0], rot[1], rot[2],
                    cubes
            ));
        }

        return new BedrockGeoModel(
                formatVersion, identifier,
                texW, texH,
                visW, visH,
                visOff[0], visOff[1], visOff[2],
                bones
        );
    }
}
