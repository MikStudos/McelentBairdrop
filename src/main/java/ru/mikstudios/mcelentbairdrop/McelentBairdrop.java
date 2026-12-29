package ru.mikstudios.mcelentbairdrop;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@SuppressWarnings("deprecation")
public final class McelentBairdrop extends JavaPlugin implements Listener {
    private final Map<UUID, Creation> creations = new HashMap<>();
    private static final String MENU_TITLE = ChatColor.DARK_PURPLE + "McelentBairdrop";

    @Override
    public void onEnable() {
        getServer().getPluginManager().registerEvents(this, this);
        if (getCommand("mb") != null) {
            getCommand("mb").setExecutor((sender, command, label, args) -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage("This command can only be used by a player.");
                    return true;
                }
                if (!player.hasPermission("mcelentbairdrop.admin")) {
                    player.sendMessage(ChatColor.RED + "You do not have permission.");
                    return true;
                }
                openMainMenu(player);
                return true;
            });
        }
        getLogger().info("McelentBairdrop enabled.");
    }

    private void openMainMenu(Player player) {
        Inventory menu = Bukkit.createInventory(null, 27, MENU_TITLE);
        menu.setItem(11, item(Material.CHEST, ChatColor.GREEN + "Добавить новый BAirDrop",
                "Выбрать блок и создать аирдроп"));
        menu.setItem(15, item(Material.ENDER_CHEST, ChatColor.AQUA + "Использовать BAirDrop",
                "Управление созданными аирдропами"));
        player.openInventory(menu);
    }

    private ItemStack item(Material material, String name, String... lore) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        meta.setDisplayName(name);
        meta.setLore(java.util.Arrays.asList(lore));
        stack.setItemMeta(meta);
        return stack;
    }

    @EventHandler
    public void onMenuClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (!MENU_TITLE.equals(event.getView().getTitle())) return;
        event.setCancelled(true);
        if (event.getCurrentItem() == null) return;
        Material clicked = event.getCurrentItem().getType();
        if (clicked == Material.CHEST) {
            creations.put(player.getUniqueId(), new Creation());
            player.closeInventory();
            player.sendMessage(ChatColor.LIGHT_PURPLE + "Сломай блок, который станет аирдропом.");
        } else if (clicked == Material.ENDER_CHEST) {
            player.closeInventory();
            player.sendMessage(ChatColor.YELLOW + "Управление аирдропами будет добавлено в следующем этапе.");
        }
    }

    @EventHandler
    public void onTargetBlockBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        Creation creation = creations.get(player.getUniqueId());
        if (creation == null || creation.waitingForName) return;

        Block block = event.getBlock();
        creation.world = block.getWorld().getName();
        creation.x = block.getX();
        creation.y = block.getY();
        creation.z = block.getZ();
        creation.material = block.getType();
        creation.waitingForName = true;
        event.setCancelled(true);
        player.sendMessage(ChatColor.GREEN + "Блок выбран: " + creation.material.name());
        player.sendMessage(ChatColor.YELLOW + "Напиши название аирдропа в чат.");
    }

    @EventHandler
    public void onNameChat(AsyncPlayerChatEvent event) {
        Creation creation = creations.get(event.getPlayer().getUniqueId());
        if (creation == null || !creation.waitingForName) return;
        event.setCancelled(true);
        String name = event.getMessage().trim();
        if (name.isEmpty() || name.length() > 32) {
            event.getPlayer().sendMessage(ChatColor.RED + "Название должно содержать от 1 до 32 символов.");
            return;
        }
        creation.name = name;
        creation.waitingForName = false;
        creations.remove(event.getPlayer().getUniqueId());
        Bukkit.getScheduler().runTask(this, () -> {
            Player player = event.getPlayer();
            player.sendMessage(ChatColor.GREEN + "Название сохранено: " + ChatColor.WHITE + name);
            player.sendMessage(ChatColor.YELLOW + "Следующий этап: настройка таймера, наград и анимации.");
        });
    }

    private static final class Creation {
        private String world;
        private int x, y, z;
        private Material material;
        private String name;
        private boolean waitingForName;
    }
}
