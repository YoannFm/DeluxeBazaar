package me.sedattr.deluxebazaar.managers;

import com.google.common.collect.Maps;
import lombok.Getter;
import lombok.Setter;
import me.sedattr.deluxebazaar.DeluxeBazaar;
import me.sedattr.deluxebazaar.addons.NovaProfilAddon;
import me.sedattr.deluxebazaar.others.PlaceholderUtil;
import me.sedattr.deluxebazaar.others.Utils;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;

@Getter
public class PlayerBazaar {
    // Used for players that are choosing or loading their profile, it never has any order
    public static final UUID NO_PROFILE = new UUID(0L, 0L);

    private final UUID player;
    private @Setter List<PlayerOrder> buyOrders = new ArrayList<>();
    private @Setter List<PlayerOrder> sellOffers = new ArrayList<>();
    private @Setter String mode = DeluxeBazaar.getInstance().configFile.getString("settings.default_mode", "direct");
    private @Setter String category = DeluxeBazaar.getInstance().configFile.getString("settings.default_category", "mining");
    private @Setter HashMap<String, Integer> sellableItems = Maps.newHashMap();

    public PlayerBazaar(OfflinePlayer player) {
        this(getId(player));
    }

    public PlayerBazaar(UUID uuid) {
        this.player = uuid;

        if (!uuid.equals(NO_PROFILE))
            DeluxeBazaar.getInstance().players.putIfAbsent(uuid, this);
    }

    // uuid of the active profile, or of the player when NovaProfil is not used
    public static UUID getId(OfflinePlayer player) {
        return DeluxeBazaar.getInstance().novaProfilAddon == null ? player.getUniqueId() : DeluxeBazaar.getInstance().novaProfilAddon.getProfileId(player.getUniqueId());
    }

    public static PlayerBazaar of(OfflinePlayer player) {
        return of(getId(player));
    }

    public static PlayerBazaar of(UUID uuid) {
        PlayerBazaar playerBazaar = DeluxeBazaar.getInstance().players.get(uuid);
        if (playerBazaar != null)
            return playerBazaar;

        playerBazaar = new PlayerBazaar(uuid);
        return DeluxeBazaar.getInstance().players.getOrDefault(uuid, playerBazaar);
    }

    // null if the player is offline or is using another profile
    public static Player getOnlinePlayer(UUID uuid) {
        return DeluxeBazaar.getInstance().novaProfilAddon == null ? Bukkit.getPlayer(uuid) : DeluxeBazaar.getInstance().novaProfilAddon.getOnlinePlayer(uuid);
    }

    // sends a message if the profile mode of the player blocks the bazaar
    public static boolean isBlocked(Player player, boolean sendMessage) {
        NovaProfilAddon addon = DeluxeBazaar.getInstance().novaProfilAddon;
        if (addon == null || !addon.isBazaarBlocked(player.getUniqueId()))
            return false;

        if (sendMessage) {
            // a messages.yml made before NovaProfil support doesn't have this line
            DeluxeBazaar.getInstance().messagesFile.addDefault("blocked_by_profile_mode", "&8[&cBazaar&8] &7Tu es en mode &f%profile_mode%&7, tu n'as pas accès au bazaar !");
            Utils.sendMessage(player, "blocked_by_profile_mode", new PlaceholderUtil().addPlaceholder("%profile_mode%", addon.getModeName(player.getUniqueId())));
        }
        return true;
    }

    // is it the same seller/buyer? players can't trade with their own orders
    public static boolean isOwn(UUID uuid, UUID other) {
        return uuid.equals(other) || DeluxeBazaar.getInstance().novaProfilAddon != null && DeluxeBazaar.getInstance().novaProfilAddon.isTradeBlocked(uuid, other);
    }

    // orders that the player can't trade with
    public static List<PlayerOrder> getOwnOrders(OfflinePlayer player, OrderType type) {
        List<PlayerOrder> orders = new ArrayList<>();
        UUID id = getId(player);
        for (UUID uuid : DeluxeBazaar.getInstance().novaProfilAddon == null ? List.of(id) : DeluxeBazaar.getInstance().novaProfilAddon.getTradeBlockedProfiles(id)) {
            PlayerBazaar playerBazaar = DeluxeBazaar.getInstance().players.get(uuid);
            if (playerBazaar != null)
                orders.addAll(type.equals(OrderType.BUY) ? playerBazaar.getBuyOrders() : playerBazaar.getSellOffers());
        }
        return orders;
    }
}