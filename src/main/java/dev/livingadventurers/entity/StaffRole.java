package dev.livingadventurers.entity;

public enum StaffRole {
    TRADER, SMITH, ALCHEMIST, SCHOLAR;

    public String id() {
        return name().toLowerCase();
    }

    public static StaffRole byIndex(int index) {
        StaffRole[] all = values();
        return all[Math.floorMod(index, all.length)];
    }
}
