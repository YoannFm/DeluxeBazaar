package me.sedattr.deluxebazaar.addons;

import fr.novadev.novaprofil.api.Profile;
import fr.novadev.novaprofil.api.ProfileAPI;
import fr.novadev.novaprofil.api.ProfileEvent;
import me.sedattr.deluxebazaar.DeluxeBazaar;
import me.sedattr.deluxebazaar.managers.OrderType;
import me.sedattr.deluxebazaar.managers.PlayerBazaar;
import me.sedattr.deluxebazaar.managers.PlayerOrder;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public class NovaProfilAddon implements Listener {
    // null if NovaProfil can't reach its database, it refuses all players then
    private final ProfileAPI api = Bukkit.getServicesManager().load(ProfileAPI.class);

    public UUID getProfileId(UUID account) {
        if (api == null)
            return PlayerBazaar.NO_PROFILE;

        Profile profile = api.getActiveProfile(account);
        if (profile != null)
            return profile.getId();
        if (Bukkit.getPlayer(account) != null)
            return PlayerBazaar.NO_PROFILE;

        // offline player, the first profile of old players keeps their uuid
        profile = api.getSelectedProfile(account);
        return profile == null ? account : profile.getId();
    }

    public Player getOnlinePlayer(UUID profileId) {
        Profile profile = api == null ? null : api.getProfile(profileId);
        if (profile == null)
            return null;

        Profile active = api.getActiveProfile(profile.getAccount());
        return active != null && active.getId().equals(profileId) ? Bukkit.getPlayer(profile.getAccount()) : null;
    }

    public boolean isTradeBlocked(UUID profileId, UUID otherId) {
        return api != null && !isTradeAllowed() && api.isSameAccount(profileId, otherId);
    }

    public List<UUID> getTradeBlockedProfiles(UUID profileId) {
        Profile profile = api == null || isTradeAllowed() ? null : api.getProfile(profileId);
        if (profile == null)
            return List.of(profileId);

        return api.getProfiles(profile.getAccount()).stream().map(Profile::getId).toList();
    }

    // mode of the active profile, for the messages: ironman -> Ironman
    public String getModeName(UUID account) {
        Profile profile = api == null ? null : api.getActiveProfile(account);
        String mode = profile == null ? null : api.getMode(profile.getId());
        return mode == null || mode.isEmpty() ? "" : mode.substring(0, 1).toUpperCase(Locale.ROOT) + mode.substring(1);
    }

    // the mode of the active profile can block the bazaar (modes.yml of NovaProfil)
    public boolean isBazaarBlocked(UUID account) {
        Profile profile = api == null ? null : api.getActiveProfile(account);
        return profile != null && api.isFeatureBlocked(profile.getId(), "bazaar");
    }

    private boolean isTradeAllowed() {
        return DeluxeBazaar.getInstance().configFile.getBoolean("profiles.trade_between_own_profiles", true);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onProfile(ProfileEvent e) {
        if (e.getType() == ProfileEvent.Type.DELETE)
            deleteOrders(e.getProfile());
    }

    // profiles can be deleted while this server is offline
    public void deleteOldOrders() {
        if (api == null)
            return;

        for (UUID uuid : new ArrayList<>(DeluxeBazaar.getInstance().players.keySet())) {
            Profile profile = api.getProfile(uuid);
            if (profile != null && !profile.isUsable())
                deleteOrders(profile);
        }
    }

    // nobody gets the items and coins back, but they are written to the log
    private void deleteOrders(Profile profile) {
        PlayerBazaar playerBazaar = DeluxeBazaar.getInstance().players.get(profile.getId());
        if (playerBazaar == null)
            return;

        List<PlayerOrder> orders = new ArrayList<>(playerBazaar.getBuyOrders());
        orders.addAll(playerBazaar.getSellOffers());
        for (PlayerOrder order : orders) {
            // filled orders are not in the market anymore
            if (order.getFilled() < order.getAmount())
                DeluxeBazaar.getInstance().orderHandler.deleteOrder(Bukkit.getOfflinePlayer(profile.getAccount()), order);

            boolean isBuy = order.getType().equals(OrderType.BUY);
            int left = order.getAmount() - order.getFilled();
            int collectable = order.getFilled() - order.getCollected();
            DeluxeBazaar.getInstance().dataHandler.writeToLog("[PROFILE DELETED] " + profile.getName() + " (" + profile.getId() + ", player " + profile.getAccount() + ") lost " + order.getAmount() + "x " + order.getItem().getName() + (isBuy ? " buy order" : " sell offer")
                    + ". (" + (isBuy ? left : collectable) * order.getPrice() + " coins, " + (isBuy ? collectable : left) + " items)");
        }

        playerBazaar.getBuyOrders().clear();
        playerBazaar.getSellOffers().clear();
    }
}
