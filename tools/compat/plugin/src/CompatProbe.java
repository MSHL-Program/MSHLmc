import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.ProtocolLibrary;
import com.comphenix.protocol.events.*;
import java.util.*;
import me.clip.placeholderapi.PlaceholderAPI;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.permission.Permission;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.plugin.java.JavaPlugin;

/** 플러그인이 실제로 서로 이어져 동작하는지 확인하는 시험용 플러그인입니다. */
public final class CompatProbe extends JavaPlugin implements Listener {
    private int offMain, digPackets;
    private final List<String> events = new ArrayList<>();

    @Override public void onEnable() {
        Bukkit.getPluginManager().registerEvents(this, this);
        new PlaceholderExpansion() {
            @Override public String getIdentifier() { return "probe"; }
            @Override public String getAuthor() { return "MSHL"; }
            @Override public String getVersion() { return "1.0"; }
            @Override public String onRequest(OfflinePlayer p, String id) { return id + ":" + p.getName(); }
        }.register();
        // 보내는 패킷의 내용을 바꾸고, 받는 패킷을 셉니다.
        ProtocolLibrary.getProtocolManager().addPacketListener(new PacketAdapter(this, PacketType.Play.Server.SET_ACTION_BAR_TEXT) {
            @Override public void onPacketSending(PacketEvent e) {
                e.getPacket().getChatComponents().write(0, com.comphenix.protocol.wrappers.WrappedChatComponent.fromText("CHANGED_BY_PROTOCOLLIB"));
            }
        });
        ProtocolLibrary.getProtocolManager().addPacketListener(new PacketAdapter(this, PacketType.Play.Client.BLOCK_DIG) {
            @Override public void onPacketReceiving(PacketEvent e) { digPackets++; }
        });
    }

    private void see(Event e, Player p, String extra) {
        if (!Bukkit.isPrimaryThread()) offMain++;
        if (p.getName().equals("User")) events.add(e.getEventName() + extra);
    }
    @EventHandler(priority = EventPriority.MONITOR) public void a(BlockBreakEvent e) { see(e, e.getPlayer(), ":" + e.getBlock().getType() + ":" + e.isCancelled()); }
    @EventHandler(priority = EventPriority.MONITOR) public void b(BlockPlaceEvent e) { see(e, e.getPlayer(), ":" + e.getBlock().getType() + ":" + e.isCancelled()); }
    @EventHandler(priority = EventPriority.MONITOR) public void c(PlayerTeleportEvent e) { see(e, e.getPlayer(), ":" + e.getCause() + ":" + e.getTo().getWorld().getName()); }
    @EventHandler(priority = EventPriority.MONITOR) public void d(PlayerChangedWorldEvent e) { see(e, e.getPlayer(), ":" + e.getFrom().getName()); }
    @EventHandler(priority = EventPriority.MONITOR) public void f(PlayerDropItemEvent e) { see(e, e.getPlayer(), ":" + e.getItemDrop().getItemStack().getType()); }
    @EventHandler(priority = EventPriority.MONITOR) public void g(PlayerJoinEvent e) { see(e, e.getPlayer(), ""); }
    @EventHandler(priority = EventPriority.MONITOR) public void h(PlayerRespawnEvent e) { see(e, e.getPlayer(), ""); }
    @EventHandler public void click(InventoryClickEvent e) {
        see(e, (Player) e.getWhoClicked(), ":" + e.getSlot());
        if (e.getView().getTitle().equals("PROBE_MENU")) { e.setCancelled(true); e.getWhoClicked().sendMessage("MENU_CLICK " + e.getSlot() + " " + e.getCurrentItem().getType()); }
    }

    @Override public boolean onCommand(CommandSender s, Command c, String l, String[] a) {
        switch (a[0]) {
            case "papi" -> s.sendMessage("PAPI " + PlaceholderAPI.setPlaceholders((Player) s, "%probe_hello%"));
            case "vault" -> {
                Economy eco = getServer().getServicesManager().getRegistration(Economy.class).getProvider();
                Permission perm = getServer().getServicesManager().getRegistration(Permission.class).getProvider();
                double before = eco.getBalance((Player) s); eco.depositPlayer((Player) s, 7.5);
                s.sendMessage("VAULT " + eco.getName() + " +" + (eco.getBalance((Player) s) - before) + " " + perm.getName() + " " + perm.getPrimaryGroup((Player) s));
            }
            case "perm" -> s.sendMessage("PERM " + s.hasPermission("probe.vip"));
            case "bar" -> ((Player) s).sendActionBar(net.kyori.adventure.text.Component.text("ORIGINAL"));
            case "menu" -> {
                Inventory inv = Bukkit.createInventory(null, 9, "PROBE_MENU");
                inv.setItem(3, new ItemStack(Material.DIAMOND)); ((Player) s).openInventory(inv);
            }
            case "block" -> s.sendMessage("BLOCK " + Bukkit.getWorld(a[1]).getBlockAt(Integer.parseInt(a[2]), Integer.parseInt(a[3]), Integer.parseInt(a[4])).getType());
            case "async" -> Bukkit.getScheduler().runTaskAsynchronously(this, () -> {
                boolean off = !Bukkit.isPrimaryThread();
                Bukkit.getScheduler().runTask(this, () -> s.sendMessage("ASYNC " + off + " " + Bukkit.isPrimaryThread()));
            });
            case "report" -> { getLogger().info("EVENTS " + String.join(" ", events)); getLogger().info("OFFMAIN " + offMain + " DIG " + (digPackets > 0)); }
        }
        return true;
    }
}
