package io.github.derthworks.lockchest;

import java.util.Iterator;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Openable;
import org.bukkit.block.data.Rotatable;
import org.bukkit.block.data.type.Chest;
import org.bukkit.block.data.type.Door;
import org.bukkit.block.data.type.WallSign;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockDispenseEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.SignChangeEvent;
import org.bukkit.event.entity.EntityBreakDoorEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

final class LockListener implements Listener {
    private final LockChest plugin;
    private final Locks locks;
    private final Blocks blocks;

    LockListener(LockChest plugin) {
        this.plugin = plugin;
        this.locks = plugin.locks();
        this.blocks = plugin.blocks();
    }

    // Access

    @EventHandler(priority = EventPriority.LOW)
    public void onUse(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getHand() != EquipmentSlot.HAND) return;
        Block block = event.getClickedBlock();
        if (block == null || !blocks.lockable(block.getType())) return;
        Player player = event.getPlayer();
        if (!allowed(player, block)) {
            event.setCancelled(true);
            deny(player);
            return;
        }
        if (event.useInteractedBlock() != Event.Result.DENY && !player.isSneaking() && block.getBlockData() instanceof Door) {
            Lock lock = locks.at(block);
            if (lock != null) syncDoubleDoor(block);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onOpen(InventoryOpenEvent event) {
        if (!(event.getPlayer() instanceof Player player)) return;
        Location at = event.getInventory().getLocation();
        if (at == null || at.getWorld() == null) return;
        Block block = at.getBlock();
        if (blocks.lockable(block.getType()) && !allowed(player, block)) {
            event.setCancelled(true);
            deny(player);
        }
    }

    private boolean allowed(Player player, Block block) {
        if (!locks.ready()) return player.hasPermission("lockchest.bypass") || !locks.markedOn(block);
        Lock lock = locks.at(block);
        return lock == null || locks.canUse(player, lock, block);
    }

    // The other door of a double door opens and closes with this one.
    private void syncDoubleDoor(Block clicked) {
        Block bottom = ((Door) clicked.getBlockData()).getHalf() == Bisected.Half.TOP ? clicked.getRelative(BlockFace.DOWN) : clicked;
        Block pair = Blocks.pairedDoor(bottom);
        if (pair == null || bottom.getType() == Material.IRON_DOOR) return;
        plugin.tasks().region(bottom.getLocation(), () -> {
            if (!(bottom.getBlockData() instanceof Openable mine) || !(pair.getBlockData() instanceof Openable other)) return;
            if (other.isOpen() != mine.isOpen()) {
                other.setOpen(mine.isOpen());
                pair.setBlockData(other);
            }
        }, 1);
    }

    // Locking: right-click a lockable block with a sign

    @EventHandler(priority = EventPriority.HIGH)
    public void onSign(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getHand() != EquipmentSlot.HAND) return;
        if (event.useInteractedBlock() == Event.Result.DENY || !holdingSign(event)) return;
        Player player = event.getPlayer();
        Block clicked = event.getClickedBlock();
        BlockFace face = event.getBlockFace();
        if (clicked == null || player.isSneaking() || face == BlockFace.DOWN || !blocks.lockable(clicked.getType())) return;
        if (!player.hasPermission("lockchest.use") || plugin.hooks().isShop(clicked.getLocation())) return;
        Block target = clicked.getRelative(face);
        if (!target.getType().isAir()) return;
        event.setCancelled(true);

        if (!locks.ready()) {
            plugin.messages().send(player, "storage-offline");
            return;
        }
        if (locks.at(clicked) != null) {
            plugin.messages().send(player, "already-locked");
            return;
        }
        int limit = limit(player);
        if (limit >= 0) {
            int owned = locks.owned(player.getUniqueId());
            if (owned >= limit) {
                plugin.messages().send(player, "limit-reached", owned, limit);
                return;
            }
        }

        ItemStack hand = player.getInventory().getItemInMainHand();
        BlockData data;
        if (face == BlockFace.UP) {
            data = Bukkit.createBlockData(hand.getType());
            if (data instanceof Rotatable rotatable) rotatable.setRotation(Blocks.facing(player.getLocation().getYaw()));
        } else {
            data = Bukkit.createBlockData(Blocks.wallSign(hand.getType()));
            if (data instanceof WallSign wall) wall.setFacing(face);
        }
        // Placed like a normal block, so protection plugins (WorldGuard, Towny, GriefPrevention...) can say no.
        BlockState before = target.getState();
        target.setBlockData(data, false);
        BlockPlaceEvent place = new BlockPlaceEvent(target, before, clicked, hand, player, true, EquipmentSlot.HAND);
        Bukkit.getPluginManager().callEvent(place);
        if (place.isCancelled() || !place.canBuild()) {
            before.update(true, false);
            plugin.messages().send(player, "no-build");
            return;
        }

        boolean paid = player.getGameMode() != GameMode.CREATIVE;
        if (paid) {
            if (hand.getAmount() > 1) hand.setAmount(hand.getAmount() - 1);
            else player.getInventory().setItemInMainHand(null);
        }
        Lock lock = new Lock(BlockKey.of(target), player.getUniqueId(), player.getName(), paid, System.currentTimeMillis());
        locks.add(lock);
        locks.render(target, lock);
        plugin.messages().send(player, "locked");
        sound(player, 1.0f);
    }

    private boolean holdingSign(PlayerInteractEvent event) {
        ItemStack item = event.getItem();
        return item != null && Blocks.isSignItem(item.getType());
    }

    // lockchest.limit.<n>, the highest wins. No limit permission means no limit.
    static int limit(Player player) {
        if (player.hasPermission("lockchest.limit.*") || player.hasPermission("lockchest.admin")) return -1;
        int best = -1;
        for (var info : player.getEffectivePermissions()) {
            String perm = info.getPermission();
            if (!info.getValue() || !perm.startsWith("lockchest.limit.")) continue;
            try {
                best = Math.max(best, Integer.parseInt(perm.substring(16)));
            } catch (NumberFormatException ignored) {
            }
        }
        return best;
    }

    // Breaking

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        Player player = event.getPlayer();
        if (!locks.ready()) {
            boolean guarded = locks.marked(block) || (blocks.lockable(block.getType()) && locks.markedOn(block));
            if (guarded && !player.hasPermission("lockchest.admin")) {
                event.setCancelled(true);
                plugin.messages().send(player, "storage-offline");
            }
            return;
        }
        Lock lock = Blocks.isSign(block.getType()) ? locks.bySign(block) : blocks.lockable(block.getType()) ? locks.at(block) : null;
        if (lock == null) return;
        Block protectedBlock = Blocks.isSign(block.getType()) ? Blocks.protectedBy(block) : block;
        if (protectedBlock == null || !locks.canManage(player, lock, protectedBlock)) {
            event.setCancelled(true);
            deny(player);
            return;
        }
        if (Blocks.isSign(block.getType()) && !lock.paid()) event.setDropItems(false);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBroken(BlockBreakEvent event) {
        if (!locks.ready()) return;
        Block block = event.getBlock();
        if (Blocks.isSign(block.getType())) {
            Lock lock = locks.bySign(block);
            if (lock != null) locks.remove(lock);
            return;
        }
        if (!blocks.lockable(block.getType())) return;
        List<Block> gone = block.getBlockData() instanceof Door ? doorHalves(block) : List.of(block);
        for (Block part : gone) {
            for (Block sign : Blocks.signsOn(part)) {
                Lock lock = locks.bySign(sign);
                if (lock == null) continue;
                // The sign pops off by itself and drops once. A sign that was never paid for is removed first.
                if (!lock.paid()) sign.setType(Material.AIR, false);
                locks.remove(lock);
            }
        }
    }

    private static List<Block> doorHalves(Block door) {
        Block bottom = ((Door) door.getBlockData()).getHalf() == Bisected.Half.TOP ? door.getRelative(BlockFace.DOWN) : door;
        return List.of(bottom, bottom.getRelative(BlockFace.UP));
    }

    // A chest placed next to a locked one would join it.
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        Block block = event.getBlockPlaced();
        if (!(block.getBlockData() instanceof Chest chest) || chest.getType() == Chest.Type.SINGLE || !locks.ready()) return;
        Lock lock = locks.at(block);
        if (lock != null && !locks.canUse(event.getPlayer(), lock, block)) {
            event.setCancelled(true);
            deny(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onSignEdit(SignChangeEvent event) {
        Block block = event.getBlock();
        if (locks.bySign(block) != null || (!locks.ready() && locks.marked(block))) event.setCancelled(true);
    }

    // World damage: explosions, fire, pistons, zombies, withers

    private boolean guarded(Block block) {
        Material type = block.getType();
        if (!locks.ready()) return locks.marked(block) || (blocks.lockable(type) && locks.markedOn(block));
        if (Blocks.isSign(type)) return locks.bySign(block) != null;
        return blocks.lockable(type) && locks.at(block) != null;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent event) {
        strip(event.blockList());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onExplode(BlockExplodeEvent event) {
        strip(event.blockList());
    }

    private void strip(List<Block> list) {
        if (locks.size() == 0 && locks.ready()) return;
        for (Iterator<Block> it = list.iterator(); it.hasNext(); ) if (guarded(it.next())) it.remove();
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBurn(BlockBurnEvent event) {
        if (guarded(event.getBlock())) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPush(BlockPistonExtendEvent event) {
        for (Block block : event.getBlocks()) if (guarded(block)) {
            event.setCancelled(true);
            return;
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPull(BlockPistonRetractEvent event) {
        for (Block block : event.getBlocks()) if (guarded(block)) {
            event.setCancelled(true);
            return;
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDoorBreak(EntityBreakDoorEvent event) {
        if (guarded(event.getBlock())) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityChange(EntityChangeBlockEvent event) {
        if (!(event.getEntity() instanceof Player) && guarded(event.getBlock())) event.setCancelled(true);
    }

    // Hoppers and redstone

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHopper(InventoryMoveItemEvent event) {
        if (!plugin.getConfig().getBoolean("hopper-protection", true) || (locks.ready() && locks.size() == 0)) return;
        Location from = event.getSource().getLocation();
        if (from == null || from.getWorld() == null) return;
        Block source = from.getBlock();
        if (!blocks.lockable(source.getType())) return;
        if (!locks.ready()) {
            if (locks.markedOn(source)) event.setCancelled(true);
            return;
        }
        Lock lock = locks.at(source);
        if (lock == null) return;
        Location to = event.getDestination().getLocation();
        Lock target = to == null || to.getWorld() == null ? null : locks.at(to.getBlock());
        if (target == null || !lock.canUse(target.owner())) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDispense(BlockDispenseEvent event) {
        if (!plugin.getConfig().getBoolean("hopper-protection", true)) return;
        Block block = event.getBlock();
        if (block.getType() == Material.DROPPER && guarded(block)) event.setCancelled(true);
    }

    private void deny(Player player) {
        plugin.messages().send(player, "locked-by-other");
        sound(player, 0.8f);
    }

    private void sound(Player player, float pitch) {
        if (plugin.getConfig().getBoolean("sounds", true)) player.playSound(player.getLocation(), Sound.BLOCK_CHEST_LOCKED, 1.0f, pitch);
    }
}
