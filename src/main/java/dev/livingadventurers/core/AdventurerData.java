package dev.livingadventurers.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;

import java.util.Optional;
import java.util.UUID;

/** Shared by adventurer NPCs and players. */
public record AdventurerData(AdventurerRank rank, int xp, CombatStyle style,
                             Optional<UUID> groupId, Optional<UUID> baseId, int prestige) {
    public static final AdventurerData DEFAULT =
            new AdventurerData(AdventurerRank.E, 0, CombatStyle.WARRIOR, Optional.empty(), Optional.empty(), 0);

    public static final Codec<AdventurerData> CODEC = RecordCodecBuilder.create(i -> i.group(
            AdventurerRank.CODEC.fieldOf("rank").forGetter(AdventurerData::rank),
            Codec.INT.fieldOf("xp").forGetter(AdventurerData::xp),
            CombatStyle.CODEC.fieldOf("style").forGetter(AdventurerData::style),
            UUIDUtil.CODEC.optionalFieldOf("group").forGetter(AdventurerData::groupId),
            UUIDUtil.CODEC.optionalFieldOf("base").forGetter(AdventurerData::baseId),
            Codec.INT.optionalFieldOf("prestige", 0).forGetter(AdventurerData::prestige)
    ).apply(i, AdventurerData::new));

    public AdventurerData(AdventurerRank rank, int xp, CombatStyle style, Optional<UUID> groupId, Optional<UUID> baseId) {
        this(rank, xp, style, groupId, baseId, 0);
    }

    public static final int MAX_PRESTIGE = 50;

    /** Experience needed at SSS for the next prestige level. */
    public static int prestigeCost(int prestige) {
        return 8000 + 2000 * Math.min(prestige, MAX_PRESTIGE);
    }

    public boolean canPrestige() {
        return rank == AdventurerRank.SSS && prestige < MAX_PRESTIGE && xp >= prestigeCost(prestige);
    }

    public AdventurerData prestigeUp() {
        return new AdventurerData(rank, xp - prestigeCost(prestige), style, groupId, baseId, prestige + 1);
    }

    public AdventurerData withRank(AdventurerRank newRank) {
        return new AdventurerData(newRank, xp, style, groupId, baseId, prestige);
    }

    public AdventurerData promoted() {
        return new AdventurerData(rank.next(), 0, style, groupId, baseId, prestige);
    }

    /** Adds experience and applies every rank-up it pays for. */
    public AdventurerData addXp(int amount) {
        AdventurerRank current = rank;
        int total = xp + Math.max(0, amount);
        if (dev.livingadventurers.Config.EXAMS_ENABLED.get()) {
            int cap = current == AdventurerRank.SSS ? total : RankSettings.get(current).xpToNext();
            return new AdventurerData(current, Math.min(total, cap), style, groupId, baseId, prestige);
        }
        while (current != AdventurerRank.SSS) {
            int needed = RankSettings.get(current).xpToNext();
            if (total < needed) break;
            total -= needed;
            current = current.next();
        }
        return new AdventurerData(current, total, style, groupId, baseId, prestige);
    }
}
