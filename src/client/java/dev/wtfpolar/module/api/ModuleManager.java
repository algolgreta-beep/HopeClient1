package dev.wtfpolar.module.api;
import dev.wtfpolar.Client;
import dev.wtfpolar.manager.event_impl.EventKey;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.impl.combat.*;
import dev.wtfpolar.module.impl.display.Arrows;
import dev.wtfpolar.module.impl.display.ClickGui;
import dev.wtfpolar.module.impl.display.DynamicIsland;
import dev.wtfpolar.module.impl.display.InterFace;
import dev.wtfpolar.module.impl.display.CustomScoreboard;
import dev.wtfpolar.module.impl.movement.*;
import dev.wtfpolar.module.impl.player.*;
import dev.wtfpolar.module.impl.render.*;
import dev.wtfpolar.module.impl.render.lyrics.KineticLyrics;
import dev.wtfpolar.module.impl.utils.*;
import dev.wtfpolar.module.impl.movement.*;
import dev.wtfpolar.module.impl.player.*;
import dev.wtfpolar.module.impl.render.*;
import dev.wtfpolar.module.impl.render.lyrics.KineticLyrics;
import dev.wtfpolar.module.impl.utils.*;
import java.util.*;
import java.util.stream.Collectors;
public final class ModuleManager extends LinkedHashMap<Class<? extends Module>, Module> {
    public void init() {
        addSorted(
                new AttackAura(),
                new CrystalAura(),
                new AnchorAura(),
                new AutoSwap(),
                new AutoTotem(),
                new ProjectileAimBot(),
                new NoFriendDamage(),
                new NoSlotChange(),
                new HitBoxes(),
                new Criticals(),
                new AntiBot(),
                new TriggerBot(),
                new UseTracker(),
                new Sprint(),
                new NoSlow(),
                new Spider(),
                new NoWeb(),
                new Speed(),
                new AirStuck(),
                new Kodek(),
                new SpearBoost(),
                new dev.wtfpolar.module.impl.movement.WindHop(),
                new ClickGui(),
                new Arrows(),
                new EntityEsp(),
                new NoRender(),
                new SwingAnimation(),
                new SwordAnimation(),
                new GlassHands(),
                new ShaderHands(),
                new Blizzard(),
                new Atmosphere(),
                new GlassVapor(),
                new ShaderEsp(),
                new WorldTweaks(),
                new Gamma(),
                new Particles(),
                new HealthAlert(),
                new BlockEsp(),
                new ChinaHat(),
                new NewYearHat(),
                new Zoom(),
                new Pioneer(),
                 new JumpCircle(),
                 new KineticLyrics(),
                new JumpCube(),
                new Petrik(),
                new CrossHair(),
                new BaseFinder(),
                new BaseFYNDERFT(),
                new Fireflies(),
                new Clawd(),
                new Trajectories(),
                new Svetoch(),
                new ScanWorld(),
                new TotemGhost(),
                new TargetEsp(),
                new LootPickup(),
                new KillEffect(),
                new DamagePopups(),
                new HitBubbles(),
                new CloneTrails(),
                new Shahed(),
                new dev.wtfpolar.visual.SoulAura(),
                new Hands(),
                new InterFace(),
                new dev.wtfpolar.module.impl.display.hud.Hud(),
                new CustomScoreboard(),
                new DynamicIsland(),
                new AutoAccept(),
                new NoPush(),
                new NoDelay(),
                new ClickHelper(),
                new WorldTracker(),
                new InventoryMove(),
                new OpenWalls(),
                new Scaffold(),
                new AutoPenis(),
                new ElytraHelper(),
                new AutoLeave(),
                new AutoTool(),
                new AutoEat(),
                new Nuker(),
                new AuctionHelper(),
                new LockSlot(),
                new FreeCamera(),
                new FreeLook(),
                new PvpSafe(),
                new AppleFarmer(),
                new NameProtect(),
                new SPJoiner(),
                new FakePlayer(),
                new ChestStealer(),
                new AutoClanUpgrade(),
                new AutoStorage(),
                new dev.wtfpolar.module.impl.player.WardenTest(),
                new AutoWardenSP(),
                new AutoSword(),
                new AutoMine(),
                new dev.wtfpolar.module.impl.utils.autowarden.AutoWarden(),
                new dev.wtfpolar.module.impl.utils.autoend.AutoEnd(),
                new dev.wtfpolar.module.impl.render.BlockOverlay(),
                new AuraCrafter(),
                new AutoResell(),
                new ItemScroller(),
                new AutoDuel(),
                new DanjHelper(),
                new AutoInvest(),
                new AutoParser(),
                new AutoPaster(),
                new DeltaAutoBuy(),
                new AutoMilk(),
                new AncientXray(),
                new MineAssistant(),
                new KeyFinder(),
                new WardenESP(),
                new TntTimer(),
                new Ambience(),
                new dev.wtfpolar.module.impl.render.Globals(),
                new ItemReplacer(),
                new dev.wtfpolar.module.impl.render.NameTag(),
                new dev.wtfpolar.module.impl.utils.AetherealHelper()
        );
        this.values().stream()
                .filter(Module::isAutoEnabled)
                .forEach(module -> module.setEnabled(true, false));
        Client.eventHandler().subscribe(this);
    }
    public void addSorted(Module... modules) {
        Arrays.stream(modules)
                .forEach(module -> this.put(module.getClass(), module));
        List<Module> sorted = new ArrayList<>(super.values());
        sorted.sort(Comparator.comparing(Module::getName, String.CASE_INSENSITIVE_ORDER));
        super.clear();
        for (Module module : sorted) super.put(module.getClass(), module);
    }
    public void unregister(Module... modules) {
        Arrays.stream(modules).forEach(module -> this.remove(module.getClass()));
    }
    @EventHandler
    public void onKeyboardPress(EventKey event) {
            this.values().stream()
                    .filter(module -> module.getKey() == event.getKey())

                    .forEach(Module::toggle);
    }
    public <T extends Module> T get(final String name) {
        return this.values().stream()
                .filter(module -> module.getName().equalsIgnoreCase(name))
                .map(module -> (T) module)
                .findFirst()
                .orElse(null);
    }
    public <T extends Module> T get(final Class<T> clazz) {
        Module exact = super.get(clazz);
        if (exact != null) return clazz.cast(exact);
        for (Module module : super.values()) {
            if (clazz.isInstance(module)) return clazz.cast(module);
        }
        return null;
    }
    public List<Module> get(final Category category) {
        return this.values().stream()
                .filter(module -> module.getCategory() == category)
                .collect(Collectors.toList());
    }
    public Module getModule(String name) {
        return this.values().stream()
                .filter(module -> module.getName().equalsIgnoreCase(name))
                .findFirst()
                .orElse(null);
    }
    @Override
    public Collection<Module> values() {
        return super.values();
    }
}
