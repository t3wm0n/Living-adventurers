package dev.livingadventurers.industry.energy;

public enum EnergyCableTier {
    CUPROSILVER("cuprosilver", 5_000),
    CHROMENICKEL("chromenickel", 25_000),
    SUPERCONDUCTOR("superconductor", 50_000);

    private final String id;
    private final int transferRate;

    EnergyCableTier(String id, int transferRate) {
        this.id = id;
        this.transferRate = transferRate;
    }

    public String id() {
        return id;
    }

    public int transferRate() {
        return transferRate;
    }
}
