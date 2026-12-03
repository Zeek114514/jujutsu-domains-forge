package dev.unlimitedvoid.server;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class StationLayout {
    static final int FLOOR = 64;
    static final int ENTRANCE = 7;
    static final int GATE = 27;
    static final int BOARDING = 36;
    static final int END = 81;
    static final int MIN_X = -15;
    static final int MAX_X = 15;
    static final int MIN_Z = -2;
    static final int MAX_Z = 83;

    final ServerLevel level;
    final int center;
    final AABB bounds;
    private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

    StationLayout(ServerLevel level, int slot) {
        this.level = level;
        center = slot * 1024;
        bounds = new AABB(center + MIN_X, 57, MIN_Z, center + MAX_X + 1, 78, MAX_Z + 1);
    }

    Vec3 at(int x, int z) {
        return new Vec3(center + x + .5, FLOOR + 1, z + .5);
    }

    void reset() {
        clear();
        buildStation();
    }

    private void clear() {
        for (int x = (center + MIN_X) >> 4; x <= (center + MAX_X) >> 4; x++) {
            for (int z = MIN_Z >> 4; z <= MAX_Z >> 4; z++) level.getChunk(x, z);
        }
        clearEntities();
        fill(MIN_X, 58, MIN_Z, MAX_X, 76, MAX_Z, Blocks.AIR);
    }

    private void buildStation() {
        fill(-14, 60, 0, 14, 60, END, Blocks.BEDROCK);
        fill(-14, 63, 0, 14, FLOOR, END, Blocks.POLISHED_DEEPSLATE);
        fill(-13, FLOOR, 1, 13, FLOOR, GATE, Blocks.SMOOTH_STONE);
        fill(-3, FLOOR, GATE + 1, 9, FLOOR, END - 1, Blocks.POLISHED_ANDESITE);
        fill(-3, FLOOR, GATE + 1, -3, FLOOR, END - 1, Blocks.YELLOW_TERRACOTTA);
        fill(10, FLOOR, 56, 13, FLOOR, END - 1, Blocks.STONE_BRICKS);
        fill(-10, FLOOR, GATE + 1, -4, FLOOR, END - 1, Blocks.COBBLED_DEEPSLATE);

        for (int side : new int[]{-14,14}) {
            fill(side, FLOOR + 1, 0, side, 73, END, Blocks.DEEPSLATE_BRICKS);
            fill(side, 67, 1, side, 67, END - 1, Blocks.LIGHT_GRAY_TERRACOTTA);
            fill(side, 71, 1, side, 71, END - 1, Blocks.CYAN_TERRACOTTA);
        }
        fill(-13, FLOOR + 1, 0, 13, 73, 0, Blocks.DEEPSLATE_BRICKS);
        fill(-13, FLOOR + 1, END, 13, 73, END, Blocks.DEEPSLATE_BRICKS);
        fill(-14, 74, 0, 14, 74, END, Blocks.DEEPSLATE_TILES);
        for (int z = 4; z < END; z += 8) {
            fill(-13, 72, z, 13, 72, z, Blocks.POLISHED_DEEPSLATE);
            fill(0, 71, z, 3, 71, z, Blocks.SEA_LANTERN);
            fill(-5, 71, z, -4, 71, z, Blocks.SEA_LANTERN);
            fill(12, 70, z, 12, 70, z, Blocks.SHROOMLIGHT);
        }

        concourse();
        platform();
        train();
        anchor(-7, 49);
        anchor(11, 69);
    }

    void resetVault() {
        buildTrialHall();
        fill(-8, 65, 26, 8, 71, 26, Blocks.DEEPSLATE_BRICKS);
        set(0, 65, 23, Blocks.LODESTONE.defaultBlockState());
        sealVault(false);
    }

    void resetSoulTrial() {
        buildTrialHall();
        fill(-8, 64, 13, 8, 64, 24, Blocks.POLISHED_DEEPSLATE);
        for (int x : new int[]{-5, 0, 5}) {
            fill(x - 1, 64, 17, x + 1, 64, 19, Blocks.CHISELED_DEEPSLATE);
            set(x, 64, 18, Blocks.LODESTONE.defaultBlockState());
            set(x, 69, 21, Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState());
        }
    }

    private void buildTrialHall() {
        clear();
        fill(-9, 63, 2, 9, 64, 33, Blocks.POLISHED_BLACKSTONE_BRICKS);
        fill(-2, 64, 3, 2, 64, 27, Blocks.POLISHED_DEEPSLATE);
        for (int side : new int[]{-9, 9}) {
            fill(side, 65, 2, side, 71, 33, Blocks.DEEPSLATE_TILES);
            fill(side, 68, 3, side, 68, 32, Blocks.WAXED_CUT_COPPER);
            for (int z : new int[]{7, 13, 19, 25, 31}) {
                int column = side > 0 ? 6 : -6;
                fill(column, 65, z, column, 69, z, Blocks.CHISELED_POLISHED_BLACKSTONE);
                set(column, 70, z, Blocks.OCHRE_FROGLIGHT.defaultBlockState());
            }
        }
        fill(-9, 65, 2, 9, 71, 2, Blocks.DEEPSLATE_TILES);
        fill(-9, 65, 33, 9, 71, 33, Blocks.DEEPSLATE_TILES);
        fill(-9, 72, 2, 9, 72, 33, Blocks.POLISHED_BLACKSTONE);
        for (int z : new int[]{7, 15, 22, 30}) {
            fill(-8, 71, z, 8, 71, z, Blocks.POLISHED_BLACKSTONE_BRICKS);
            fill(-2, 71, z, 2, 71, z, Blocks.SEA_LANTERN);
        }
    }

    BlockPos vaultSeal() { return BlockPos.containing(at(0, 23)); }

    void sealVault(boolean released) {
        fill(-2, 65, 26, 2, 69, 26, released ? Blocks.AIR : Blocks.TINTED_GLASS);
        set(0, 66, 23, (released ? Blocks.AIR : Blocks.CRYING_OBSIDIAN).defaultBlockState());
    }

    private void concourse() {
        fill(-12, FLOOR + 1, 4, -8, 67, 9, Blocks.CUT_COPPER);
        fill(-11, 66, 4, -9, 66, 4, Blocks.TINTED_GLASS);
        fill(8, FLOOR + 1, 5, 12, 65, 5, Blocks.STONE_BRICKS);
        fill(8, 66, 5, 12, 66, 5, Blocks.GRAY_CARPET);
        fill(-9, 69, 14, 9, 69, 14, Blocks.CYAN_TERRACOTTA);
        fill(-3, 69, 14, 3, 69, 14, Blocks.SEA_LANTERN);
        for (int x = -10; x <= 10; x += 4) {
            set(x, FLOOR + 1, 15, Blocks.POLISHED_ANDESITE.defaultBlockState());
            set(x, FLOOR + 2, 15, Blocks.REDSTONE_TORCH.defaultBlockState());
        }
        for (int x : new int[]{-11, 11}) {
            fill(x, 65, 20, x, 71, 20, Blocks.WHITE_CONCRETE);
            fill(x, 65, 25, x, 71, 25, Blocks.WHITE_CONCRETE);
        }
        fill(-13, 69, 26, 13, 69, 26, Blocks.CYAN_TERRACOTTA);
    }

    private void platform() {
        for (int z = GATE + 1; z < END; z++) {
            set(-10, FLOOR, z, Blocks.DEEPSLATE_TILES.defaultBlockState());
            if (z % 2 == 0) fill(-9, FLOOR, z, -5, FLOOR, z, Blocks.DARK_OAK_PLANKS);
            set(-9, FLOOR + 1, z, Blocks.RAIL.defaultBlockState());
            set(-5, FLOOR + 1, z, Blocks.RAIL.defaultBlockState());
        }
        for (int z : new int[]{32, 43, 55, 70}) {
            fill(6, 65, z, 6, 71, z, Blocks.WHITE_TERRACOTTA);
            set(6, 67, z, Blocks.CYAN_TERRACOTTA.defaultBlockState());
            for (int i = 1; i <= 2; i++) set(7, 65, z + i,
                    Blocks.POLISHED_ANDESITE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST));
        }
        fill(9, 65, 56, 9, 70, 79, Blocks.DEEPSLATE_BRICKS);
        fill(9, 65, 60, 9, 67, 62, Blocks.AIR);
        fill(9, 65, 73, 9, 67, 75, Blocks.AIR);
        fill(10, 68, 58, 13, 68, 58, Blocks.TINTED_GLASS);
        fill(10, 68, 78, 13, 68, 78, Blocks.TINTED_GLASS);
        for (int z = 59; z <= 77; z += 3) {
            set(13, 65, z, Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState());
            set(12, 68, z, Blocks.REDSTONE_LAMP.defaultBlockState());
        }
    }

    private void train() {
        fill(-10, 64, 33, -4, 64, 63, Blocks.LIGHT_GRAY_CONCRETE);
        fill(-10, 65, 33, -4, 65, 63, Blocks.AIR);
        for (int side : new int[]{-10, -4}) {
            fill(side, 65, 33, side, 68, 63, Blocks.LIGHT_GRAY_CONCRETE);
            fill(side, 65, 34, side, 65, 62, Blocks.RED_TERRACOTTA);
            for (int z = 35; z < 62; z += 4) fill(side, 67, z, side, 67, z + 1, Blocks.GRAY_STAINED_GLASS);
        }
        fill(-10, 69, 33, -4, 69, 63, Blocks.SMOOTH_STONE);
        fill(-9, 65, 33, -5, 68, 33, Blocks.LIGHT_GRAY_CONCRETE);
        fill(-9, 65, 63, -5, 68, 63, Blocks.LIGHT_GRAY_CONCRETE);
        for (int door : new int[]{36, 48, 60}) {
            fill(-4, 65, door, -4, 67, door + 1, Blocks.AIR);
            fill(-8, 68, door, -6, 68, door, Blocks.SEA_LANTERN);
            for (int z = door + 3; z <= door + 5 && z < 62; z++) set(-9, 65, z,
                    Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.WEST));
        }
        set(-9, 66, 33, Blocks.RED_STAINED_GLASS.defaultBlockState());
        set(-5, 66, 33, Blocks.RED_STAINED_GLASS.defaultBlockState());
    }

    private void anchor(int x, int z) {
        set(x, 65, z, Blocks.CRYING_OBSIDIAN.defaultBlockState());
        set(x, 66, z, Blocks.AMETHYST_BLOCK.defaultBlockState());
    }

    void activateAnchor(int x, int z) {
        set(x, 66, z, Blocks.AIR.defaultBlockState());
        set(x, 65, z, Blocks.SMOOTH_BASALT.defaultBlockState());
    }

    void curtain(boolean closed) {
        fill(-13, 65, GATE, 13, 73, GATE, closed ? Blocks.BLACK_STAINED_GLASS : Blocks.AIR);
    }

    void clearEntities() {
        for (Entity entity : level.getEntities((Entity) null, bounds.inflate(16), e -> !(e instanceof Player))) {
            entity.discard();
        }
    }

    private void fill(int x0, int y0, int z0, int x1, int y1, int z1, Block block) {
        BlockState state = block.defaultBlockState();
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
            for (int y = y0; y <= y1; y++) set(x, y, z, state);
        }
    }

    private void set(int x, int y, int z, BlockState state) {
        cursor.set(center + x, y, z);
        if (level.getBlockState(cursor) != state) level.setBlock(cursor, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }
}
