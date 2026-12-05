package dev.livingadventurers.explore;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Per-player rumors. precision: 0 vague, 1 narrowed, 2 exact. guildDay is the last day the guildmaster told one. */
public record Rumors(List<Rumor> list, long guildDay, List<UUID> asked) {
    public record Rumor(UUID cache, int precision) {
        public static final Codec<Rumor> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("cache").forGetter(Rumor::cache),
                Codec.INT.fieldOf("precision").forGetter(Rumor::precision)
        ).apply(i, Rumor::new));
    }

    public static final Rumors EMPTY = new Rumors(List.of(), -1L, List.of());

    public static final Codec<Rumors> CODEC = RecordCodecBuilder.create(i -> i.group(
            Rumor.CODEC.listOf().fieldOf("list").forGetter(Rumors::list),
            Codec.LONG.fieldOf("guild_day").forGetter(Rumors::guildDay),
            net.minecraft.core.UUIDUtil.CODEC.listOf().optionalFieldOf("asked", List.of()).forGetter(Rumors::asked)
    ).apply(i, Rumors::new));

    public Rumors with(Rumor rumor) {
        List<Rumor> next = new ArrayList<>(list);
        next.add(rumor);
        return new Rumors(next, guildDay, asked);
    }

    public Rumors replace(Rumor old, Rumor updated) {
        List<Rumor> next = new ArrayList<>(list);
        int index = next.indexOf(old);
        if (index >= 0) next.set(index, updated);
        return new Rumors(next, guildDay, asked);
    }

    public Rumors retain(java.util.function.Predicate<Rumor> keep) {
        return new Rumors(list.stream().filter(keep).toList(), guildDay, asked);
    }

    public Rumors guildToldOn(long day) {
        return new Rumors(list, day, asked);
    }

    public Rumors askedAdventurer(UUID adventurer) {
        List<UUID> next = new ArrayList<>(asked);
        next.add(adventurer);
        if (next.size() > 200) next.remove(0);
        return new Rumors(list, guildDay, next);
    }
}
