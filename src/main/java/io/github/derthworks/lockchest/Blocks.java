package io.github.derthworks.lockchest;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Chest;
import org.bukkit.block.data.type.Door;
import org.bukkit.block.data.type.WallSign;

// Which blocks can be locked and how signs, chests and doors fit together. No world state is kept here.
public final class Blocks {
    private static final BlockFace[] SIDES = {BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST};
    private volatile Set<Material> lockable = EnumSet.noneOf(Material.class);

    public void load(List<String> ids, Logger log) {
        Set<Material> found = EnumSet.noneOf(Material.class);
        for (String id : ids) {
            Pattern pattern = pattern(id);
            int before = found.size();
            for (Material m : Material.values()) {
                if (m.isBlock() && !m.isLegacy() && pattern.matcher(m.name()).matches()) found.add(m);
            }
            if (found.size() == before && !id.contains("*")) log.warning("lockable: \"" + id + "\" is not a block on this server, skipped.");
        }
        lockable = found;
    }

    public boolean lockable(Material m) {
        return lockable.contains(m);
    }

    public int count() {
        return lockable.size();
    }

    // "minecraft:beacon", "BEACON" and "*_door" all work.
    static Pattern pattern(String id) {
        String clean = id.trim().toUpperCase(Locale.ROOT);
        if (clean.startsWith("MINECRAFT:")) clean = clean.substring(10);
        StringBuilder regex = new StringBuilder();
        for (String part : clean.split("\\*", -1)) {
            if (regex.length() > 0) regex.append(".*");
            regex.append(Pattern.quote(part));
        }
        return Pattern.compile(regex.toString());
    }

    // Wall and standing signs. Hanging signs are left out.
    public static boolean isSign(Material m) {
        String name = m.name();
        return name.endsWith("_SIGN") && !name.contains("HANGING");
    }

    public static boolean isSignItem(Material m) {
        return isSign(m) && !m.name().contains("_WALL_");
    }

    public static Material wallSign(Material item) {
        Material wall = Material.getMaterial(item.name().replace("_SIGN", "_WALL_SIGN"));
        return wall == null ? Material.OAK_WALL_SIGN : wall;
    }

    public static Material signItem(Material block) {
        Material item = Material.getMaterial(block.name().replace("_WALL_SIGN", "_SIGN"));
        return item == null ? Material.OAK_SIGN : item;
    }

    // The block a sign is attached to or standing on.
    public static Block protectedBy(Block sign) {
        BlockData data = sign.getBlockData();
        if (data instanceof WallSign wall) return sign.getRelative(wall.getFacing().getOppositeFace());
        if (data instanceof org.bukkit.block.data.type.Sign) return sign.getRelative(BlockFace.DOWN);
        return null;
    }

    // Lock signs that can belong to this one block: wall signs on its sides and a sign on top.
    public static List<Block> signsOn(Block part) {
        List<Block> signs = new ArrayList<>(2);
        for (BlockFace face : SIDES) {
            Block side = part.getRelative(face);
            if (isSign(side.getType()) && side.getBlockData() instanceof WallSign wall && wall.getFacing() == face) signs.add(side);
        }
        Block above = part.getRelative(BlockFace.UP);
        if (isSign(above.getType()) && above.getBlockData() instanceof org.bukkit.block.data.type.Sign) signs.add(above);
        return signs;
    }

    // Every block one lock covers: both halves of a double chest, a door and the door next to it.
    public static List<Block> parts(Block block) {
        List<Block> parts = new ArrayList<>(4);
        parts.add(block);
        BlockData data = block.getBlockData();
        if (data instanceof Chest chest && chest.getType() != Chest.Type.SINGLE) {
            parts.add(block.getRelative(chest.getType() == Chest.Type.LEFT ? clockwise(chest.getFacing()) : counterClockwise(chest.getFacing())));
        } else if (data instanceof Door door) {
            Block bottom = door.getHalf() == Bisected.Half.TOP ? block.getRelative(BlockFace.DOWN) : block;
            if (!bottom.equals(block)) parts.add(bottom);
            else parts.add(block.getRelative(BlockFace.UP));
            Block pair = pairedDoor(bottom);
            if (pair != null) {
                parts.add(pair);
                parts.add(pair.getRelative(BlockFace.UP));
            }
        }
        return parts;
    }

    // The other door of a double door: same facing, hinge on the other side.
    public static Block pairedDoor(Block bottom) {
        if (!(bottom.getBlockData() instanceof Door door)) return null;
        BlockFace toward = door.getHinge() == Door.Hinge.LEFT ? clockwise(door.getFacing()) : counterClockwise(door.getFacing());
        Block other = bottom.getRelative(toward);
        if (other.getType() == bottom.getType() && other.getBlockData() instanceof Door pair
                && pair.getHalf() == Bisected.Half.BOTTOM && pair.getFacing() == door.getFacing() && pair.getHinge() != door.getHinge()) {
            return other;
        }
        return null;
    }

    static BlockFace clockwise(BlockFace face) {
        return switch (face) {
            case NORTH -> BlockFace.EAST;
            case EAST -> BlockFace.SOUTH;
            case SOUTH -> BlockFace.WEST;
            case WEST -> BlockFace.NORTH;
            default -> face;
        };
    }

    static BlockFace counterClockwise(BlockFace face) {
        return switch (face) {
            case NORTH -> BlockFace.WEST;
            case WEST -> BlockFace.SOUTH;
            case SOUTH -> BlockFace.EAST;
            case EAST -> BlockFace.NORTH;
            default -> face;
        };
    }

    // Standing sign rotation that faces the player.
    static BlockFace facing(float yaw) {
        BlockFace[] order = {BlockFace.SOUTH, BlockFace.SOUTH_SOUTH_WEST, BlockFace.SOUTH_WEST, BlockFace.WEST_SOUTH_WEST,
                BlockFace.WEST, BlockFace.WEST_NORTH_WEST, BlockFace.NORTH_WEST, BlockFace.NORTH_NORTH_WEST,
                BlockFace.NORTH, BlockFace.NORTH_NORTH_EAST, BlockFace.NORTH_EAST, BlockFace.EAST_NORTH_EAST,
                BlockFace.EAST, BlockFace.EAST_SOUTH_EAST, BlockFace.SOUTH_EAST, BlockFace.SOUTH_SOUTH_EAST};
        return order[Math.round((yaw + 180f) / 22.5f) & 15];
    }
}
