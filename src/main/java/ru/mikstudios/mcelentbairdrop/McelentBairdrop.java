package ru.mikstudios.mcelentbairdrop;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@SuppressWarnings("deprecation")
public final class McelentBairdrop extends JavaPlugin implements Listener {
    private static final String MAIN = ChatColor.DARK_PURPLE + "McelentBairdrop";
    private static final String MANAGE = ChatColor.DARK_PURPLE + "Управление BAirDrop";
    private static final String REWARDS = ChatColor.DARK_PURPLE + "Награды: ";
    private final Map<UUID, Setup> setups = new ConcurrentHashMap<>();
    private final Map<String, BukkitTask> running = new HashMap<>();
    private final Map<UUID, String> editing = new HashMap<>();
    private final Map<UUID, Inventory> rewardEditors = new HashMap<>();

    @Override public void onEnable() {
        saveDefaultConfig();
        getServer().getPluginManager().registerEvents(this, this);
        Objects.requireNonNull(getCommand("mb")).setExecutor((sender, command, label, args) -> {
            if (!(sender instanceof Player p)) { sender.sendMessage("Only players can use /mb."); return true; }
            if (!p.hasPermission("mcelentbairdrop.admin")) { p.sendMessage(ChatColor.RED + "Нет прав."); return true; }
            openMain(p); return true;
        });
        getLogger().info("McelentBairdrop enabled.");
    }

    private ItemStack icon(Material type, String name, String... lore) {
        ItemStack it = new ItemStack(type); var meta = it.getItemMeta();
        meta.setDisplayName(name); meta.setLore(Arrays.asList(lore)); it.setItemMeta(meta); return it;
    }
    private void openMain(Player p) {
        Inventory inv = Bukkit.createInventory(null, 27, MAIN);
        inv.setItem(11, icon(Material.CHEST, ChatColor.GREEN + "Добавить новый BAirDrop", "Выбрать блок и настроить событие"));
        inv.setItem(15, icon(Material.ENDER_CHEST, ChatColor.AQUA + "Использовать BAirDrop", "Запуск, остановка и редактирование"));
        p.openInventory(inv);
    }
    private void openManage(Player p) {
        Inventory inv = Bukkit.createInventory(null, 54, MANAGE);
        ConfigurationSection root = getConfig().getConfigurationSection("airdrops");
        if (root != null) for (String id : root.getKeys(false)) {
            ConfigurationSection s = root.getConfigurationSection(id); if (s == null) continue;
            Material mat = Material.matchMaterial(s.getString("material", "CHEST"));
            ItemStack it = icon(mat == null ? Material.CHEST : mat,
                ChatColor.GOLD + s.getString("name", id),
                "ID: " + id, "Мир: " + s.getString("world"),
                "Задержка: " + s.getInt("delay") + " сек.",
                "Наград: " + s.getList("rewards", List.of()).size(),
                "Нажми: запустить/остановить", "Shift + нажми: награды", "ПКМ: удалить");
            inv.addItem(it);
        }
        p.openInventory(inv);
    }
    @EventHandler public void click(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) return;
        String title = e.getView().getTitle();
        if (title.equals(MAIN)) {
            e.setCancelled(true); if (e.getCurrentItem() == null) return;
            if (e.getCurrentItem().getType() == Material.CHEST) {
                setups.put(p.getUniqueId(), new Setup()); p.closeInventory();
                p.sendMessage(ChatColor.LIGHT_PURPLE + "Сломай блок, который станет точкой BAirDrop.");
            } else if (e.getCurrentItem().getType() == Material.ENDER_CHEST) openManage(p);
            return;
        }
        if (title.equals(MANAGE)) {
            e.setCancelled(true); if (e.getCurrentItem() == null) return;
            String id = ChatColor.stripColor(e.getCurrentItem().getItemMeta().getLore().get(0)).replace("ID: ", "");
            if (!getConfig().isConfigurationSection("airdrops." + id)) return;
            if (e.isRightClick()) {
                stop(id); getConfig().set("airdrops." + id, null); saveConfig();
                p.sendMessage(ChatColor.RED + "Аирдроп удалён."); openManage(p);
            } else if (e.isShiftClick()) openRewardEditor(p, id);
            else if (running.containsKey(id)) { stop(id); p.sendMessage(ChatColor.YELLOW + "Аирдроп остановлен."); }
            else start(id, p);
            return;
        }
        if (title.startsWith(REWARDS)) {
            String id = editing.get(p.getUniqueId()); if (id == null) return;
            if (e.getClickedInventory() == e.getView().getTopInventory()) e.setCancelled(true);
            if (e.getClickedInventory() == e.getView().getBottomInventory() && e.getCurrentItem() != null) {
                e.setCancelled(true);
                Inventory top = e.getView().getTopInventory();
                ItemStack copy = e.getCurrentItem().clone(); copy.setAmount(Math.min(copy.getAmount(), copy.getMaxStackSize()));
                top.addItem(copy);
            }
        }
    }
    private void openRewardEditor(Player p, String id) {
        Inventory inv = Bukkit.createInventory(null, 54, REWARDS + id);
        List<?> rewards = getConfig().getList("airdrops." + id + ".rewards", List.of());
        for (Object o : rewards) if (o instanceof ItemStack item) inv.addItem(item);
        editing.put(p.getUniqueId(), id); rewardEditors.put(p.getUniqueId(), inv); p.openInventory(inv);
        p.sendMessage(ChatColor.YELLOW + "Перетащи предметы из своего инвентаря в верхнее меню. Закрой меню, чтобы сохранить.");
    }
    @EventHandler public void close(InventoryCloseEvent e) {
        if (!(e.getPlayer() instanceof Player p)) return;
        String id = editing.remove(p.getUniqueId()); if (id == null) return;
        List<ItemStack> items = new ArrayList<>();
        for (ItemStack it : e.getInventory().getContents()) if (it != null && it.getType() != Material.AIR) items.add(it.clone());
        getConfig().set("airdrops." + id + ".rewards", items); saveConfig();
        p.sendMessage(ChatColor.GREEN + "Награды сохранены: " + items.size());
        rewardEditors.remove(p.getUniqueId());
    }
    @EventHandler public void blockBreak(BlockBreakEvent e) {
        Setup s = setups.get(e.getPlayer().getUniqueId()); if (s == null || s.stage != 0) return;
        Block b = e.getBlock(); s.world = b.getWorld().getName(); s.x=b.getX(); s.y=b.getY(); s.z=b.getZ(); s.material=b.getType(); s.stage=1;
        e.setCancelled(true); e.getPlayer().closeInventory();
        e.getPlayer().sendMessage(ChatColor.GREEN + "Блок выбран. Напиши название аирдропа в чат.");
    }
    @EventHandler public void chat(AsyncPlayerChatEvent e) {
        Setup s = setups.get(e.getPlayer().getUniqueId()); if (s == null) return;
        e.setCancelled(true); String msg=e.getMessage().trim();
        Bukkit.getScheduler().runTask(this, () -> {
            Player p=e.getPlayer();
            if (s.stage == 1) {
                if (msg.isEmpty() || msg.length()>32) { p.sendMessage(ChatColor.RED+"Название: от 1 до 32 символов."); return; }
                s.name=msg; s.stage=2; p.sendMessage(ChatColor.YELLOW+"Через сколько секунд открыть аирдроп? Например, 600 для 10 минут.");
            } else {
                int delay; try { delay=Integer.parseInt(msg); } catch (NumberFormatException ex) { p.sendMessage(ChatColor.RED+"Введи целое число секунд."); return; }
                if (delay<1 || delay>86400) { p.sendMessage(ChatColor.RED+"Укажи от 1 до 86400 секунд."); return; }
                String id=UUID.randomUUID().toString().substring(0,8);
                String base="airdrops."+id;
                getConfig().set(base+".name",s.name); getConfig().set(base+".world",s.world);
                getConfig().set(base+".x",s.x); getConfig().set(base+".y",s.y); getConfig().set(base+".z",s.z);
                getConfig().set(base+".material",s.material.name()); getConfig().set(base+".delay",delay);
                getConfig().set(base+".rewards",new ArrayList<ItemStack>()); saveConfig();
                setups.remove(p.getUniqueId());
                p.sendMessage(ChatColor.GREEN+"Создано: "+s.name+". Добавь награды через /mb → Использовать BAirDrop → Shift + клик.");
                openManage(p);
            }
        });
    }
    private void start(String id, Player starter) {
        ConfigurationSection s=getConfig().getConfigurationSection("airdrops."+id); if (s==null) return;
        World w=Bukkit.getWorld(s.getString("world","")); if (w==null) { starter.sendMessage(ChatColor.RED+"Мир не загружен."); return; }
        Location loc=new Location(w,s.getInt("x")+0.5,s.getInt("y")+1,s.getInt("z")+0.5);
        int seconds=s.getInt("delay",60); starter.sendMessage(ChatColor.GREEN+"Аирдроп запущен: "+s.getString("name")+" ("+seconds+" сек.)");
        w.playSound(loc,Sound.BLOCK_BEACON_ACTIVATE,1f,1f);
        BukkitTask task=Bukkit.getScheduler().runTaskLater(this,()->{
            running.remove(id);
            w.spawnParticle(Particle.EXPLOSION,loc,1);
            w.spawnParticle(Particle.FIREWORK,loc,90,1.2,1.0,1.2,0.12);
            w.playSound(loc,Sound.ENTITY_GENERIC_EXPLODE,1.5f,0.8f);
            Firework fw=(Firework)w.spawnEntity(loc,EntityType.FIREWORK_ROCKET);
            FireworkMeta fm=fw.getFireworkMeta(); fm.addEffect(FireworkEffect.builder().withColor(Color.PURPLE,Color.AQUA).with(FireworkEffect.Type.BALL_LARGE).trail(true).flicker(true).build()); fm.setPower(1); fw.setFireworkMeta(fm);
            for (ItemStack item : s.getList("rewards",List.of()).stream().filter(ItemStack.class::isInstance).map(ItemStack.class::cast).toList()) {
                ItemStack drop=item.clone(); Location at=loc.clone().add((Math.random()-0.5)*2,0.7,(Math.random()-0.5)*2);
                var entity=w.dropItemNaturally(at,drop); entity.setVelocity(new org.bukkit.util.Vector((Math.random()-0.5)*0.8,0.45+Math.random()*0.5,(Math.random()-0.5)*0.8));
            }
            for (Player online:w.getPlayers()) online.sendMessage(ChatColor.LIGHT_PURPLE+"✦ Аирдроп «"+s.getString("name")+"» открыт! Награды разбросаны вокруг!");
        },seconds*20L);
        running.put(id,task);
    }
    private void stop(String id) { BukkitTask task=running.remove(id); if(task!=null) task.cancel(); }
    @Override public void onDisable() { running.values().forEach(BukkitTask::cancel); }
    private static final class Setup { int stage=0,x,y,z; String world,name; Material material; }
}
