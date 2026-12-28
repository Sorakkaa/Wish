package com.wish.client.features.cosmetic.remote;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public final class RemoteCosmeticRenderer {
    private static final int FULL_BRIGHT = 0x00F000F0;

    private static final ThreadLocal<Matrix4f[]> BONE_MATRICES = ThreadLocal.withInitial(() -> {
        Matrix4f[] arr = new Matrix4f[BedrockGeoModel.MAX_BONES];
        for (int i = 0; i < arr.length; i++) {
            arr[i] = new Matrix4f();
        }
        return arr;
    });

    private static final ThreadLocal<Matrix3f[]> BONE_NORMALS = ThreadLocal.withInitial(() -> {
        Matrix3f[] arr = new Matrix3f[BedrockGeoModel.MAX_BONES];
        for (int i = 0; i < arr.length; i++) {
            arr[i] = new Matrix3f();
        }
        return arr;
    });

    private static final ThreadLocal<Vector3f> TEMP_POS = ThreadLocal.withInitial(Vector3f::new);
    private static final ThreadLocal<Vector3f> TEMP_NORM = ThreadLocal.withInitial(Vector3f::new);

    private RemoteCosmeticRenderer() {}

    public static void submit(
            PoseStack poseStack,
            SubmitNodeCollector collector,
            PlayerModel parentModel,
            int lightCoords,
            RemoteCosmeticManager.LoadedRemoteCosmetic asset,
            float ageTicks,
            float walkSpeed,
            boolean crouching,
            boolean fallFlying
    ) {
        if (asset == null) return;
        RemoteCosmeticDefinition def = asset.definition();
        BedrockGeoModel model = asset.model();
        ModelPart anchorPart = resolveAnchorPart(parentModel, def.anchor());
        if (anchorPart == null) return;

        poseStack.pushPose();
        anchorPart.translateAndRotate(poseStack);

        if (def.offsetX() != 0.0f || def.offsetY() != 0.0f || def.offsetZ() != 0.0f) {
            poseStack.translate(def.offsetX(), def.offsetY(), def.offsetZ());
        }

        RemoteCosmeticDefinition.AnimationSpec anim = def.animation();
        float flapRad = 0.0f;
        if (anim != null && anim.type() != RemoteCosmeticDefinition.AnimationType.NONE) {
            switch (anim.type()) {
                case FLOAT -> {
                    float dy = Mth.sin(ageTicks * 0.12f * anim.speed()) * anim.amplitude();
                    poseStack.translate(0.0f, -dy, 0.0f);
                }
                case SPIN -> {
                    float yawDeg = ageTicks * 4.5f * anim.speed() * Math.max(0.1f, anim.amplitude());
                    poseStack.rotateDegrees(Axis.YP, yawDeg);
                }
                case BOB_SPIN -> {
                    float dy = Mth.sin(ageTicks * 0.12f * anim.speed()) * anim.amplitude();
                    float yawDeg = ageTicks * 3.5f * anim.speed();
                    poseStack.translate(0.0f, -dy, 0.0f);
                    poseStack.rotateDegrees(Axis.YP, yawDeg);
                }
                case WING_FLAP -> {
                    float rate = (fallFlying ? 0.30f : (0.14f + Math.min(walkSpeed, 1.0f) * 0.10f)) * anim.speed();
                    float baseAmp = (crouching ? 0.55f : 1.0f) * anim.amplitude();
                    flapRad = Mth.sin(ageTicks * rate) * baseAmp;
                }
                case NONE -> {}
            }
        }

        if (def.scale() != 1.0f) {
            poseStack.scale(def.scale(), def.scale(), def.scale());
        }

        final float finalFlap = flapRad;
        collector.submitCustomGeometry(poseStack, asset.solidRenderType(), (pose, vc) ->
                emitModel(pose, vc, lightCoords, model, finalFlap));

        if (asset.glowRenderType() != null) {
            collector.submitCustomGeometry(poseStack, asset.glowRenderType(), (pose, vc) ->
                    emitModel(pose, vc, FULL_BRIGHT, model, finalFlap));
        }

        poseStack.popPose();
    }

    private static ModelPart resolveAnchorPart(PlayerModel model, RemoteCosmeticDefinition.Anchor anchor) {
        if (model == null || anchor == null) return null;
        return switch (anchor) {
            case HEAD -> model.head;
            case BODY -> model.body;
            case LEFT_ARM -> model.leftArm;
            case RIGHT_ARM -> model.rightArm;
            case LEFT_LEG -> model.leftLeg;
            case RIGHT_LEG -> model.rightLeg;
        };
    }

    private static void emitModel(
            PoseStack.Pose rootPose,
            VertexConsumer vc,
            int lightCoords,
            BedrockGeoModel model,
            float flapRad
    ) {
        BedrockGeoModel.CompiledBone[] bones = model.bones();
        Matrix4f[] mats = BONE_MATRICES.get();
        Matrix3f[] norms = BONE_NORMALS.get();
        Vector3f pos = TEMP_POS.get();
        Vector3f norm = TEMP_NORM.get();

        Matrix4f rootMat = rootPose.pose();
        Matrix3f rootNorm = rootPose.normal();

        int count = Math.min(bones.length, BedrockGeoModel.MAX_BONES);
        for (int i = 0; i < count; i++) {
            BedrockGeoModel.CompiledBone bone = bones[i];
            int parentIdx = bone.parentIndex();
            Matrix4f mat = mats[i];
            Matrix3f nMat = norms[i];

            if (parentIdx >= 0 && parentIdx < i) {
                mat.set(mats[parentIdx]);
                nMat.set(norms[parentIdx]);
            } else {
                mat.set(rootMat);
                nMat.set(rootNorm);
            }

            if (bone.relPivotX() != 0.0f || bone.relPivotY() != 0.0f || bone.relPivotZ() != 0.0f) {
                mat.translate(bone.relPivotX(), bone.relPivotY(), bone.relPivotZ());
            }

            float extraYaw = 0.0f;
            if (flapRad != 0.0f) {
                if (bone.wingSide() == BedrockGeoModel.WingSide.LEFT) {
                    extraYaw = flapRad;
                } else if (bone.wingSide() == BedrockGeoModel.WingSide.RIGHT) {
                    extraYaw = -flapRad;
                }
            }

            float rz = bone.rotZRad();
            float ry = bone.rotYRad() + extraYaw;
            float rx = bone.rotXRad();
            if (rz != 0.0f) {
                mat.rotateZ(rz);
                nMat.rotateZ(rz);
            }
            if (ry != 0.0f) {
                mat.rotateY(ry);
                nMat.rotateY(ry);
            }
            if (rx != 0.0f) {
                mat.rotateX(rx);
                nMat.rotateX(rx);
            }

            float[] qd = bone.quadData();
            int len = qd.length;
            for (int off = 0; off + BedrockGeoModel.FLOATS_PER_QUAD <= len; off += BedrockGeoModel.FLOATS_PER_QUAD) {
                float nx = qd[off + 20];
                float ny = qd[off + 21];
                float nz = qd[off + 22];
                nMat.transform(nx, ny, nz, norm);
                float nLenSq = norm.lengthSquared();
                if (nLenSq > 1e-8f) {
                    norm.div(Mth.sqrt(nLenSq));
                } else {
                    norm.set(0.0f, 1.0f, 0.0f);
                }

                emitVertex(mat, vc, lightCoords, qd[off],      qd[off + 1],  qd[off + 2],  qd[off + 3],  qd[off + 4],  pos, norm);
                emitVertex(mat, vc, lightCoords, qd[off + 5],  qd[off + 6],  qd[off + 7],  qd[off + 8],  qd[off + 9],  pos, norm);
                emitVertex(mat, vc, lightCoords, qd[off + 10], qd[off + 11], qd[off + 12], qd[off + 13], qd[off + 14], pos, norm);
                emitVertex(mat, vc, lightCoords, qd[off + 15], qd[off + 16], qd[off + 17], qd[off + 18], qd[off + 19], pos, norm);
            }
        }
    }

    private static void emitVertex(
            Matrix4f mat,
            VertexConsumer vc,
            int light,
            float x, float y, float z,
            float u, float v,
            Vector3f pos,
            Vector3f norm
    ) {
        mat.transformPosition(x, y, z, pos);
        vc.addVertex(pos.x, pos.y, pos.z)
                .setColor(255, 255, 255, 255)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(norm.x, norm.y, norm.z);
    }
}
