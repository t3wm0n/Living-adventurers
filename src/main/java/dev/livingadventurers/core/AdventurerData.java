package dev.livingadventurers.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;

import java.util.Optional;
import java.util.UUID;

/** Shared by adventurer NPCs and players. */
public record AdventurerData(AdventurerRank rank, int xp, CombatStyle style,
                             Optional<UUID> groupId, Optional<UUID> baseId) {
    public static final AdventurerData DEFAULT =
            new AdventurerData(AdventurerRank.E, 0, CombatStyle.WARRIOR, Optional.empty(), Optional.empty());

    public static final Codec<AdventurerData> CODEC = RecordCodecBuilder.create(i -> i.group(
            AdventurerRank.CODEC.fieldOf("rank").forGetter(AdventurerData::rank),
            Codec.INT.fieldOf("xp").forGetter(AdventurerData::xp),
            CombatStyle.CODEC.fieldOf("style").forGetter(AdventurerData::style),
            UUIDUtil.CODEC.optionalFieldOf("group").forGetter(AdventurerData::groupId),
            UUIDUtil.CODEC.optionalFieldOf("base").forGetter(AdventurerData::baseId)
    ).apply(i, AdventurerData::new));

    public AdventurerData withRank(AdventurerRank newRank) {
        return new AdventurerData(newRank, xp, style, groupId, baseId);
    }

    public AdventurerData promoted() {
        return new AdventurerData(rank.next(), 0, style, groupId, baseId);
    }

    /** Adds experience and applies every rank-up it pays for. */
    public AdventurerData addXp(int amount) {
        AdventurerRank current = rank;
        int total = xp + Math.max(0, amount);
        if (dev.livingadventurers.Config.EXAMS_ENABLED.get()) {
            int cap = current == AdventurerRank.SSS ? total : RankSettings.get(current).xpToNext();
            return new AdventurerData(current, Math.min(total, cap), style, groupId, baseId);
        }
        while (current != AdventurerRank.SSS) {
            int needed = RankSettings.get(current).xpToNext();
            if (total < needed) break;
            total -= needed;
            current = current.next();
        }
        return new AdventurerData(current, total, style, groupId, baseId);
    }
}
