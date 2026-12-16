package io.github.derthworks.lockchest;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

final class LockCommand implements TabExecutor {
    private static final List<String> PLAYER = List.of("add", "remove", "info", "unlock", "transfer", "list", "help");
    private static final List<String> ADMIN = List.of("reload", "cleanup");
    private final LockChest plugin;
    private final Locks locks;
    private final Messages msg;

    LockCommand(LockChest plugin) {
        this.plugin = plugin;
        this.locks = plugin.locks();
        this.msg = plugin.messages();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "help" : args[0].toLowerCase(Locale.ROOT);
        if (ADMIN.contains(sub)) {
            if (!sender.hasPermission("lockchest.admin")) {
                msg.send(sender, "no-permission");
                return true;
            }
            if (sub.equals("reload")) {
                plugin.reload();
                msg.send(sender, "reloaded");
            } else {
                cleanup(sender, args.length > 1 && args[1].equalsIgnoreCase("confirm"));
            }
            return true;
        }
        if (sub.equals("help") || !PLAYER.contains(sub)) {
            help(sender, label);
            return true;
        }
        if (!(sender instanceof Player player)) {
            msg.send(sender, "players-only");
            return true;
        }
        if (!locks.ready()) {
            msg.send(player, "storage-offline");
            return true;
        }
        if (sub.equals("list")) {
            int limit = LockListener.limit(player);
            msg.send(player, "list", locks.owned(player.getUniqueId()), limit < 0 ? msg.get("no-limit") : limit);
            return true;
        }

        Block looked = player.getTargetBlockExact(6);
        Lock lock = looked == null ? null : Blocks.isSign(looked.getType()) ? locks.bySign(looked) : plugin.blocks().lockable(looked.getType()) ? locks.at(looked) : null;
        if (lock == null) {
            msg.send(player, "look-at-lock");
            return true;
        }
        Block at = Blocks.isSign(looked.getType()) ? Blocks.protectedBy(looked) : looked;
        if (at == null) at = looked;

        if (sub.equals("info")) {
            if (!locks.canUse(player, lock, at) && !locks.canManage(player, lock, at)) {
                msg.send(player, "not-owner");
                return true;
            }
            List<String> names = new ArrayList<>();
            for (UUID id : lock.members()) names.add(locks.nameOf(id));
            msg.send(player, "info-owner", lock.ownerName());
            msg.send(player, "info-members", names.isEmpty() ? msg.get("nobody") : String.join(", ", names));
            return true;
        }
        if (!locks.canManage(player, lock, at)) {
            msg.send(player, "not-owner");
            return true;
        }
        switch (sub) {
            case "unlock" -> unlock(player, lock);
            case "add", "remove", "transfer" -> {
                if (args.length < 2) {
                    msg.send(player, "usage-" + sub, label);
                    return true;
                }
                UUID target = locks.uuidOf(args[1]);
                if (target == null) {
                    msg.send(player, "unknown-player", args[1]);
                    return true;
                }
                String name = locks.nameOf(target);
                Player online = Bukkit.getPlayer(target);
                if (online != null) name = online.getName();
                boolean changed = switch (sub) {
                    case "add" -> lock.addMember(target);
                    case "remove" -> lock.removeMember(target);
                    default -> {
                        if (lock.isOwner(target)) yield false;
                        lock.owner(target, name);
                        yield true;
                    }
                };
                if (!changed) {
                    msg.send(player, "nothing-changed", name);
                    return true;
                }
                locks.save(lock);
                Block sign = lock.sign().loadedBlock();
                if (sign != null) locks.render(sign, lock);
                msg.send(player, sub + "-done", name);
            }
            default -> help(player, label);
        }
        return true;
    }

    // The sign is taken off. It comes back only if a real sign was used for it.
    private void unlock(Player player, Lock lock) {
        Block sign = lock.sign().loadedBlock();
        locks.remove(lock);
        Material item = sign != null && Blocks.isSign(sign.getType()) ? Blocks.signItem(sign.getType()) : null;
        if (sign != null && item != null) sign.setType(Material.AIR, false);
        if (lock.paid() && item != null) {
            for (ItemStack left : player.getInventory().addItem(new ItemStack(item)).values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), left);
            }
        }
        msg.send(player, "unlocked");
    }

    // Only worlds that no longer exist. Unloaded worlds are never touched automatically.
    private void cleanup(CommandSender sender, boolean confirm) {
        Map<String, Integer> missing = new TreeMap<>();
        for (Lock lock : locks.all()) if (WorldListener.worldMissing(lock)) missing.merge(lock.sign().world(), 1, Integer::sum);
        if (missing.isEmpty()) {
            msg.send(sender, "cleanup-none");
            return;
        }
        if (!confirm) {
            missing.forEach((world, count) -> msg.send(sender, "cleanup-world", world, count));
            msg.send(sender, "cleanup-confirm");
            return;
        }
        int removed = locks.removeIf(WorldListener::worldMissing).size();
        msg.send(sender, "cleanup-done", removed);
    }

    private void help(CommandSender sender, String label) {
        msg.send(sender, "help-header");
        for (String line : List.of("help-lock", "help-add", "help-remove", "help-info", "help-unlock", "help-transfer", "help-list")) {
            sender.sendMessage(msg.get(line, label));
        }
        if (sender.hasPermission("lockchest.admin")) sender.sendMessage(msg.get("help-admin", label));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> options = new ArrayList<>();
        if (args.length == 1) {
            options.addAll(PLAYER);
            if (sender.hasPermission("lockchest.admin")) options.addAll(ADMIN);
        } else if (args.length == 2 && List.of("add", "remove", "transfer").contains(args[0].toLowerCase(Locale.ROOT))) {
            for (Player player : Bukkit.getOnlinePlayers()) options.add(player.getName());
        } else if (args.length == 2 && args[0].equalsIgnoreCase("cleanup")) {
            options.add("confirm");
        }
        String typed = args[args.length - 1].toLowerCase(Locale.ROOT);
        options.removeIf(o -> !o.toLowerCase(Locale.ROOT).startsWith(typed));
        return options;
    }
}
