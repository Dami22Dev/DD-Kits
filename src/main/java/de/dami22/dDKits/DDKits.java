package de.dami22.dDKits;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.jetbrains.annotations.Nullable;
import java.util.Collection;
import org.bukkit.command.Command;
import org.jetbrains.annotations.NotNull;
import org.bukkit.command.CommandSender;
import java.util.function.Predicate;
import java.util.Arrays;
import java.util.stream.Collector;
import java.util.stream.Collectors;
import java.util.ArrayList;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.Inventory;
import java.util.List;
import java.util.Collections;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.InventoryHolder;
import java.util.Iterator;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.Sound;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.Material;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.entity.Player;
import java.util.regex.Matcher;
import net.md_5.bungee.api.ChatColor;
import java.util.regex.Pattern;
import org.bukkit.plugin.Plugin;
import org.bukkit.Bukkit;
import java.util.Objects;
import org.bukkit.command.PluginCommand;
import java.util.HashMap;
import java.util.UUID;
import java.util.Map;
import org.bukkit.command.TabCompleter;
import org.bukkit.command.CommandExecutor;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;

public class DDKits extends JavaPlugin implements Listener, CommandExecutor, TabCompleter
{
    private String prefix;
    private boolean systemEnabled;
    private final Map<UUID, Map<String, Long>> cooldowns;
    
    public DDKits() {
        this.cooldowns = new HashMap<UUID, Map<String, Long>>();
    }
    
    public void onEnable() {
        this.sendLogoToConsole();
        this.saveDefaultConfig();
        this.loadConfigValues();
        Objects.requireNonNull(this.getCommand("kit")).setExecutor((CommandExecutor)this);
        Objects.requireNonNull(this.getCommand("kit")).setTabCompleter((TabCompleter)this);
        Bukkit.getPluginManager().registerEvents((Listener)this, (Plugin)this);
        this.getLogger().info("D-STUDIOS DDKits System erfolgreich geladen!");
    }
    
    private void sendLogoToConsole() {
        final String[] array;
        final String[] logo = array = new String[] { "&#22FF00  _____          _____ _______ _    _ _____ _____ ____   _____  ", "&#22FF00 |  __ \\        / ____|__   __| |  | |  __ \\_   _/ __ \\ / ____| ", "&#22FF00 | |  | |______| (___    | |  | |  | | |  | || || |  | | (___   ", "&#22FF00 | |  | |______|\\___ \\   | |  | |  | | |  | || || |  | |\\___ \\  ", "&#22FF00 | |__| |      ____) |  | |  | |__| | |__| |_| || |__| |____) | ", "&#22FF00 |_____/      |_____/   |_|   \\____/|_____/_____\\____/|_____/  " };
        for (final String line : array) {
            Bukkit.getConsoleSender().sendMessage(this.colorize(line));
        }
    }
    
    private void loadConfigValues() {
        this.reloadConfig();
        this.prefix = this.colorize(this.getConfig().getString("settings.prefix", "&#22FF00&lKIT &r&7» "));
        this.systemEnabled = this.getConfig().getBoolean("settings.enabled", true);
    }
    
    public String colorize(String msg) {
        if (msg == null) {
            return "";
        }
        final Pattern hexPattern = Pattern.compile("&#([A-Fa-f0-9]{6})");
        final Matcher matcher = hexPattern.matcher(msg);
        final StringBuilder buffer = new StringBuilder();
        while (matcher.find()) {
            matcher.appendReplacement(buffer, ChatColor.of("#" + matcher.group(1)).toString());
        }
        msg = matcher.appendTail(buffer).toString();
        return ChatColor.translateAlternateColorCodes('&', msg);
    }
    
    private String getMsg(final String path) {
        return this.colorize(this.getConfig().getString("messages." + path, "Missing path: " + path));
    }
    
    private String formatTime(final long totalSeconds) {
        if (totalSeconds <= 0L) {
            return "Bereit";
        }
        final long days = totalSeconds / 86400L;
        final long hours = totalSeconds % 86400L / 3600L;
        final long minutes = totalSeconds % 3600L / 60L;
        final long seconds = totalSeconds % 60L;
        final StringBuilder sb = new StringBuilder();
        if (days > 0L) {
            sb.append(days).append("d ");
        }
        if (hours > 0L) {
            sb.append(hours).append("h ");
        }
        if (minutes > 0L) {
            sb.append(minutes).append("m ");
        }
        if (seconds > 0L && days == 0L && hours == 0L) {
            sb.append(seconds).append("s");
        }
        return sb.toString().trim();
    }
    
    private void sendMsg(final Player p, final String message, final boolean error) {
        final String color = error ? this.getConfig().getString("settings.error-color", "&c") : this.getConfig().getString("settings.success-color", "&a");
        p.sendMessage(this.prefix + this.colorize(color + message));
    }
    
    @EventHandler
    public void onFirstJoin(final PlayerJoinEvent e) {
        if (this.systemEnabled && !e.getPlayer().hasPlayedBefore()) {
            e.getPlayer().getScheduler().runDelayed((Plugin)this, task -> this.giveKit(e.getPlayer(), "starter", true), (Runnable)null, 20L);
        }
    }
    
    @EventHandler
    public void onInvClick(final InventoryClickEvent e) {
        if (e.getClickedInventory() == null) {
            return;
        }
        final String mainTitle = this.colorize(this.getConfig().getString("settings.gui-title", "&8Kit Men\u00fc"));
        final String previewTitleStart = this.colorize(this.getConfig().getString("settings.preview-title", "&8Vorschau:").split("%")[0]);
        final String viewTitle = LegacyComponentSerializer.legacySection().serialize(e.getView().title());
        final String targetMainTitle = LegacyComponentSerializer.legacySection().serialize((Component)LegacyComponentSerializer.legacySection().deserialize(mainTitle));
        if (viewTitle.equals(targetMainTitle)) {
            e.setCancelled(true);
            if (e.getRawSlot() < 0 || e.getRawSlot() > 26) {
                return;
            }
            if (e.getCurrentItem() == null || e.getCurrentItem().getType() == Material.AIR) {
                return;
            }
            final Player p = (Player)e.getWhoClicked();
            final ConfigurationSection kitsSection = this.getConfig().getConfigurationSection("kits");
            if (kitsSection == null) {
                return;
            }
            for (String kitKey : kitsSection.getKeys(false)) {
                if (kitsSection.getInt(kitKey + ".slot") == e.getRawSlot()) {
                    if (e.getClick() == ClickType.RIGHT) {
                        this.openPreviewGUI(p, kitKey);
                    }
                    else {
                        this.giveKit(p, kitKey, false);
                        p.closeInventory();
                    }
                }
            }
        }
        else if (viewTitle.contains(previewTitleStart)) {
            e.setCancelled(true);
            if (e.getRawSlot() == 49) {
                this.openGUI((Player)e.getWhoClicked());
                ((Player)e.getWhoClicked()).playSound(e.getWhoClicked().getLocation(), Sound.UI_BUTTON_CLICK, 1.0f, 1.0f);
            }
        }
    }
    
    private void openPreviewGUI(final Player p, final String kitName) {
        final String titleTemplate = this.getConfig().getString("settings.preview-title", "&8Vorschau: &f%kit%");
        final String displayName = this.getConfig().getString("kits." + kitName + ".display-name", kitName);
        final Inventory inv = Bukkit.createInventory((InventoryHolder)null, 54, (Component)LegacyComponentSerializer.legacySection().deserialize(this.colorize(titleTemplate.replace("%kit%", displayName))));
        final ItemStack glass = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        final ItemMeta gMeta = glass.getItemMeta();
        if (gMeta != null) {
            gMeta.setDisplayName(" ");
            glass.setItemMeta(gMeta);
        }
        final int[] array;
        final int[] borderAndSeparator = array = new int[] { 0, 1, 2, 3, 5, 6, 7, 8, 9, 16, 18, 25, 27, 34, 36, 43, 45, 46, 47, 48, 50, 51, 52, 53 };
        for (final int s : array) {
            inv.setItem(s, glass);
        }
        final ItemStack back = new ItemStack(Material.RED_STAINED_GLASS_PANE);
        final ItemMeta bMeta = back.getItemMeta();
        if (bMeta != null) {
            bMeta.setDisplayName(this.colorize(this.getConfig().getString("gui.back-button", "&c« &lZur\u00fcck zum Men\u00fc")));
            bMeta.setLore((List)Collections.singletonList(this.colorize(this.getConfig().getString("gui.back-lore", "&7Klicke hier"))));
            back.setItemMeta(bMeta);
        }
        inv.setItem(49, back);
        final ItemStack info = new ItemStack(Material.BOOK);
        final ItemMeta iMeta = info.getItemMeta();
        if (iMeta != null) {
            iMeta.setDisplayName(this.colorize(displayName));
            iMeta.setLore((List)Collections.singletonList(this.colorize(this.getConfig().getString("gui.info-lore", "&7Inhalt des Kits"))));
            info.setItemMeta(iMeta);
        }
        inv.setItem(4, info);
        final String[] armorNames = { "Helm", "Brustplatte", "Hose", "Schuhe" };
        final int[] armorSlots = { 17, 26, 35, 44 };
        for (int i = 0; i < 4; ++i) {
            final ItemStack armorItem = this.getConfig().getItemStack("kits." + kitName + ".armor." + i);
            if (armorItem == null || armorItem.getType() == Material.AIR) {
                final ItemStack noArmor = new ItemStack(Material.RED_STAINED_GLASS_PANE);
                final ItemMeta noMeta = noArmor.getItemMeta();
                if (noMeta != null) {
                    final String partName = this.getConfig().getString("gui.no-armor", "&cKein %part%").replace("%part%", armorNames[i]);
                    noMeta.setDisplayName(this.colorize(partName));
                    noArmor.setItemMeta(noMeta);
                }
                inv.setItem(armorSlots[i], noArmor);
            }
            else {
                inv.setItem(armorSlots[i], armorItem);
            }
        }
        final List<?> items = this.getConfig().getList("kits." + kitName + ".items");
        if (items != null) {
            final int[] itemSlots = { 10, 11, 12, 13, 14, 15, 19, 20, 21, 22, 23, 24, 28, 29, 30, 31, 32, 33, 37, 38, 39, 40, 41, 42 };
            int count = 0;
            for (final Object obj : items) {
                if (obj instanceof ItemStack && count < itemSlots.length) {
                    inv.setItem(itemSlots[count++], (ItemStack)obj);
                }
            }
        }
        p.openInventory(inv);
        p.playSound(p.getLocation(), Sound.BLOCK_CHEST_OPEN, 1.0f, 1.0f);
    }
    
    private void giveKit(final Player p, final String kitName, final boolean bypassCooldown) {
        if (!this.systemEnabled && !p.hasPermission("ddkits.admin")) {
            this.sendMsg(p, this.getMsg("system-disabled"), true);
            return;
        }
        if (!this.getConfig().contains("kits." + kitName)) {
            this.sendMsg(p, this.getMsg("kit-not-found"), true);
            return;
        }
        final String permission = this.getConfig().getString("kits." + kitName + ".permission");
        if (permission != null && !permission.isEmpty() && !p.hasPermission(permission) && !p.hasPermission("ddkits.admin")) {
            this.sendMsg(p, this.getMsg("no-permission"), true);
            p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
            return;
        }
        final int cdSec = this.getConfig().getInt("kits." + kitName + ".cooldown", 3600);
        if (!bypassCooldown && !p.hasPermission("ddkits.bypass") && !p.isOp()) {
            final Map<String, Long> pCooldowns = this.cooldowns.getOrDefault(p.getUniqueId(), new HashMap<String, Long>());
            final long lastUsed = pCooldowns.getOrDefault(kitName, 0L);
            final long timeLeft = lastUsed / 1000L + cdSec - System.currentTimeMillis() / 1000L;
            if (timeLeft > 0L) {
                this.sendMsg(p, this.getMsg("cooldown").replace("%time%", this.formatTime(timeLeft)), true);
                p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
                return;
            }
        }
        final List<?> list = this.getConfig().getList("kits." + kitName + ".items");
        final List<ItemStack> kitItems = (list == null) ? new ArrayList<ItemStack>() : ((List)list.stream().filter(obj -> obj instanceof ItemStack).map(obj -> obj).collect((Collector<? super Object, ?, List<? super Object>>)Collectors.toList()));
        final long freeSlots = Arrays.stream(p.getInventory().getStorageContents()).filter(Objects::isNull).count();
        if (freeSlots < kitItems.size()) {
            this.sendMsg(p, this.getMsg("no-space").replace("%slots%", String.valueOf(kitItems.size())), true);
            p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
            return;
        }
        for (final ItemStack item : kitItems) {
            p.getInventory().addItem(new ItemStack[] { item.clone() });
        }
        final ItemStack h = this.getConfig().getItemStack("kits." + kitName + ".armor.0");
        final ItemStack c = this.getConfig().getItemStack("kits." + kitName + ".armor.1");
        final ItemStack l = this.getConfig().getItemStack("kits." + kitName + ".armor.2");
        final ItemStack b = this.getConfig().getItemStack("kits." + kitName + ".armor.3");
        final ItemStack off = this.getConfig().getItemStack("kits." + kitName + ".offhand");
        if (h != null) {
            p.getInventory().setHelmet(h.clone());
        }
        if (c != null) {
            p.getInventory().setChestplate(c.clone());
        }
        if (l != null) {
            p.getInventory().setLeggings(l.clone());
        }
        if (b != null) {
            p.getInventory().setBoots(b.clone());
        }
        if (off != null) {
            p.getInventory().setItemInOffHand(off.clone());
        }
        if (!bypassCooldown) {
            this.cooldowns.computeIfAbsent(p.getUniqueId(), k -> new HashMap()).put(kitName, System.currentTimeMillis());
        }
        this.sendMsg(p, this.getMsg("kit-received").replace("%kit%", kitName), false);
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.0f);
    }
    
    private void saveKitItems(final Player player, final String kitName) {
        if (!this.getConfig().contains("kits." + kitName)) {
            this.sendMsg(player, this.getMsg("kit-not-found"), true);
            return;
        }
        final List<ItemStack> items = Arrays.stream(player.getInventory().getStorageContents()).filter(item -> item != null && item.getType() != Material.AIR).collect((Collector<? super ItemStack, ?, List<ItemStack>>)Collectors.toList());
        this.getConfig().set("kits." + kitName + ".items", (Object)items);
        final ItemStack[] armor = player.getInventory().getArmorContents();
        this.getConfig().set("kits." + kitName + ".armor.0", (Object)armor[3]);
        this.getConfig().set("kits." + kitName + ".armor.1", (Object)armor[2]);
        this.getConfig().set("kits." + kitName + ".armor.2", (Object)armor[1]);
        this.getConfig().set("kits." + kitName + ".armor.3", (Object)armor[0]);
        this.getConfig().set("kits." + kitName + ".offhand", (Object)player.getInventory().getItemInOffHand());
        this.saveConfig();
        this.sendMsg(player, this.getMsg("kit-saved"), false);
        player.playSound(player.getLocation(), Sound.BLOCK_ANVIL_USE, 1.0f, 1.0f);
    }
    
    private void openGUI(final Player player) {
        final String title = this.colorize(this.getConfig().getString("settings.gui-title", "&8Kit Men\u00fc"));
        final Inventory inv = Bukkit.createInventory((InventoryHolder)null, 27, (Component)LegacyComponentSerializer.legacySection().deserialize(title));
        final ConfigurationSection kitsSection = this.getConfig().getConfigurationSection("kits");
        if (kitsSection != null) {
            for (String key : kitsSection.getKeys(false)) {
                final int slot = kitsSection.getInt(key + ".slot", -1);
                if (slot >= 0) {
                    if (slot > 26) {
                        continue;
                    }
                    Material mat;
                    try {
                        mat = Material.valueOf(kitsSection.getString(key + ".material", "GRAY_CANDLE").toUpperCase());
                    }
                    catch (final Exception e) {
                        mat = Material.BARRIER;
                    }
                    final ItemStack item = new ItemStack(mat);
                    final ItemMeta meta = item.getItemMeta();
                    if (meta != null) {
                        meta.setDisplayName(this.colorize(kitsSection.getString(key + ".display-name", "&e" + key)));
                        final String cd = this.formatTime(kitsSection.getLong(key + ".cooldown", 3600L));
                        final List<String> lore = (List<String>)kitsSection.getStringList(key + ".lore").stream().map(line -> this.colorize(line.replace("%cooldown%", cd))).collect(Collectors.toList());
                        meta.setLore((List)lore);
                        item.setItemMeta(meta);
                    }
                    inv.setItem(slot, item);
                }
            }
        }
        player.openInventory(inv);
    }
    
    public boolean onCommand(@NotNull final CommandSender sender, @NotNull final Command cmd, @NotNull final String label, @NotNull final String[] args) {
        if (!(sender instanceof Player)) {
            return true;
        }
        final Player player = (Player)sender;
        if (args.length == 1 && player.hasPermission("ddkits.admin")) {
            if (args[0].equalsIgnoreCase("on")) {
                this.systemEnabled = true;
                this.getConfig().set("settings.enabled", (Object)true);
                this.saveConfig();
                this.sendMsg(player, this.getMsg("system-on"), false);
                return true;
            }
            if (args[0].equalsIgnoreCase("off")) {
                this.systemEnabled = false;
                this.getConfig().set("settings.enabled", (Object)false);
                this.saveConfig();
                this.sendMsg(player, this.getMsg("system-off"), false);
                return true;
            }
            if (args[0].equalsIgnoreCase("reload")) {
                this.loadConfigValues();
                this.sendMsg(player, this.getMsg("reload"), false);
                return true;
            }
        }
        String kitName = null;
        if (args.length == 3 && args[0].equalsIgnoreCase("create") && player.hasPermission("ddkits.admin")) {
            try {
                kitName = args[1].toLowerCase();
                final int slot = Integer.parseInt(args[2]);
                if (slot < 0 || slot > 26) {
                    this.sendMsg(player, "Der Slot muss zwischen 0 und 26 liegen!", true);
                    return true;
                }
                final String path = "kits." + kitName;
                this.getConfig().set(path + ".slot", (Object)slot);
                if (!this.getConfig().contains(path + ".material")) {
                    this.getConfig().set(path + ".material", (Object)"GRAY_CANDLE");
                }
                if (!this.getConfig().contains(path + ".display-name")) {
                    this.getConfig().set(path + ".display-name", "&#22FF00&l" + kitName.toUpperCase());
                }
                if (!this.getConfig().contains(path + ".cooldown")) {
                    this.getConfig().set(path + ".cooldown", (Object)3600);
                }
                if (!this.getConfig().contains(path + ".permission")) {
                    this.getConfig().set(path + ".permission", "ddkits.kit." + kitName);
                }
                if (!this.getConfig().contains(path + ".lore")) {
                    final List<String> defaultLore = new ArrayList<String>(Arrays.asList("&7Linksklick: &aAbholen", "&7Rechtsklick: &6Vorschau", "", "&8Cooldown: &f%cooldown%"));
                    this.getConfig().set(path + ".lore", (Object)defaultLore);
                }
                this.saveKitItems(player, kitName);
                this.sendMsg(player, this.getMsg("kit-created").replace("%kit%", kitName).replace("%slot%", args[2]), false);
            }
            catch (final NumberFormatException e) {
                this.sendMsg(player, "Fehler: Der Slot muss eine Zahl sein!", true);
            }
            return true;
        }
        if (args.length == 2 && player.hasPermission("ddkits.admin")) {
            kitName = args[0].toLowerCase();
            if (args[1].equalsIgnoreCase("save")) {
                this.saveKitItems(player, kitName);
                return true;
            }
            if (args[1].equalsIgnoreCase("delete")) {
                if (this.getConfig().contains("kits." + kitName)) {
                    this.getConfig().set("kits." + kitName, (Object)null);
                    this.saveConfig();
                    this.sendMsg(player, this.getMsg("kit-deleted").replace("%kit%", kitName), false);
                    player.playSound(player.getLocation(), Sound.ENTITY_ITEM_BREAK, 1.0f, 1.0f);
                }
                else {
                    this.sendMsg(player, this.getMsg("kit-not-found"), true);
                }
                return true;
            }
        }
        if (args.length == 0) {
            if (!this.systemEnabled && !player.hasPermission("ddkits.admin")) {
                this.sendMsg(player, this.getMsg("system-disabled"), true);
                return true;
            }
            this.openGUI(player);
            return true;
        }
        else {
            if (args.length == 1) {
                this.giveKit(player, args[0].toLowerCase(), false);
                return true;
            }
            return true;
        }
    }
    
    @Nullable
    public List<String> onTabComplete(@NotNull final CommandSender sender, @NotNull final Command command, @NotNull final String alias, @NotNull final String[] args) {
        if (!sender.hasPermission("ddkits.admin")) {
            return Collections.emptyList();
        }
        final ConfigurationSection ks = this.getConfig().getConfigurationSection("kits");
        final List<String> kitNames = (ks != null) ? new ArrayList<String>(ks.getKeys(false)) : new ArrayList<String>();
        if (args.length == 1) {
            final List<String> s = new ArrayList<String>(Arrays.asList("reload", "create", "on", "off"));
            s.addAll(kitNames);
            return s.stream().filter(i -> i.toLowerCase().startsWith(args[0].toLowerCase())).toList();
        }
        if (args.length == 2) {
            if (args[0].equalsIgnoreCase("create")) {
                return Collections.singletonList("<name>");
            }
            if (kitNames.contains(args[0].toLowerCase())) {
                return Arrays.asList("save", "delete");
            }
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("create")) {
            return Arrays.asList("0", "13", "26");
        }
        return Collections.emptyList();
    }
}
