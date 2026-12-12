package dev.livingadventurers.dungeon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Arena layout shared by the builder and the bosses, plus the runtime changes bosses make to their arena. */
public final class ArenaFx {
    /** Radius of the collapsible floor in the keeper's arena. */
    public static final double PIT_R = 13.5;
    /** Demon arena: dais radius, then a lava moat up to MOAT_OUT. */
    public static final double DAIS_R = 10.0;
    public static final double MOAT_OUT = 13.0;
    /** Slime arena: acid seeps through this ring of the crater floor. */
    public static final double ACID_IN = 4.0;
    public static final double ACID_OUT = 9.6;

    private static final BlockState AIR = Blocks.AIR.defaultBlockState();

    private ArenaFx() {}

    static void put(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    private static void debris(ServerLevel level, BlockPos pos, BlockState state, int count) {
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, count, 0.3, 0.3, 0.3, 0.05);
    }

    // ---- keeper: crumbling floor ----

    public static boolean collapsible(BlockState s) {
        return s.is(Blocks.DEEPSLATE_BRICKS) || s.is(Blocks.DEEPSLATE_TILES) || s.is(Blocks.CRACKED_DEEPSLATE_BRICKS) || s.is(Blocks.CRACKED_DEEPSLATE_TILES);
    }

    private static BlockState cracked(BlockState s) {
        if (s.is(Blocks.DEEPSLATE_BRICKS)) return Blocks.CRACKED_DEEPSLATE_BRICKS.defaultBlockState();
        if (s.is(Blocks.DEEPSLATE_TILES)) return Blocks.CRACKED_DEEPSLATE_TILES.defaultBlockState();
        return s;
    }

    /** Cracks a share of the floor on a ring around origin and returns every crackable cell hit. */
    public static List<BlockPos> crackRing(ServerLevel level, DungeonData.Plot plot, Vec3 origin, double radius, float chance) {
        BlockPos c = DungeonLayout.arenaCenter(plot);
        List<BlockPos> out = new ArrayList<>();
        int span = (int) Math.ceil(radius + 1.0);
        int ox = (int) Math.floor(origin.x);
        int oz = (int) Math.floor(origin.z);
        for (int x = ox - span; x <= ox + span; x++) {
            for (int z = oz - span; z <= oz + span; z++) {
                if (Math.hypot(x - c.getX(), z - c.getZ()) > PIT_R) continue;
                if (Math.abs(Math.hypot(x + 0.5 - origin.x, z + 0.5 - origin.z) - radius) > 0.8) continue;
                if (level.random.nextFloat() > chance) continue;
                BlockPos pos = new BlockPos(x, c.getY(), z);
                BlockState state = level.getBlockState(pos);
                if (!collapsible(state)) continue;
                BlockState next = cracked(state);
                if (next != state) put(level, pos, next);
                out.add(pos);
            }
        }
        return out;
    }

    /** Drops a cracked tile unless the keeper stands on it. Returns false when it has to wait. */
    public static boolean crumble(ServerLevel level, BlockPos pos, LivingEntity keeper) {
        BlockState state = level.getBlockState(pos);
        if (!collapsible(state)) return true;
        if (Math.hypot(keeper.getX() - pos.getX() - 0.5, keeper.getZ() - pos.getZ() - 0.5) < 3.2) return false;
        put(level, pos, AIR);
        debris(level, pos, state, 6);
        if (level.random.nextInt(8) == 0) level.playSound(null, pos, SoundEvents.DEEPSLATE_BREAK, SoundSource.HOSTILE, 1.6F, 0.6F);
        return true;
    }

    public static void keeperPhase(ServerLevel level, DungeonData.Plot plot, int phase) {
        BlockPos c = DungeonLayout.arenaCenter(plot);
        int r = (int) Math.ceil(PIT_R);
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                if (Math.hypot(x, z) > PIT_R) continue;
                BlockPos pos = c.offset(x, 0, z);
                BlockState state = level.getBlockState(pos);
                if (phase == 2 && collapsible(state) && level.random.nextFloat() < 0.35F) {
                    put(level, pos, cracked(state));
                } else if (phase >= 3) {
                    BlockPos bottom = pos.below(4);
                    if (level.getBlockState(bottom.below()).is(Blocks.MAGMA_BLOCK) && level.getBlockState(bottom).isAir()) put(level, bottom, Blocks.FIRE.defaultBlockState());
                }
            }
        }
        level.playSound(null, c, SoundEvents.WARDEN_EMERGE, SoundSource.HOSTILE, 3.0F, 0.5F);
    }

    // ---- hut: the trap forest ----

    /** Ground positions of the trap trees (2x2 trunks). Deterministic per dungeon. */
    public static List<BlockPos> treeSites(DungeonData.Plot plot) {
        BlockPos c = DungeonLayout.arenaCenter(plot);
        java.util.Random rnd = new java.util.Random(plot.seed ^ 0x7EE5L);
        List<BlockPos> out = new ArrayList<>();
        double start = rnd.nextDouble() * Math.PI * 2.0;
        for (int i = 0; i < 10; i++) {
            double a = start + i * Math.PI * 2.0 / 10.0 + (rnd.nextDouble() - 0.5) * 0.25;
            double r = 9.0 + rnd.nextDouble() * 2.0;
            if (Math.abs(Math.atan2(Math.sin(a + Math.PI / 2), Math.cos(a + Math.PI / 2))) < 0.45) continue;
            out.add(new BlockPos((int) Math.round(c.getX() + Math.cos(a) * r), c.getY() + 1, (int) Math.round(c.getZ() + Math.sin(a) * r)));
        }
        return out;
    }

    /** The two blocks of the trunk face that looks at the arena centre. */
    public static BlockPos[] eyes(DungeonData.Plot plot, BlockPos origin) {
        BlockPos c = DungeonLayout.arenaCenter(plot);
        double dx = c.getX() - origin.getX() - 0.5;
        double dz = c.getZ() - origin.getZ() - 0.5;
        BlockPos y = origin.above(3);
        if (Math.abs(dx) >= Math.abs(dz)) {
            int x = dx < 0 ? origin.getX() : origin.getX() + 1;
            return new BlockPos[] {new BlockPos(x, y.getY(), origin.getZ()), new BlockPos(x, y.getY(), origin.getZ() + 1)};
        }
        int z = dz < 0 ? origin.getZ() : origin.getZ() + 1;
        return new BlockPos[] {new BlockPos(origin.getX(), y.getY(), z), new BlockPos(origin.getX() + 1, y.getY(), z)};
    }

    /** Order in which trees wake up as the fight goes on. */
    public static List<Integer> wakeOrder(DungeonData.Plot plot, int count) {
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < count; i++) order.add(i);
        Collections.shuffle(order, new java.util.Random(plot.seed ^ 0xA11CEL));
        return order;
    }

    public static int awakeTrees(int phase, int total) {
        return phase <= 1 ? Math.max(1, total * 3 / 10) : phase == 2 ? total * 6 / 10 : total;
    }

    public static void wakeTrees(ServerLevel level, DungeonData.Plot plot, int phase) {
        List<BlockPos> sites = treeSites(plot);
        List<Integer> order = wakeOrder(plot, sites.size());
        int awake = awakeTrees(phase, sites.size());
        for (int k = 0; k < awake; k++) {
            BlockPos origin = sites.get(order.get(k));
            if (level.getBlockState(origin).is(Blocks.COAL_BLOCK)) continue;
            for (BlockPos eye : eyes(plot, origin)) {
                if (level.getBlockState(eye).is(Blocks.SHROOMLIGHT)) continue;
                put(level, eye, Blocks.SHROOMLIGHT.defaultBlockState());
            }
            level.playSound(null, origin, SoundEvents.AZALEA_LEAVES_BREAK, SoundSource.HOSTILE, 1.5F, 0.4F);
            level.sendParticles(ParticleTypes.ANGRY_VILLAGER, origin.getX() + 1.0, origin.getY() + 3.5, origin.getZ() + 1.0, 6, 0.6, 0.4, 0.6, 0.0);
        }
    }

    /** Runtime state of the trap trees of one hut fight. */
    public static final class Forest {
        private static final double REACH = 3.6;
        private final DungeonData.Plot plot;
        private final List<BlockPos> sites;
        private final int[] windup;
        private final int[] cool;
        private final int[] stun;

        public Forest(DungeonData.Plot plot) {
            this.plot = plot;
            this.sites = treeSites(plot);
            this.windup = new int[sites.size()];
            this.cool = new int[sites.size()];
            this.stun = new int[sites.size()];
            java.util.Arrays.fill(windup, -1);
        }

        private boolean awake(ServerLevel level, int i) {
            return level.getBlockState(eyes(plot, sites.get(i))[0]).is(Blocks.SHROOMLIGHT);
        }

        private Vec3 trunk(int i) {
            BlockPos o = sites.get(i);
            return new Vec3(o.getX() + 1.0, o.getY(), o.getZ() + 1.0);
        }

        /** Awake trees lash out with roots at anyone who comes within reach. */
        public void tick(ServerLevel level, LivingEntity hut, int phase) {
            List<ServerPlayer> players = level.getEntitiesOfClass(ServerPlayer.class, hut.getBoundingBox().inflate(40.0, 12.0, 40.0),
                    p -> p.isAlive() && !p.isCreative() && !p.isSpectator());
            for (int i = 0; i < sites.size(); i++) {
                if (stun[i] > 0) {
                    stun[i]--;
                    if (stun[i] % 10 == 0) level.sendParticles(ParticleTypes.SMOKE, trunk(i).x, trunk(i).y + 3.5, trunk(i).z, 4, 0.5, 0.3, 0.5, 0.01);
                    continue;
                }
                if (cool[i] > 0) cool[i]--;
                if (!awake(level, i)) continue;
                Vec3 t = trunk(i);
                if (windup[i] < 0) {
                    if (cool[i] > 0) continue;
                    for (ServerPlayer p : players) {
                        if (Math.hypot(p.getX() - t.x, p.getZ() - t.z) <= REACH && Math.abs(p.getY() - t.y) < 4.0) {
                            windup[i] = 16;
                            level.playSound(null, sites.get(i), SoundEvents.ROOTED_DIRT_BREAK, SoundSource.HOSTILE, 2.0F, 0.5F);
                            break;
                        }
                    }
                    continue;
                }
                windup[i]--;
                if (windup[i] % 4 == 0) {
                    for (ServerPlayer p : players) {
                        if (Math.hypot(p.getX() - t.x, p.getZ() - t.z) <= REACH + 1.0) {
                            level.sendParticles(ParticleTypes.ANGRY_VILLAGER, p.getX(), p.getY() + 0.2, p.getZ(), 2, 0.4, 0.1, 0.4, 0.0);
                        }
                    }
                    level.sendParticles(ParticleTypes.CRIMSON_SPORE, t.x, t.y + 3.5, t.z, 6, 0.8, 0.4, 0.8, 0.02);
                }
                if (windup[i] > 0) continue;
                windup[i] = -1;
                cool[i] = 50;
                DamageSource source = hut.damageSources().mobAttack(hut);
                for (ServerPlayer p : players) {
                    if (Math.hypot(p.getX() - t.x, p.getZ() - t.z) > REACH + 1.0 || Math.abs(p.getY() - t.y) > 4.0) continue;
                    p.hurt(source, 6.0F + phase * 2.5F);
                    p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 3));
                    p.setDeltaMovement(p.getDeltaMovement().add((t.x - p.getX()) * 0.12, 0.35, (t.z - p.getZ()) * 0.12));
                    p.hurtMarked = true;
                    level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.MANGROVE_ROOTS.defaultBlockState()),
                            p.getX(), p.getY() + 0.3, p.getZ(), 30, 0.5, 0.4, 0.5, 0.1);
                }
                level.playSound(null, sites.get(i), SoundEvents.MANGROVE_ROOTS_BREAK, SoundSource.HOSTILE, 2.0F, 0.6F);
            }
        }

        /** A stomp of the hut shakes nearby trees: they go dormant for a while. */
        public void stun(ServerLevel level, Vec3 origin, double radius, int ticks) {
            for (int i = 0; i < sites.size(); i++) {
                Vec3 t = trunk(i);
                if (Math.hypot(t.x - origin.x, t.z - origin.z) <= radius + 1.0 && awake(level, i)) {
                    stun[i] = ticks;
                    windup[i] = -1;
                    level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, t.x, t.y + 3.5, t.z, 8, 0.6, 0.3, 0.6, 0.02);
                }
            }
        }

        /** Fire rays of the hut burn trees they cross: charred trunks stop attacking. */
        public void burn(ServerLevel level, Vec3 origin, double angle, double step, double range) {
            for (int i = 0; i < sites.size(); i++) {
                BlockPos o = sites.get(i);
                if (level.getBlockState(o).is(Blocks.COAL_BLOCK)) continue;
                Vec3 t = trunk(i);
                double dx = t.x - origin.x;
                double dz = t.z - origin.z;
                double dist = Math.hypot(dx, dz);
                if (dist < 1.0 || dist > range) continue;
                double rel = ((Math.atan2(dz, dx) - angle) % step + step) % step;
                if (Math.sin(Math.min(rel, step - rel)) * dist > 1.8) continue;
                burnTree(level, o);
            }
        }
    }

    /** Trunk turns to coal, the canopy above it burns away. */
    public static void burnTree(ServerLevel level, BlockPos origin) {
        for (int dy = 0; dy < 7; dy++) {
            for (int dx = 0; dx < 2; dx++) {
                for (int dz = 0; dz < 2; dz++) put(level, origin.offset(dx, dy, dz), Blocks.COAL_BLOCK.defaultBlockState());
            }
        }
        BlockPos crown = origin.offset(0, 8, 0);
        for (int dx = -3; dx <= 4; dx++) {
            for (int dy = -2; dy <= 3; dy++) {
                for (int dz = -3; dz <= 4; dz++) {
                    BlockPos pos = crown.offset(dx, dy, dz);
                    if (level.getBlockState(pos).is(net.minecraft.tags.BlockTags.LEAVES)) put(level, pos, AIR);
                }
            }
        }
        level.sendParticles(ParticleTypes.FLAME, origin.getX() + 1.0, origin.getY() + 3.0, origin.getZ() + 1.0, 40, 0.6, 2.0, 0.6, 0.04);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, origin.getX() + 1.0, origin.getY() + 6.0, origin.getZ() + 1.0, 30, 1.5, 1.5, 1.5, 0.03);
        level.playSound(null, origin, SoundEvents.GENERIC_BURN, SoundSource.HOSTILE, 2.0F, 0.6F);
    }

    // ---- demon: coffins, bridges, pillars ----

    /** Coffin centres (ground level + 1); the lid sits one block higher. */
    public static List<BlockPos> coffins(DungeonData.Plot plot) {
        BlockPos c = DungeonLayout.arenaCenter(plot);
        List<BlockPos> out = new ArrayList<>();
        for (int k = 0; k < 4; k++) {
            double a = Math.PI / 4.0 + k * Math.PI / 2.0;
            out.add(new BlockPos((int) Math.round(c.getX() + Math.cos(a) * 15.5), c.getY() + 1, (int) Math.round(c.getZ() + Math.sin(a) * 15.5)));
        }
        return out;
    }

    public static List<BlockPos> bonePillars(DungeonData.Plot plot) {
        BlockPos c = DungeonLayout.arenaCenter(plot);
        List<BlockPos> out = new ArrayList<>();
        for (int k = 0; k < 6; k++) {
            double a = Math.toRadians(30 + 60 * k);
            out.add(new BlockPos((int) Math.round(c.getX() + Math.cos(a) * 6.0), c.getY() + 1, (int) Math.round(c.getZ() + Math.sin(a) * 6.0)));
        }
        return out;
    }

    /** Opens a closed coffin and returns where its occupant climbs out, or null when all are open. */
    public static Vec3 openCoffin(ServerLevel level, DungeonData.Plot plot, RandomSource random) {
        List<BlockPos> closed = new ArrayList<>();
        for (BlockPos p : coffins(plot)) if (level.getBlockState(p.above()).is(Blocks.DARK_OAK_SLAB)) closed.add(p);
        if (closed.isEmpty()) return null;
        BlockPos p = closed.get(random.nextInt(closed.size()));
        for (int dx = -1; dx <= 1; dx++) {
            put(level, p.offset(dx, 1, 0), AIR);
            put(level, p.offset(dx, 0, 0), Blocks.SOUL_SOIL.defaultBlockState());
        }
        level.sendParticles(ParticleTypes.SOUL, p.getX() + 0.5, p.getY() + 1.2, p.getZ() + 0.5, 25, 1.0, 0.3, 0.3, 0.05);
        level.playSound(null, p, SoundEvents.WOODEN_TRAPDOOR_OPEN, SoundSource.HOSTILE, 2.0F, 0.5F);
        level.playSound(null, p, SoundEvents.SKELETON_AMBIENT, SoundSource.HOSTILE, 2.0F, 0.5F);
        return new Vec3(p.getX() + 0.5, p.getY() + 1.0, p.getZ() + 0.5);
    }

    private static boolean onBridge(BlockPos c, int x, int z) {
        int dx = x - c.getX();
        int dz = z - c.getZ();
        double r = Math.hypot(dx, dz);
        return r >= DAIS_R - 0.5 && r < MOAT_OUT + 0.5 && (Math.abs(dx) <= 1 || Math.abs(dz) <= 1);
    }

    /** Marks bridges with cracks; dropBridges() later turns the cracked ones to lava. */
    public static void crackBridges(ServerLevel level, DungeonData.Plot plot, int count) {
        BlockPos c = DungeonLayout.arenaCenter(plot);
        List<Integer> dirs = new ArrayList<>(List.of(0, 1, 2, 3));
        Collections.shuffle(dirs, new java.util.Random(plot.seed ^ 0xB41D6EL));
        int[][] axis = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int k = 0; k < Math.min(count, 4); k++) {
            int[] d = axis[dirs.get(k)];
            for (int r = (int) DAIS_R - 1; r <= (int) MOAT_OUT; r++) {
                for (int w = -1; w <= 1; w++) {
                    BlockPos pos = c.offset(d[0] * r - d[1] * w, 0, d[1] * r + d[0] * w);
                    if (!level.getBlockState(pos).isAir() && !level.getBlockState(pos).is(Blocks.LAVA)) {
                        put(level, pos, Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
                        debris(level, pos, Blocks.BLACKSTONE.defaultBlockState(), 2);
                    }
                }
            }
        }
        level.playSound(null, c, SoundEvents.STONE_BREAK, SoundSource.HOSTILE, 3.0F, 0.4F);
    }

    public static void dropBridges(ServerLevel level, DungeonData.Plot plot) {
        BlockPos c = DungeonLayout.arenaCenter(plot);
        int span = (int) MOAT_OUT + 1;
        for (int x = -span; x <= span; x++) {
            for (int z = -span; z <= span; z++) {
                BlockPos pos = c.offset(x, 0, z);
                if (!onBridge(c, pos.getX(), pos.getZ()) || !level.getBlockState(pos).is(Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS)) continue;
                put(level, pos, Blocks.LAVA.defaultBlockState());
                level.sendParticles(ParticleTypes.LAVA, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 4, 0.3, 0.2, 0.3, 0.0);
            }
        }
        level.playSound(null, c, SoundEvents.LAVA_POP, SoundSource.HOSTILE, 3.0F, 0.5F);
    }

    /** Hell burns hotter in the second phase: magma breaks through the outer floor. */
    public static void scorch(ServerLevel level, DungeonData.Plot plot, int count) {
        BlockPos c = DungeonLayout.arenaCenter(plot);
        int half = DungeonLayout.arenaSize(plot) / 2;
        for (int i = 0, tries = 0; i < count && tries < count * 8; tries++) {
            int x = level.random.nextInt(half * 2 + 1) - half;
            int z = level.random.nextInt(half * 2 + 1) - half;
            if (Math.hypot(x, z) < MOAT_OUT + 0.5) continue;
            BlockPos pos = c.offset(x, 0, z);
            if (!level.getBlockState(pos).is(Blocks.NETHERRACK) && !level.getBlockState(pos).is(Blocks.BLACKSTONE)) continue;
            put(level, pos, Blocks.MAGMA_BLOCK.defaultBlockState());
            debris(level, pos, Blocks.MAGMA_BLOCK.defaultBlockState(), 4);
            i++;
        }
    }

    /** The demon smashing down shatters the bone pillars around the impact. */
    public static void shatterPillars(ServerLevel level, DungeonData.Plot plot, Vec3 at, double radius) {
        for (BlockPos p : bonePillars(plot)) {
            if (Math.hypot(p.getX() + 0.5 - at.x, p.getZ() + 0.5 - at.z) > radius) continue;
            boolean any = false;
            for (int dy = 0; dy <= 4; dy++) {
                BlockState s = level.getBlockState(p.above(dy));
                if (s.is(Blocks.BONE_BLOCK) || s.is(Blocks.SKELETON_SKULL)) {
                    put(level, p.above(dy), AIR);
                    any = true;
                }
            }
            if (!any) continue;
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BONE_BLOCK.defaultBlockState()),
                    p.getX() + 0.5, p.getY() + 2.0, p.getZ() + 0.5, 40, 0.5, 1.2, 0.5, 0.2);
            level.playSound(null, p, SoundEvents.BONE_BLOCK_BREAK, SoundSource.HOSTILE, 2.0F, 0.6F);
        }
    }

    // ---- slime: seeping acid ----

    private static int sector(BlockPos c, int x, int z) {
        double a = Math.atan2(z - c.getZ(), x - c.getX()) + Math.PI;
        return Math.min(7, (int) (a / (Math.PI * 2.0) * 8.0));
    }

    /** One more share of the crater floor turns toxic for every broken core. */
    public static void slimeStage(ServerLevel level, DungeonData.Plot plot, int broken) {
        BlockPos c = DungeonLayout.arenaCenter(plot);
        List<Integer> order = new ArrayList<>(List.of(0, 1, 2, 3, 4, 5, 6, 7));
        Collections.shuffle(order, new java.util.Random(plot.seed ^ 0xAC1DL));
        int active = Math.min(7, broken * 2);
        boolean[] on = new boolean[8];
        for (int k = 0; k < active; k++) on[order.get(k)] = true;
        int span = (int) Math.ceil(ACID_OUT);
        for (int x = -span; x <= span; x++) {
            for (int z = -span; z <= span; z++) {
                double r = Math.hypot(x, z);
                if (r < ACID_IN || r > ACID_OUT) continue;
                BlockPos pos = c.offset(x, 0, z);
                if (!on[sector(c, pos.getX(), pos.getZ())] || level.getBlockState(pos).is(Blocks.SLIME_BLOCK) || level.getBlockState(pos).is(Blocks.LIME_CONCRETE)) continue;
                put(level, pos, Blocks.LIME_CONCRETE.defaultBlockState());
                if (level.random.nextInt(3) == 0) level.sendParticles(ParticleTypes.ITEM_SLIME, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 3, 0.3, 0.2, 0.3, 0.02);
            }
        }
        level.playSound(null, c, SoundEvents.SLIME_SQUISH, SoundSource.HOSTILE, 3.0F, 0.4F);
    }

    /** Anyone standing on seeped floor is poisoned. */
    public static void acidFloor(ServerLevel level, LivingEntity boss, float damage) {
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, boss.getBoundingBox().inflate(24.0, 8.0, 24.0),
                pl -> pl.isAlive() && !pl.isCreative() && !pl.isSpectator() && pl.onGround())) {
            if (!level.getBlockState(p.blockPosition().below()).is(Blocks.LIME_CONCRETE)) continue;
            p.hurt(boss.damageSources().mobAttack(boss), damage);
            p.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 1));
            level.sendParticles(ParticleTypes.ITEM_SLIME, p.getX(), p.getY() + 0.2, p.getZ(), 6, 0.3, 0.1, 0.3, 0.02);
        }
    }

    // ---- cosmic hunter: spaceship emergency red alert & anti-gravity levitation panels ----

    /** Centres of the four 5x5 anti-gravity panels on the cruiser deck. */
    public static List<BlockPos> gravPanels(DungeonData.Plot plot) {
        BlockPos c = DungeonLayout.arenaCenter(plot);
        return List.of(c.offset(-8, 0, -8), c.offset(8, 0, -8), c.offset(-8, 0, 8), c.offset(8, 0, 8));
    }

    /** Switches cruiser lighting from cyan to emergency red alert at 50% boss HP. */
    public static void shipAlert(ServerLevel level, DungeonData.Plot plot) {
        BlockPos c = DungeonLayout.arenaCenter(plot);
        int half = DungeonLayout.arenaSize(plot) / 2;
        int floor = DungeonLayout.arenaFloor(plot);
        int top = floor + DungeonLayout.arenaHeight(plot);
        BlockState red = Blocks.RED_STAINED_GLASS.defaultBlockState();
        for (int x = c.getX() - half - 1; x <= c.getX() + half + 1; x++) {
            for (int z = c.getZ() - half - 1; z <= c.getZ() + half + 1; z++) {
                for (int y = floor + 1; y <= top; y++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    if (level.getBlockState(pos).is(Blocks.LIGHT_BLUE_STAINED_GLASS)) put(level, pos, red);
                }
            }
        }
        level.playSound(null, c, SoundEvents.BEACON_DEACTIVATE, SoundSource.HOSTILE, 3.0F, 0.5F);
        level.playSound(null, c, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 1.5F, 0.6F);
    }

    /** Runtime controller for the four deck gravity panels: warns, then disables gravity (Levitation) above active pads. */
    public static final class ShipGravity {
        private static final int WARN_TICKS = 30;
        private static final int ACTIVE_TICKS = 70;
        private final List<BlockPos> panels;
        private final int[] active = {-1, -1};
        private int timer = 90;
        private int phase; // 0 = idle, 1 = warning, 2 = active

        public ShipGravity(DungeonData.Plot plot) {
            this.panels = gravPanels(plot);
        }

        private void paint(ServerLevel level, int index, BlockState glass) {
            if (index < 0 || index >= panels.size()) return;
            BlockPos p = panels.get(index);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos cell = p.offset(dx, 0, dz);
                    BlockState cur = level.getBlockState(cell);
                    if (cur.is(Blocks.GRAY_STAINED_GLASS) || cur.is(Blocks.CYAN_STAINED_GLASS) || cur.is(Blocks.MAGENTA_STAINED_GLASS)) {
                        put(level, cell, glass);
                    }
                }
            }
        }

        public void deactivateAll(ServerLevel level) {
            for (int i = 0; i < panels.size(); i++) paint(level, i, Blocks.GRAY_STAINED_GLASS.defaultBlockState());
            active[0] = -1;
            active[1] = -1;
            phase = 0;
        }

        public void tick(ServerLevel level, LivingEntity boss, boolean enraged) {
            if (--timer <= 0) {
                if (phase == 0) {
                    int first = level.random.nextInt(panels.size());
                    active[0] = first;
                    active[1] = enraged ? (first + 1 + level.random.nextInt(panels.size() - 1)) % panels.size() : -1;
                    for (int idx : active) {
                        if (idx < 0) continue;
                        paint(level, idx, Blocks.CYAN_STAINED_GLASS.defaultBlockState());
                        level.playSound(null, panels.get(idx), SoundEvents.BEACON_POWER_SELECT, SoundSource.HOSTILE, 1.4F, 1.5F);
                    }
                    phase = 1;
                    timer = WARN_TICKS;
                } else if (phase == 1) {
                    for (int idx : active) {
                        if (idx < 0) continue;
                        paint(level, idx, Blocks.MAGENTA_STAINED_GLASS.defaultBlockState());
                        level.playSound(null, panels.get(idx), SoundEvents.BEACON_AMBIENT, SoundSource.HOSTILE, 1.8F, 1.4F);
                    }
                    phase = 2;
                    timer = ACTIVE_TICKS;
                } else {
                    deactivateAll(level);
                    timer = enraged ? 45 : 85;
                }
            }

            if (phase == 1 && timer % 5 == 0) {
                for (int idx : active) {
                    if (idx < 0) continue;
                    BlockPos p = panels.get(idx);
                    level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX() + 0.5, p.getY() + 1.15, p.getZ() + 0.5, 8, 1.2, 0.1, 1.2, 0.04);
                }
            } else if (phase == 2) {
                boolean emit = timer % 3 == 0;
                boolean lift = timer % 5 == 0;
                for (int idx : active) {
                    if (idx < 0) continue;
                    BlockPos p = panels.get(idx);
                    if (emit) {
                        level.sendParticles(ParticleTypes.END_ROD, p.getX() + 0.5, p.getY() + 1.2, p.getZ() + 0.5, 4, 1.1, 0.2, 1.1, 0.12);
                        level.sendParticles(ParticleTypes.REVERSE_PORTAL, p.getX() + 0.5, p.getY() + 2.5, p.getZ() + 0.5, 4, 1.1, 1.4, 1.1, 0.05);
                    }
                    if (lift) {
                        net.minecraft.world.phys.AABB column = new net.minecraft.world.phys.AABB(
                                p.getX() - 1.5, p.getY() + 0.5, p.getZ() - 1.5,
                                p.getX() + 2.5, p.getY() + 7.5, p.getZ() + 2.5);
                        for (ServerPlayer pl : level.getEntitiesOfClass(ServerPlayer.class, column,
                                q -> q.isAlive() && !q.isCreative() && !q.isSpectator())) {
                            pl.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 40, 1, false, true));
                            if (pl.getDeltaMovement().y < 0.28) {
                                pl.setDeltaMovement(pl.getDeltaMovement().x, 0.28, pl.getDeltaMovement().z);
                                pl.hurtMarked = true;
                            }
                        }
                    }
                }
            }
        }
    }
}
