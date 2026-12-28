package com.wish.client.color;

import net.minecraft.network.chat.Component;

final class ComponentColorizeCache {

    private static final int L1_SIZE = 64;
    private static final int L1_MASK = L1_SIZE - 1;
    private static final int L2_BUCKETS = 512;
    private static final int L2_MASK = L2_BUCKETS - 1;
    private static final int L2_SLOTS = L2_BUCKETS * 2;

    private final Object lock = new Object();

    private final Component[] l1Keys = new Component[L1_SIZE];
    private final Component[] l1Values = new Component[L1_SIZE];
    private final int[] l1Flags = new int[L1_SIZE];
    private final int[] l1Epochs = new int[L1_SIZE];

    private final Component[] l2Keys = new Component[L2_SLOTS];
    private final Component[] l2Values = new Component[L2_SLOTS];
    private final int[] l2Flags = new int[L2_SLOTS];
    private final int[] l2Hashes = new int[L2_SLOTS];
    private final int[] l2Epochs = new int[L2_SLOTS];
    private final byte[] l2VictimWay = new byte[L2_BUCKETS];

    private int currentEpoch = 1;

    int getEpoch() {
        synchronized (lock) {
            return currentEpoch;
        }
    }

    void invalidateAll() {
        synchronized (lock) {
            bumpEpochLocked();
        }
    }

    Component lookup(Component component, int flags, int expectedEpoch) {
        int idSlot = smear(System.identityHashCode(component)) & L1_MASK;
        synchronized (lock) {
            if (currentEpoch != expectedEpoch) {
                return null;
            }
            if (l1Epochs[idSlot] == expectedEpoch
                    && l1Flags[idSlot] == flags
                    && l1Keys[idSlot] == component) {
                return l1Values[idSlot];
            }
        }

        int keyHash = smear(component.hashCode() ^ (flags * 0x9E3779B9));
        int base = (keyHash & L2_MASK) << 1;

        synchronized (lock) {
            if (currentEpoch != expectedEpoch) {
                return null;
            }
            for (int way = 0; way < 2; way++) {
                int idx = base + way;
                if (l2Epochs[idx] == expectedEpoch
                        && l2Flags[idx] == flags
                        && l2Hashes[idx] == keyHash
                        && l2Keys[idx].equals(component)) {
                    Component storedKey = l2Keys[idx];
                    Component val = l2Values[idx];
                    Component resolved = (val == storedKey) ? component : val;
                    l1Keys[idSlot] = component;
                    l1Values[idSlot] = resolved;
                    l1Flags[idSlot] = flags;
                    l1Epochs[idSlot] = expectedEpoch;
                    return resolved;
                }
            }
            return null;
        }
    }

    void put(Component component, int flags, Component value, int expectedEpoch) {
        if (component == null || value == null) {
            return;
        }
        int idSlot = smear(System.identityHashCode(component)) & L1_MASK;
        int keyHash = smear(component.hashCode() ^ (flags * 0x9E3779B9));
        int bucket = keyHash & L2_MASK;
        int base = bucket << 1;

        synchronized (lock) {
            if (currentEpoch != expectedEpoch) {
                return;
            }
            l1Keys[idSlot] = component;
            l1Values[idSlot] = value;
            l1Flags[idSlot] = flags;
            l1Epochs[idSlot] = expectedEpoch;

            int way0 = base;
            int way1 = base + 1;
            int targetIdx = -1;
            if (l2Epochs[way0] == expectedEpoch && l2Flags[way0] == flags && l2Hashes[way0] == keyHash && l2Keys[way0].equals(component)) {
                targetIdx = way0;
            } else if (l2Epochs[way1] == expectedEpoch && l2Flags[way1] == flags && l2Hashes[way1] == keyHash && l2Keys[way1].equals(component)) {
                targetIdx = way1;
            } else if (l2Epochs[way0] != expectedEpoch) {
                targetIdx = way0;
            } else if (l2Epochs[way1] != expectedEpoch) {
                targetIdx = way1;
            } else {
                byte victim = l2VictimWay[bucket];
                l2VictimWay[bucket] = (byte) (victim ^ 1);
                targetIdx = base + victim;
            }

            l2Keys[targetIdx] = component;
            l2Values[targetIdx] = value;
            l2Flags[targetIdx] = flags;
            l2Hashes[targetIdx] = keyHash;
            l2Epochs[targetIdx] = expectedEpoch;
        }
    }

    private void bumpEpochLocked() {
        currentEpoch++;
        if (currentEpoch == 0) {
            currentEpoch = 1;
            java.util.Arrays.fill(l1Epochs, 0);
            java.util.Arrays.fill(l2Epochs, 0);
            java.util.Arrays.fill(l1Keys, null);
            java.util.Arrays.fill(l1Values, null);
            java.util.Arrays.fill(l2Keys, null);
            java.util.Arrays.fill(l2Values, null);
        }
    }

    private static int smear(int hash) {
        hash ^= (hash >>> 16);
        hash *= 0x85EBCA6B;
        hash ^= (hash >>> 13);
        hash *= 0xC2B2AE35;
        return hash ^ (hash >>> 16);
    }
}
