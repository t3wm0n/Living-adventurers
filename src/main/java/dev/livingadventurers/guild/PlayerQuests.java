package dev.livingadventurers.guild;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Immutable; every change is written back to the player attachment. */
public record PlayerQuests(boolean member, int completed, List<Active> active, boolean examPaid) {
    /** A multi-stage quest: the stage index is the active entry's progress; the site is where the stages take place. */
    public record Journey(UUID id, BlockPos site) {
        public static final Codec<Journey> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("id").forGetter(Journey::id),
                BlockPos.CODEC.fieldOf("site").forGetter(Journey::site)
        ).apply(i, Journey::new));

        public Journey withSite(BlockPos pos) {
            return new Journey(id, pos);
        }
    }

    /** giver is set for personal errands taken from an adventurer. */
    public record Active(ResourceLocation quest, int progress, Optional<UUID> giver, Optional<UUID> elite,
                         Optional<Journey> journey) {
        public static final Codec<Active> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("quest").forGetter(Active::quest),
                Codec.INT.fieldOf("progress").forGetter(Active::progress),
                UUIDUtil.CODEC.optionalFieldOf("giver").forGetter(Active::giver),
                UUIDUtil.CODEC.optionalFieldOf("elite").forGetter(Active::elite),
                Journey.CODEC.optionalFieldOf("journey").forGetter(Active::journey)
        ).apply(i, Active::new));

        public Active(ResourceLocation quest, int progress, Optional<UUID> giver, Optional<UUID> elite) {
            this(quest, progress, giver, elite, Optional.empty());
        }

        public Active withProgress(int value) {
            return new Active(quest, value, giver, elite, journey);
        }

        public Active withElite(UUID id) {
            return new Active(quest, progress, giver, Optional.of(id), journey);
        }

        public Active withJourney(Journey value) {
            return new Active(quest, progress, giver, elite, Optional.of(value));
        }
    }

    public static final PlayerQuests EMPTY = new PlayerQuests(false, 0, List.of(), false);

    public static final Codec<PlayerQuests> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.BOOL.fieldOf("member").forGetter(PlayerQuests::member),
            Codec.INT.fieldOf("completed").forGetter(PlayerQuests::completed),
            Active.CODEC.listOf().fieldOf("active").forGetter(PlayerQuests::active),
            Codec.BOOL.optionalFieldOf("exam_paid", false).forGetter(PlayerQuests::examPaid)
    ).apply(i, PlayerQuests::new));

    public PlayerQuests withExamPaid(boolean value) {
        return new PlayerQuests(member, completed, active, value);
    }

    public PlayerQuests joined() {
        return new PlayerQuests(true, completed, active, examPaid);
    }

    public PlayerQuests add(Active entry) {
        List<Active> list = new ArrayList<>(active);
        list.add(entry);
        return new PlayerQuests(member, completed, List.copyOf(list), examPaid);
    }

    public PlayerQuests replace(Active old, Active updated) {
        List<Active> list = new ArrayList<>(active);
        int index = list.indexOf(old);
        if (index >= 0) list.set(index, updated);
        return new PlayerQuests(member, completed, List.copyOf(list), examPaid);
    }

    public PlayerQuests remove(Active entry, boolean finished) {
        List<Active> list = new ArrayList<>(active);
        list.remove(entry);
        return new PlayerQuests(member, completed + (finished ? 1 : 0), List.copyOf(list), examPaid);
    }
}
