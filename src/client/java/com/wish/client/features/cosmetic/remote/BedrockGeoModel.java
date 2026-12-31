package com.wish.client.features.cosmetic.remote;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class BedrockGeoModel {
    public static final int FLOATS_PER_QUAD = 23;
    public static final int MAX_BONES = 64;
    public static final int MAX_CUBES = 512;

    private static final float PIXEL_TO_BLOCK = 1.0f / 16.0f;
    private static final float DEG_TO_RAD = (float) (Math.PI / 180.0);

    public enum WingSide {
        NONE,
        LEFT,
        RIGHT
    }

    public static final class CompiledBone {
        private final String name;
        private final int parentIndex;
        private final float relPivotX;
        private final float relPivotY;
        private final float relPivotZ;
        private final float rotXRad;
        private final float rotYRad;
        private final float rotZRad;
        private final WingSide wingSide;
        private final float[] quadData;

        CompiledBone(
                String name,
                int parentIndex,
                float relPivotX,
                float relPivotY,
                float relPivotZ,
                float rotXRad,
                float rotYRad,
                float rotZRad,
                WingSide wingSide,
                float[] quadData
        ) {
            this.name = name;
            this.parentIndex = parentIndex;
            this.relPivotX = relPivotX;
            this.relPivotY = relPivotY;
            this.relPivotZ = relPivotZ;
            this.rotXRad = rotXRad;
            this.rotYRad = rotYRad;
            this.rotZRad = rotZRad;
            this.wingSide = wingSide;
            this.quadData = quadData;
        }

        public String name() { return name; }
        public int parentIndex() { return parentIndex; }
        public float relPivotX() { return relPivotX; }
        public float relPivotY() { return relPivotY; }
        public float relPivotZ() { return relPivotZ; }
        public float rotXRad() { return rotXRad; }
        public float rotYRad() { return rotYRad; }
        public float rotZRad() { return rotZRad; }
        public WingSide wingSide() { return wingSide; }
        public float[] quadData() { return quadData; }
        public int quadCount() { return quadData.length / FLOATS_PER_QUAD; }
    }

    private final int textureWidth;
    private final int textureHeight;
    private final CompiledBone[] bones;
    private final int totalQuads;

    private BedrockGeoModel(int textureWidth, int textureHeight, CompiledBone[] bones, int totalQuads) {
        this.textureWidth = textureWidth;
        this.textureHeight = textureHeight;
        this.bones = bones;
        this.totalQuads = totalQuads;
    }

    public int textureWidth() { return textureWidth; }
    public int textureHeight() { return textureHeight; }
    public CompiledBone[] bones() { return bones; }
    public int totalQuads() { return totalQuads; }

    public static BedrockGeoModel parse(String json) {
        if (json == null || json.isBlank()) {
            throw new IllegalArgumentException("Empty geometry JSON");
        }
        JsonElement rootEl;
        try {
            rootEl = JsonParser.parseString(json);
        } catch (Exception e) {
            throw new IllegalArgumentException("Malformed geometry JSON", e);
        }
        if (!rootEl.isJsonObject()) {
            throw new IllegalArgumentException("Geometry root must be a JSON object");
        }
        JsonObject root = rootEl.getAsJsonObject();

        JsonObject geoObj = null;
        int texW = 64;
        int texH = 64;

        if (root.has("minecraft:geometry") && root.get("minecraft:geometry").isJsonArray()) {
            JsonArray geos = root.getAsJsonArray("minecraft:geometry");
            if (!geos.isEmpty() && geos.get(0).isJsonObject()) {
                geoObj = geos.get(0).getAsJsonObject();
                if (geoObj.has("description") && geoObj.get("description").isJsonObject()) {
                    JsonObject desc = geoObj.getAsJsonObject("description");
                    texW = clampTexDim(getInt(desc, "texture_width", 64));
                    texH = clampTexDim(getInt(desc, "texture_height", 64));
                }
            }
        } else {
            for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
                if (entry.getKey().startsWith("geometry.") && entry.getValue().isJsonObject()) {
                    geoObj = entry.getValue().getAsJsonObject();
                    texW = clampTexDim(getInt(geoObj, "texturewidth", 64));
                    texH = clampTexDim(getInt(geoObj, "textureheight", 64));
                    break;
                }
            }
        }

        if (geoObj == null || !geoObj.has("bones") || !geoObj.get("bones").isJsonArray()) {
            throw new IllegalArgumentException("No bones array found in geometry JSON");
        }

        JsonArray bonesArr = geoObj.getAsJsonArray("bones");
        int rawBoneCount = Math.min(bonesArr.size(), MAX_BONES);
        List<RawBone> rawBones = new ArrayList<>(rawBoneCount);
        Map<String, Integer> boneIndexByName = new HashMap<>();

        for (int i = 0; i < rawBoneCount; i++) {
            JsonElement el = bonesArr.get(i);
            if (!el.isJsonObject()) continue;
            JsonObject bObj = el.getAsJsonObject();
            String name = getString(bObj, "name", "bone_" + i);
            String parent = getString(bObj, "parent", null);
            float[] pivot = readVec3(bObj, "pivot", 0.0f, 0.0f, 0.0f);
            float[] rotation = readVec3(bObj, "rotation", 0.0f, 0.0f, 0.0f);
            boolean mirror = getBoolean(bObj, "mirror", false);
            JsonArray cubes = (bObj.has("cubes") && bObj.get("cubes").isJsonArray())
                    ? bObj.getAsJsonArray("cubes")
                    : null;

            int idx = rawBones.size();
            boneIndexByName.put(name, idx);
            rawBones.add(new RawBone(name, parent, pivot, rotation, mirror, cubes));
        }

        if (rawBones.isEmpty()) {
            throw new IllegalArgumentException("Geometry contains no valid bones");
        }

        List<Integer> orderedIndices = topologicalOrder(rawBones, boneIndexByName);
        Map<Integer, Integer> oldToNew = new HashMap<>();
        for (int newIdx = 0; newIdx < orderedIndices.size(); newIdx++) {
            oldToNew.put(orderedIndices.get(newIdx), newIdx);
        }

        CompiledBone[] compiled = new CompiledBone[orderedIndices.size()];
        int cubeBudget = MAX_CUBES;
        int totalQuads = 0;

        for (int newIdx = 0; newIdx < orderedIndices.size(); newIdx++) {
            RawBone rb = rawBones.get(orderedIndices.get(newIdx));
            int parentNewIdx = -1;
            float parentPivotX = 0.0f;
            float parentPivotY = 0.0f;
            float parentPivotZ = 0.0f;

            if (rb.parent != null && boneIndexByName.containsKey(rb.parent)) {
                Integer mapped = oldToNew.get(boneIndexByName.get(rb.parent));
                if (mapped != null && mapped < newIdx) {
                    parentNewIdx = mapped;
                    RawBone parentRaw = rawBones.get(orderedIndices.get(parentNewIdx));
                    parentPivotX = parentRaw.pivot[0];
                    parentPivotY = parentRaw.pivot[1];
                    parentPivotZ = parentRaw.pivot[2];
                }
            }

            float relPivotX = (rb.pivot[0] - parentPivotX) * PIXEL_TO_BLOCK;
            float relPivotY = -(rb.pivot[1] - parentPivotY) * PIXEL_TO_BLOCK;
            float relPivotZ = (rb.pivot[2] - parentPivotZ) * PIXEL_TO_BLOCK;

            float rotXRad = rb.rotation[0] * DEG_TO_RAD;
            float rotYRad = -rb.rotation[1] * DEG_TO_RAD;
            float rotZRad = -rb.rotation[2] * DEG_TO_RAD;

            FloatBufferList quadBuf = new FloatBufferList();
            if (rb.cubes != null && cubeBudget > 0) {
                int count = Math.min(rb.cubes.size(), cubeBudget);
                for (int c = 0; c < count; c++) {
                    JsonElement cubeEl = rb.cubes.get(c);
                    if (!cubeEl.isJsonObject()) continue;
                    compileCube(cubeEl.getAsJsonObject(), rb.pivot, rb.mirror, texW, texH, quadBuf);
                    cubeBudget--;
                }
            }

            float[] quadData = quadBuf.toArray();
            totalQuads += quadData.length / FLOATS_PER_QUAD;

            compiled[newIdx] = new CompiledBone(
                    rb.name,
                    parentNewIdx,
                    relPivotX,
                    relPivotY,
                    relPivotZ,
                    rotXRad,
                    rotYRad,
                    rotZRad,
                    detectWingSide(rb.name),
                    quadData
            );
        }

        if (totalQuads == 0) {
            throw new IllegalArgumentException("Geometry contains no renderable quads");
        }

        return new BedrockGeoModel(texW, texH, compiled, totalQuads);
    }

    private static WingSide detectWingSide(String boneName) {
        if (boneName == null) return WingSide.NONE;
        String lower = boneName.toLowerCase(Locale.ROOT);
        if (lower.contains("left") || lower.endsWith("_l") || lower.equals("l")) {
            return WingSide.LEFT;
        }
        if (lower.contains("right") || lower.endsWith("_r") || lower.equals("r")) {
            return WingSide.RIGHT;
        }
        return WingSide.NONE;
    }

    private static List<Integer> topologicalOrder(List<RawBone> bones, Map<String, Integer> byName) {
        int n = bones.size();
        boolean[] visited = new boolean[n];
        boolean[] visiting = new boolean[n];
        List<Integer> order = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            dfsOrder(i, bones, byName, visited, visiting, order);
        }
        return order;
    }

    private static void dfsOrder(
            int idx,
            List<RawBone> bones,
            Map<String, Integer> byName,
            boolean[] visited,
            boolean[] visiting,
            List<Integer> order
    ) {
        if (visited[idx] || visiting[idx]) return;
        visiting[idx] = true;
        String parentName = bones.get(idx).parent;
        if (parentName != null) {
            Integer parentIdx = byName.get(parentName);
            if (parentIdx != null && parentIdx != idx) {
                dfsOrder(parentIdx, bones, byName, visited, visiting, order);
            }
        }
        visiting[idx] = false;
        visited[idx] = true;
        order.add(idx);
    }

    private static void compileCube(
            JsonObject cube,
            float[] bonePivot,
            boolean boneMirror,
            int texW,
            int texH,
            FloatBufferList out
    ) {
        float[] origin = readVec3(cube, "origin", 0.0f, 0.0f, 0.0f);
        float[] size = readVec3(cube, "size", 0.0f, 0.0f, 0.0f);
        if (size[0] < 0.0f || size[1] < 0.0f || size[2] < 0.0f) return;
        if (size[0] == 0.0f && size[1] == 0.0f && size[2] == 0.0f) return;

        float inflate = getFloat(cube, "inflate", 0.0f);
        boolean mirror = cube.has("mirror") ? getBoolean(cube, "mirror", boneMirror) : boneMirror;
        float[] cubePivot = cube.has("pivot") ? readVec3(cube, "pivot", bonePivot[0], bonePivot[1], bonePivot[2]) : bonePivot;
        float[] cubeRot = cube.has("rotation") ? readVec3(cube, "rotation", 0.0f, 0.0f, 0.0f) : null;

        float x0 = origin[0] - inflate;
        float y0 = origin[1] - inflate;
        float z0 = origin[2] - inflate;
        float x1 = origin[0] + size[0] + inflate;
        float y1 = origin[1] + size[1] + inflate;
        float z1 = origin[2] + size[2] + inflate;

        float[][] corners = {
                {x0, y0, z0},
                {x1, y0, z0},
                {x1, y1, z0},
                {x0, y1, z0},
                {x0, y0, z1},
                {x1, y0, z1},
                {x1, y1, z1},
                {x0, y1, z1}
        };

        boolean hasRot = cubeRot != null && (cubeRot[0] != 0.0f || cubeRot[1] != 0.0f || cubeRot[2] != 0.0f);
        for (float[] c : corners) {
            if (hasRot) {
                rotateBedrockPoint(c, cubePivot, cubeRot);
            }
            c[0] = (c[0] - bonePivot[0]) * PIXEL_TO_BLOCK;
            c[1] = -(c[1] - bonePivot[1]) * PIXEL_TO_BLOCK;
            c[2] = (c[2] - bonePivot[2]) * PIXEL_TO_BLOCK;
        }

        JsonElement uvEl = cube.get("uv");
        if (uvEl != null && uvEl.isJsonObject()) {
            emitPerFaceUvCube(corners, uvEl.getAsJsonObject(), texW, texH, out);
        } else {
            float u = 0.0f;
            float v = 0.0f;
            if (uvEl != null && uvEl.isJsonArray()) {
                JsonArray uvArr = uvEl.getAsJsonArray();
                if (uvArr.size() >= 2) {
                    u = getArrayFloat(uvArr, 0, 0.0f);
                    v = getArrayFloat(uvArr, 1, 0.0f);
                }
            }
            emitBoxUvCube(corners, u, v, size[0], size[1], size[2], mirror, texW, texH, out);
        }
    }

    private static void emitBoxUvCube(
            float[][] c,
            float u, float v,
            float w, float h, float d,
            boolean mirror,
            int texW, int texH,
            FloatBufferList out
    ) {
        float invW = 1.0f / texW;
        float invH = 1.0f / texH;

        emitQuad(out, c[3], c[2], c[1], c[0],
                mirror ? (u + d + w) * invW : (u + d) * invW, (v + d) * invH,
                mirror ? (u + d) * invW : (u + d + w) * invW, (v + d + h) * invH);

        emitQuad(out, c[6], c[7], c[4], c[5],
                mirror ? (u + d + w + d + w) * invW : (u + d + w + d) * invW, (v + d) * invH,
                mirror ? (u + d + w + d) * invW : (u + d + w + d + w) * invW, (v + d + h) * invH);

        float eastU0 = mirror ? (u + d + w + d) * invW : (u + d + w) * invW;
        float eastU1 = mirror ? (u + d + w) * invW : (u + d + w + d) * invW;
        emitQuad(out, c[2], c[6], c[5], c[1], eastU0, (v + d) * invH, eastU1, (v + d + h) * invH);

        float westU0 = mirror ? (u + d) * invW : u * invW;
        float westU1 = mirror ? u * invW : (u + d) * invW;
        emitQuad(out, c[7], c[3], c[0], c[4], westU0, (v + d) * invH, westU1, (v + d + h) * invH);

        emitQuad(out, c[7], c[6], c[2], c[3],
                mirror ? (u + d + w) * invW : (u + d) * invW, v * invH,
                mirror ? (u + d) * invW : (u + d + w) * invW, (v + d) * invH);

        emitQuad(out, c[0], c[1], c[5], c[4],
                mirror ? (u + d + w + w) * invW : (u + d + w) * invW, (v + d) * invH,
                mirror ? (u + d + w) * invW : (u + d + w + w) * invW, v * invH);
    }

    private static void emitPerFaceUvCube(
            float[][] c,
            JsonObject uvObj,
            int texW, int texH,
            FloatBufferList out
    ) {
        emitFaceIfPresent(uvObj, "north", c[3], c[2], c[1], c[0], texW, texH, out);
        emitFaceIfPresent(uvObj, "south", c[6], c[7], c[4], c[5], texW, texH, out);
        emitFaceIfPresent(uvObj, "east",  c[2], c[6], c[5], c[1], texW, texH, out);
        emitFaceIfPresent(uvObj, "west",  c[7], c[3], c[0], c[4], texW, texH, out);
        emitFaceIfPresent(uvObj, "up",    c[7], c[6], c[2], c[3], texW, texH, out);
        emitFaceIfPresent(uvObj, "down",  c[0], c[1], c[5], c[4], texW, texH, out);
    }

    private static void emitFaceIfPresent(
            JsonObject uvObj,
            String faceKey,
            float[] p0, float[] p1, float[] p2, float[] p3,
            int texW, int texH,
            FloatBufferList out
    ) {
        if (!uvObj.has(faceKey) || !uvObj.get(faceKey).isJsonObject()) return;
        JsonObject face = uvObj.getAsJsonObject(faceKey);
        if (!face.has("uv") || !face.get("uv").isJsonArray()) return;
        JsonArray uv = face.getAsJsonArray("uv");
        if (uv.size() < 2) return;
        float u = getArrayFloat(uv, 0, 0.0f);
        float v = getArrayFloat(uv, 1, 0.0f);
        float uw = 0.0f;
        float vh = 0.0f;
        if (face.has("uv_size") && face.get("uv_size").isJsonArray()) {
            JsonArray sz = face.getAsJsonArray("uv_size");
            if (sz.size() >= 2) {
                uw = getArrayFloat(sz, 0, 0.0f);
                vh = getArrayFloat(sz, 1, 0.0f);
            }
        }
        float invW = 1.0f / texW;
        float invH = 1.0f / texH;
        emitQuad(out, p0, p1, p2, p3, u * invW, v * invH, (u + uw) * invW, (v + vh) * invH);
    }

    private static void emitQuad(
            FloatBufferList out,
            float[] p0, float[] p1, float[] p2, float[] p3,
            float u0, float v0, float u1, float v1
    ) {
        float ux = p1[0] - p0[0], uy = p1[1] - p0[1], uz = p1[2] - p0[2];
        float vx = p3[0] - p0[0], vy = p3[1] - p0[1], vz = p3[2] - p0[2];
        float nx = uy * vz - uz * vy;
        float ny = uz * vx - ux * vz;
        float nz = ux * vy - uy * vx;
        float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len > 1e-6f) {
            nx /= len;
            ny /= len;
            nz /= len;
        } else {
            nx = 0.0f;
            ny = 1.0f;
            nz = 0.0f;
        }

        out.add(p0[0]); out.add(p0[1]); out.add(p0[2]); out.add(u0); out.add(v0);
        out.add(p1[0]); out.add(p1[1]); out.add(p1[2]); out.add(u1); out.add(v0);
        out.add(p2[0]); out.add(p2[1]); out.add(p2[2]); out.add(u1); out.add(v1);
        out.add(p3[0]); out.add(p3[1]); out.add(p3[2]); out.add(u0); out.add(v1);
        out.add(nx); out.add(ny); out.add(nz);
    }

    private static void rotateBedrockPoint(float[] p, float[] pivot, float[] rotDeg) {
        float x = p[0] - pivot[0];
        float y = p[1] - pivot[1];
        float z = p[2] - pivot[2];

        if (rotDeg[0] != 0.0f) {
            float rad = -rotDeg[0] * DEG_TO_RAD;
            float cos = (float) Math.cos(rad);
            float sin = (float) Math.sin(rad);
            float ny = y * cos - z * sin;
            float nz = y * sin + z * cos;
            y = ny;
            z = nz;
        }
        if (rotDeg[1] != 0.0f) {
            float rad = -rotDeg[1] * DEG_TO_RAD;
            float cos = (float) Math.cos(rad);
            float sin = (float) Math.sin(rad);
            float nx = x * cos + z * sin;
            float nz = -x * sin + z * cos;
            x = nx;
            z = nz;
        }
        if (rotDeg[2] != 0.0f) {
            float rad = rotDeg[2] * DEG_TO_RAD;
            float cos = (float) Math.cos(rad);
            float sin = (float) Math.sin(rad);
            float nx = x * cos - y * sin;
            float ny = x * sin + y * cos;
            x = nx;
            y = ny;
        }

        p[0] = x + pivot[0];
        p[1] = y + pivot[1];
        p[2] = z + pivot[2];
    }

    private static int clampTexDim(int value) {
        return Math.max(1, Math.min(2048, value));
    }

    private static float[] readVec3(JsonObject obj, String key, float dx, float dy, float dz) {
        if (!obj.has(key) || !obj.get(key).isJsonArray()) {
            return new float[]{dx, dy, dz};
        }
        JsonArray arr = obj.getAsJsonArray(key);
        if (arr.size() < 3) {
            return new float[]{dx, dy, dz};
        }
        return new float[]{
                getArrayFloat(arr, 0, dx),
                getArrayFloat(arr, 1, dy),
                getArrayFloat(arr, 2, dz)
        };
    }

    private static String getString(JsonObject obj, String key, String fallback) {
        if (!obj.has(key) || !obj.get(key).isJsonPrimitive()) return fallback;
        try {
            return obj.get(key).getAsString();
        } catch (Exception e) {
            return fallback;
        }
    }

    private static int getInt(JsonObject obj, String key, int fallback) {
        if (!obj.has(key) || !obj.get(key).isJsonPrimitive()) return fallback;
        try {
            return obj.get(key).getAsInt();
        } catch (Exception e) {
            return fallback;
        }
    }

    private static float getFloat(JsonObject obj, String key, float fallback) {
        if (!obj.has(key) || !obj.get(key).isJsonPrimitive()) return fallback;
        try {
            float v = obj.get(key).getAsFloat();
            return Float.isFinite(v) ? v : fallback;
        } catch (Exception e) {
            return fallback;
        }
    }

    private static boolean getBoolean(JsonObject obj, String key, boolean fallback) {
        if (!obj.has(key) || !obj.get(key).isJsonPrimitive()) return fallback;
        try {
            return obj.get(key).getAsBoolean();
        } catch (Exception e) {
            return fallback;
        }
    }

    private static float getArrayFloat(JsonArray arr, int idx, float fallback) {
        if (idx < 0 || idx >= arr.size() || !arr.get(idx).isJsonPrimitive()) return fallback;
        try {
            float v = arr.get(idx).getAsFloat();
            return Float.isFinite(v) ? v : fallback;
        } catch (Exception e) {
            return fallback;
        }
    }

    private record RawBone(
            String name,
            String parent,
            float[] pivot,
            float[] rotation,
            boolean mirror,
            JsonArray cubes
    ) {}

    private static final class FloatBufferList {
        private float[] data = new float[256];
        private int size = 0;

        void add(float v) {
            if (size == data.length) {
                float[] next = new float[data.length * 2];
                System.arraycopy(data, 0, next, 0, size);
                data = next;
            }
            data[size++] = v;
        }

        float[] toArray() {
            float[] out = new float[size];
            System.arraycopy(data, 0, out, 0, size);
            return out;
        }
    }
}
