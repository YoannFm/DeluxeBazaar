package me.sedattr.deluxebazaar;

import fr.novadev.novaprofil.api.Profile;
import fr.novadev.novaprofil.api.ProfileAPI;
import fr.novadev.novaprofil.api.ProfileEvent;
import me.sedattr.bazaarapi.events.BazaarItemBuyEvent;
import me.sedattr.deluxebazaar.addons.NovaProfilAddon;
import me.sedattr.deluxebazaar.handlers.DataHandler;
import me.sedattr.deluxebazaar.handlers.OrderHandler;
import me.sedattr.deluxebazaar.listeners.BazaarListeners;
import me.sedattr.deluxebazaar.managers.*;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.Server;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.ServicesManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.*;

class ProfileOrdersTest {
    private static final UUID ACCOUNT = UUID.randomUUID(), FIRST = ACCOUNT, SECOND = UUID.randomUUID(), OTHER = UUID.randomUUID();
    private static UUID active;
    private static boolean firstDeleted, blocked;

    private final Player player = fake(Player.class, Map.of("getUniqueId", ACCOUNT));
    private DeluxeBazaar plugin;
    private BazaarItem item;

    @SuppressWarnings("unchecked")
    private static <T> T fake(Class<T> type, Map<String, Object> results) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class[]{type}, (proxy, method, args) -> {
            Object result = results.get(method.getName());
            if (result instanceof java.util.function.Function<?, ?> function)
                return ((java.util.function.Function<Object[], Object>) function).apply(args);
            if (result != null)
                return result;
            return method.getReturnType() == boolean.class ? false : method.getReturnType() == int.class ? (Object) 0 : null;
        });
    }

    private static java.util.function.Function<Object[], Object> call(java.util.function.Function<Object[], Object> function) {
        return function;
    }

    private static Profile profile(UUID id) {
        if (!id.equals(FIRST) && !id.equals(SECOND))
            return null;
        return new Profile(id, ACCOUNT, "test", 0L, id.equals(FIRST) && firstDeleted ? Profile.State.DELETED : Profile.State.ACTIVE, 0L);
    }

    // JavaPlugin can't be constructed without a server
    @SuppressWarnings("unchecked")
    private static <T> T allocate(Class<T> type) throws Exception {
        Field field = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        field.setAccessible(true);
        return (T) ((sun.misc.Unsafe) field.get(null)).allocateInstance(type);
    }

    @BeforeEach
    void setup() throws Exception {
        active = FIRST;
        firstDeleted = false;
        blocked = false;

        ProfileAPI api = fake(ProfileAPI.class, Map.of(
                "getActiveProfile", call(args -> active == null || !args[0].equals(ACCOUNT) ? null : profile(active)),
                "getProfile", call(args -> profile((UUID) args[0])),
                "getProfiles", call(args -> List.of(profile(FIRST), profile(SECOND))),
                "isFeatureBlocked", call(args -> blocked && args[0].equals(FIRST) && args[1].equals("bazaar")),
                "getMode", "ironman",
                "isSameAccount", call(args -> profile((UUID) args[0]) != null && profile((UUID) args[1]) != null)));
        Field server = Bukkit.class.getDeclaredField("server");
        server.setAccessible(true);
        server.set(null, fake(Server.class, Map.of(
                "getServicesManager", fake(ServicesManager.class, Map.of("load", api)),
                "getOfflinePlayer", player,
                "getPlayer", call(args -> args[0].equals(ACCOUNT) ? player : null))));

        plugin = allocate(DeluxeBazaar.class);
        plugin.players = new ConcurrentHashMap<>();
        plugin.bazaarItems = new ConcurrentHashMap<>();
        plugin.configFile = new YamlConfiguration();
        plugin.itemsFile = new YamlConfiguration();
        plugin.dataHandler = allocate(DataHandler.class);
        plugin.orderHandler = new OrderHandler();
        Field instance = DeluxeBazaar.class.getDeclaredField("instance");
        instance.setAccessible(true);
        instance.set(null, plugin);
        plugin.novaProfilAddon = new NovaProfilAddon();

        item = new BazaarItem("test", null, 10.0, 5.0);
        plugin.bazaarItems.put("test", item);
    }

    private PlayerOrder sell(OfflinePlayer seller, int amount) {
        PlayerOrder order = new PlayerOrder(seller, UUID.randomUUID(), item, OrderType.SELL, 10.0, amount);
        plugin.orderHandler.createOrder(seller, order);
        return order;
    }

    @Test void ordersBelongToTheActiveProfile() {
        PlayerOrder order = sell(player, 10);
        assertEquals(FIRST, order.getPlayer());
        assertEquals(1, PlayerBazaar.of(player).getSellOffers().size());

        active = SECOND;
        assertTrue(PlayerBazaar.of(player).getSellOffers().isEmpty());
        assertNull(PlayerBazaar.getOnlinePlayer(FIRST));
        assertSame(player, PlayerBazaar.getOnlinePlayer(SECOND));
    }

    @Test void tradeBetweenOwnProfilesIsConfigurable() {
        PlayerOrder order = sell(player, 10);
        active = SECOND;

        plugin.configFile.set("profiles.trade_between_own_profiles", false);
        assertEquals(10, plugin.orderHandler.getItemCount(player, "buy", "test", 10.0));
        new BazaarListeners().onItemBuy(new BazaarItemBuyEvent(player, item, 10.0, 4));
        assertEquals(0, order.getFilled());

        plugin.configFile.set("profiles.trade_between_own_profiles", true);
        new BazaarListeners().onItemBuy(new BazaarItemBuyEvent(player, item, 10.0, 4));
        assertEquals(4, order.getFilled());
        assertEquals(6, item.getSellPrices().get(0).getItemAmount());
    }

    @Test void deletedProfileLeavesTheMarket() {
        sell(player, 10);
        sell(fake(OfflinePlayer.class, Map.of("getUniqueId", OTHER)), 3);

        active = null;
        firstDeleted = true;
        plugin.novaProfilAddon.onProfile(new ProfileEvent(ProfileEvent.Type.DELETE, profile(FIRST)));

        assertTrue(plugin.players.get(FIRST).getSellOffers().isEmpty());
        assertEquals(3, item.getSellPrices().get(0).getItemAmount());
        assertEquals(1, item.getSellPrices().get(0).getOrderAmount());
        assertEquals(1, plugin.players.get(OTHER).getSellOffers().size());
    }

    @Test void playerWithoutActiveProfileHasNothing() {
        sell(player, 10);
        active = null;

        assertEquals(PlayerBazaar.NO_PROFILE, PlayerBazaar.getId(player));
        assertTrue(PlayerBazaar.of(player).getSellOffers().isEmpty());
        assertFalse(plugin.players.containsKey(PlayerBazaar.NO_PROFILE));
        assertFalse(new me.sedattr.deluxebazaar.handlers.EconomyHandler().sellEvent(player, item, 1, false));
        assertFalse(new me.sedattr.deluxebazaar.handlers.EconomyHandler().buyEvent(player, item, 1, false));
    }

    @Test void profileModeBlocksTheBazaar() {
        assertFalse(PlayerBazaar.isBlocked(player, false));
        blocked = true;
        assertTrue(PlayerBazaar.isBlocked(player, false));
        assertFalse(new me.sedattr.deluxebazaar.handlers.EconomyHandler().sellEvent(player, item, 1, false));
        assertFalse(new me.sedattr.deluxebazaar.handlers.EconomyHandler().buyEvent(player, item, 1, false));

        active = SECOND;
        assertFalse(PlayerBazaar.isBlocked(player, false));
        active = FIRST;
        plugin.novaProfilAddon = null;
        assertFalse(PlayerBazaar.isBlocked(player, false));
    }

    @Test void blockedPlayerSeesTheirMode() throws Exception {
        List<Object> sent = new java.util.ArrayList<>();
        Player target = fake(Player.class, Map.of("getUniqueId", ACCOUNT, "sendMessage", call(args -> sent.add(args[0]))));
        blocked = true;
        plugin.messagesFile = new YamlConfiguration(); // a file without the new line
        assertTrue(PlayerBazaar.isBlocked(target, true));
        assertEquals(1, sent.size());
        assertTrue(sent.get(0).toString().contains("Ironman") && sent.get(0).toString().contains("bazaar !"), sent.toString());

        plugin.messagesFile.set("blocked_by_profile_mode", "non %profile_mode%");
        PlayerBazaar.isBlocked(target, true);
        assertEquals("non Ironman", sent.get(1));
    }

    @Test void nothingChangesWithoutNovaProfil() {
        plugin.novaProfilAddon = null;
        active = SECOND;
        assertEquals(ACCOUNT, sell(player, 10).getPlayer());
        assertEquals(ACCOUNT, PlayerBazaar.getId(player));
        assertSame(player, PlayerBazaar.getOnlinePlayer(ACCOUNT));
    }
}
