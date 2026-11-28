package com.example.darkiridium.client.account;

import com.example.darkiridium.Darkiridium;
import com.example.darkiridium.client.mixin.MinecraftAccessor;
import com.mojang.authlib.minecraft.UserApiService;
import com.mojang.authlib.yggdrasil.ProfileResult;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.gui.screens.social.PlayerSocialManager;
import net.minecraft.client.multiplayer.ProfileKeyPairManager;
import net.minecraft.client.multiplayer.chat.report.ReportEnvironment;
import net.minecraft.client.multiplayer.chat.report.ReportingContext;
import net.minecraft.client.telemetry.ClientTelemetryManager;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

public final class AccountManager {
    private static final AccountManager INSTANCE = new AccountManager();
    private final AccountStore store = new AccountStore(FabricLoader.getInstance().getConfigDir()
            .resolve("darkiridium/accounts.json"));
    private AccountStore.State state = new AccountStore.State(List.of(), null);
    private Session launcher;
    private boolean initialized;
    private boolean readable = true;
    private boolean offline;
    private String error;

    private AccountManager() {}

    public static AccountManager get() { return INSTANCE; }

    public void initialize() {
        if (initialized) return;
        Minecraft client = Minecraft.getInstance();
        MinecraftAccessor accessor = (MinecraftAccessor) client;
        launcher = new Session(client.getUser(), accessor.darkiridium$getUserApiService(),
                accessor.darkiridium$getProfileFuture(), accessor.darkiridium$getUserPropertiesFuture(),
                client.getPlayerSocialManager(), client.getProfileKeyPairManager(),
                client.getTelemetryManager(), client.getReportingContext());
        initialized = true;
        try {
            state = store.load();
            if (state.selected() != null) applyOffline(new OfflineAccount(state.selected()));
        } catch (IOException exception) {
            readable = false;
            error = "darkiridium.accounts.load_error";
            Darkiridium.LOGGER.error("Could not read Dark Iridium accounts; preserving the existing file", exception);
        }
    }

    public List<OfflineAccount> accounts() { return state.accounts(); }
    public String selected() { return state.selected(); }
    public String launcherName() { return launcher.user().getName(); }
    public String error() { return error; }
    public boolean isOffline() { return offline; }

    public boolean add(String name) {
        if (!OfflineAccount.isValidName(name)) return fail("darkiridium.accounts.invalid_name");
        if (accounts().stream().anyMatch(account -> account.name().equalsIgnoreCase(name)))
            return fail("darkiridium.accounts.duplicate");
        if (accounts().size() >= AccountStore.MAX_ACCOUNTS) return fail("darkiridium.accounts.limit");
        List<OfflineAccount> next = new ArrayList<>(accounts());
        OfflineAccount account = new OfflineAccount(name);
        next.add(account);
        if (!save(new AccountStore.State(next, name))) return false;
        applyOffline(account);
        return true;
    }

    public boolean select(OfflineAccount account) {
        if (!accounts().contains(account)) return false;
        if (!save(new AccountStore.State(accounts(), account.name()))) return false;
        applyOffline(account);
        return true;
    }

    public boolean restoreLauncher() {
        if (!save(new AccountStore.State(accounts(), null))) return false;
        apply(launcher);
        offline = false;
        Darkiridium.LOGGER.info("Dark Iridium restored launcher profile: {}", Minecraft.getInstance().getUser().getName());
        return true;
    }

    public boolean remove(OfflineAccount account) {
        if (!accounts().contains(account)) return false;
        List<OfflineAccount> next = new ArrayList<>(accounts());
        next.remove(account);
        boolean active = account.name().equals(selected());
        if (!save(new AccountStore.State(next, active ? null : selected()))) return false;
        if (active) {
            apply(launcher);
            offline = false;
        }
        return true;
    }

    private boolean save(AccountStore.State next) {
        if (Minecraft.getInstance().level != null) return fail("darkiridium.accounts.in_world");
        if (!readable) return fail("darkiridium.accounts.load_error");
        try {
            store.save(next);
            state = next;
            error = null;
            return true;
        } catch (IOException exception) {
            Darkiridium.LOGGER.error("Could not save Dark Iridium accounts", exception);
            return fail("darkiridium.accounts.save_error");
        }
    }

    private boolean fail(String key) { error = key; return false; }

    private void applyOffline(OfflineAccount account) {
        Minecraft client = Minecraft.getInstance();
        User user = new User(account.name(), account.uuid(), "0", Optional.empty(), Optional.empty());
        UserApiService service = UserApiService.OFFLINE;
        apply(new Session(user, service, CompletableFuture.completedFuture(null),
                CompletableFuture.completedFuture(UserApiService.OFFLINE_PROPERTIES),
                new PlayerSocialManager(client, service), ProfileKeyPairManager.EMPTY_KEY_MANAGER,
                new ClientTelemetryManager(client, service, user), ReportingContext.create(ReportEnvironment.local(), service)));
        offline = true;
        Darkiridium.LOGGER.info("Dark Iridium selected offline profile: {} ({})", client.getUser().getName(), client.getUser().getProfileId());
    }

    private void apply(Session session) {
        Minecraft client = Minecraft.getInstance();
        if (client.level != null) throw new IllegalStateException("Cannot switch accounts inside a world");
        if (offline) client.getTelemetryManager().close();
        MinecraftAccessor accessor = (MinecraftAccessor) client;
        accessor.darkiridium$setUser(session.user());
        accessor.darkiridium$setUserApiService(session.service());
        accessor.darkiridium$setProfileFuture(session.profile());
        accessor.darkiridium$setUserPropertiesFuture(session.properties());
        accessor.darkiridium$setPlayerSocialManager(session.social());
        accessor.darkiridium$setProfileKeyPairManager(session.keys());
        accessor.darkiridium$setTelemetryManager(session.telemetry());
        accessor.darkiridium$setReportingContext(session.reporting());
    }

    private record Session(User user, UserApiService service, CompletableFuture<ProfileResult> profile,
                           CompletableFuture<UserApiService.UserProperties> properties, PlayerSocialManager social,
                           ProfileKeyPairManager keys, ClientTelemetryManager telemetry, ReportingContext reporting) {}
}
