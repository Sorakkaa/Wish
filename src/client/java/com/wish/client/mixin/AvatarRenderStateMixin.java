package com.wish.client.mixin;

import com.wish.client.util.ISizeableState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(AvatarRenderState.class)
public class AvatarRenderStateMixin implements ISizeableState {
    @Unique
    private float wish$scaleX = 1.0f;
    @Unique
    private float wish$scaleY = 1.0f;
    @Unique
    private float wish$scaleZ = 1.0f;
    @Unique
    private boolean wish$hasCustomScale = false;
    @Unique
    private boolean wish$isLocalPlayer = false;
    @Unique
    private boolean wish$isCustomPlayer = false;
    @Unique
    private float wish$spinSpeedY = 0.0f;
    @Unique
    private boolean wish$smolPeople = false;
    @Unique
    private int wish$wingId = 0;
    @Unique
    private int wish$haloId = 0;
    @Unique
    private int wish$particleId = 0;
    @Unique
    private int wish$cosmeticColorRgb = 0xFF55FF;
    @Unique
    private boolean wish$hasCustomCosmeticColor = false;
    @Unique
    private String wish$remoteBackId = "";
    @Unique
    private String wish$remoteHatId = "";

    @Override
    public float wish$getScaleX() {
        return wish$scaleX;
    }

    @Override
    public float wish$getScaleY() {
        return wish$scaleY;
    }

    @Override
    public float wish$getScaleZ() {
        return wish$scaleZ;
    }

    @Override
    public boolean wish$hasCustomScale() {
        return wish$hasCustomScale;
    }

    @Override
    public void wish$setScale(float x, float y, float z) {
        this.wish$scaleX = x;
        this.wish$scaleY = y;
        this.wish$scaleZ = z;
        this.wish$hasCustomScale = (x != 1.0f || y != 1.0f || z != 1.0f);
    }

    @Override
    public boolean wish$isLocalPlayer() {
        return wish$isLocalPlayer;
    }

    @Override
    public void wish$setLocalPlayer(boolean isLocal) {
        this.wish$isLocalPlayer = isLocal;
    }

    @Override
    public boolean wish$isCustomPlayer() {
        return wish$isCustomPlayer;
    }

    @Override
    public void wish$setCustomPlayer(boolean isCustomPlayer) {
        this.wish$isCustomPlayer = isCustomPlayer;
    }

    @Override
    public float wish$getSpinSpeedY() {
        return wish$spinSpeedY;
    }

    @Override
    public void wish$setSpinSpeedY(float spinSpeedY) {
        this.wish$spinSpeedY = spinSpeedY;
    }

    @Override
    public boolean wish$isSmolPeople() {
        return wish$smolPeople;
    }

    @Override
    public void wish$setSmolPeople(boolean smolPeople) {
        this.wish$smolPeople = smolPeople;
    }

    @Override
    public int wish$getWingId() {
        return wish$wingId;
    }

    @Override
    public void wish$setWingId(int wingId) {
        this.wish$wingId = wingId;
    }

    @Override
    public int wish$getHaloId() {
        return wish$haloId;
    }

    @Override
    public void wish$setHaloId(int haloId) {
        this.wish$haloId = haloId;
    }

    @Override
    public int wish$getParticleId() {
        return wish$particleId;
    }

    @Override
    public void wish$setParticleId(int particleId) {
        this.wish$particleId = particleId;
    }

    @Override
    public int wish$getCosmeticColorRgb() {
        return wish$cosmeticColorRgb;
    }

    @Override
    public void wish$setCosmeticColorRgb(int rgb) {
        this.wish$cosmeticColorRgb = rgb;
    }

    @Override
    public boolean wish$hasCustomCosmeticColor() {
        return wish$hasCustomCosmeticColor;
    }

    @Override
    public void wish$setHasCustomCosmeticColor(boolean customColor) {
        this.wish$hasCustomCosmeticColor = customColor;
    }

    @Override
    public String wish$getRemoteBackId() {
        return wish$remoteBackId;
    }

    @Override
    public void wish$setRemoteBackId(String remoteBackId) {
        this.wish$remoteBackId = remoteBackId != null ? remoteBackId : "";
    }

    @Override
    public String wish$getRemoteHatId() {
        return wish$remoteHatId;
    }

    @Override
    public void wish$setRemoteHatId(String remoteHatId) {
        this.wish$remoteHatId = remoteHatId != null ? remoteHatId : "";
    }
}
