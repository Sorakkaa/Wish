package com.wish.client.util;

public interface ISizeableState {
    float wish$getScaleX();
    float wish$getScaleY();
    float wish$getScaleZ();
    boolean wish$hasCustomScale();

    void wish$setScale(float x, float y, float z);

    boolean wish$isLocalPlayer();
    void wish$setLocalPlayer(boolean isLocal);

    boolean wish$isCustomPlayer();
    void wish$setCustomPlayer(boolean isCustomPlayer);

    float wish$getSpinSpeedY();
    void wish$setSpinSpeedY(float spinSpeedY);

    boolean wish$isSmolPeople();
    void wish$setSmolPeople(boolean smolPeople);

    int wish$getWingId();
    void wish$setWingId(int wingId);

    int wish$getHaloId();
    void wish$setHaloId(int haloId);

    int wish$getParticleId();
    void wish$setParticleId(int particleId);

    int wish$getCosmeticColorRgb();
    void wish$setCosmeticColorRgb(int rgb);

    boolean wish$hasCustomCosmeticColor();
    void wish$setHasCustomCosmeticColor(boolean customColor);

    String wish$getRemoteBackId();
    void wish$setRemoteBackId(String remoteBackId);

    String wish$getRemoteHatId();
    void wish$setRemoteHatId(String remoteHatId);
}
