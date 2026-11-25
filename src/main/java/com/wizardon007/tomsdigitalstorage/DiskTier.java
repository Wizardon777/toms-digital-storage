package com.wizardon007.tomsdigitalstorage;

public enum DiskTier {
    TIER_1K("1k", 1_000),
    TIER_4K("4k", 4_000),
    TIER_16K("16k", 16_000),
    TIER_64K("64k", 64_000),
    CREATIVE("creative", Integer.MAX_VALUE);

    private final String name;
    private final int capacity;

    DiskTier(String name, int capacity) {
        this.name = name;
        this.capacity = capacity;
    }

    public String getName() {
        return name;
    }

    public int getCapacity() {
        return capacity;
    }
}
