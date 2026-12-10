package dev.wtfpolar.module.impl.display;

import org.joml.Vector2f;
import dev.wtfpolar.manager.event_impl.EventDisplay;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.manager.event_impl.EventUpdate;
import dev.wtfpolar.manager.event_impl.MousePressEvent;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.*;
import dev.wtfpolar.module.impl.display.interfaceimpl.*;
import dev.wtfpolar.module.impl.player.ClickHelper;
import dev.wtfpolar.utils.other.Instance;
import dev.wtfpolar.utils.render.ScreenBlur;

import java.io.PrintStream;

@ModuleInfo(
        name = "Inter Face",
        desc = "Настройка интерфейса (HUD) клиента",
        category = Category.RENDER,
        autoEnabled = true
)
public class InterFace extends Module {
    public DragSetting armorDrag = new DragSetting(this, "Armor", new Vector2f(10, 110));
    public DragSetting inventoryDrag = new DragSetting(this, "Inventory", new Vector2f(10, 150));
    public DragSetting hotbarDrag = new DragSetting(this, "Hotbar", new Vector2f(10, 235));
    public DragSetting staffDrag = new DragSetting(this, "Staff", new Vector2f(200, 50));
    public DragSetting cooldownDrag = new DragSetting(this, "Cooldowns", new Vector2f(200, 90));
    public DragSetting networkDrag = new DragSetting(this, "Network", new Vector2f(200, 140));
    public DragSetting haloArray = new DragSetting(this, "Halo ArrayList", new Vector2f(-1, -1), false);
    public DragSetting haloCoordinates = new DragSetting(this, "Halo Coordinates", new Vector2f(-1, -1), false);
    public DragSetting haloPotions = new DragSetting(this, "Halo Potions", new Vector2f(-1, -1), false);
    public DragSetting haloStaff = new DragSetting(this, "Halo Staff", new Vector2f(-1, -1), false);
    public DragSetting haloCooldowns = new DragSetting(this, "Halo Cooldowns", new Vector2f(-1, -1), false);
    public DragSetting haloTarget = new DragSetting(this, "Halo Target", new Vector2f(-1, -1), false);
    public DragSetting haloNotifications = new DragSetting(this, "Halo Notifications", new Vector2f(-1, -1), false);

    public static InterFace getInstance() {
        return Instance.get(InterFace.class);
    }

    public MultiBooleanSetting element = new MultiBooleanSetting(this, "Элементы",
            new BooleanSetting("Ватермарка", true),
            new BooleanSetting("Бинды", true),
            new BooleanSetting("Зелья", true),
            new BooleanSetting("Кулдауны", true),
            new BooleanSetting("Стафф", true),
            new BooleanSetting("Таргет худ", true),
            new BooleanSetting("Кд противника", true),
            new BooleanSetting("Инвентарь", false),
            new BooleanSetting("Бинды предметов", true),
            new BooleanSetting("Уведомления", true),
            new BooleanSetting("Music Player", true),
            new BooleanSetting("Броня", true),
            new BooleanSetting("Ведомости", true));

    public static String hudElementName(String id) {
        if (id == null) return null;
        return switch (id) {
            case "watermark" -> "Ватермарка";
            case "keybinds" -> "Бинды";
            case "potions" -> "Зелья";
            case "cooldowns" -> "Кулдауны";
            case "staffs" -> "Стафф";
            case "target" -> "Таргет худ";
            case "Target" -> "Кд противника";
            case "inventory" -> "Инвентарь";
            case "serverbinds" -> "Бинды предметов";
            case "toasts" -> "Уведомления";
            case "music" -> "Music Player";
            case "armor" -> "Броня";
            case "warden" -> "Ведомости";
            default -> null;
        };
    }

    public ModeSetting hudIconStyle = new ModeSetting(this, "Иконки HUD", "Новые", "Контурные", "Классические");
    public SliderSetting volume = new SliderSetting(this, "Громкость уведомления", 0.5F, 0.1F, 1.0F, 0.1F);
    public ModeSetting typeNotify = new ModeSetting(this, "Тип уведомления",
            "Первый", "Второй", "Третий");

    public SliderSetting sizeHud = new SliderSetting(this,"Размер интерфейса",1.0F,0.5F,1.5F,0.05F);
    public SliderSetting alphaHUD = new SliderSetting(this,"Прозрачность худа",0.6F,0.0F,0.9F,0.1F);

    public DragSetting waterMark = new DragSetting(this, "WaterMark", new Vector2f(10, 10));
    public DragSetting information = new DragSetting(this, "Information", new Vector2f(10, 30));
    public DragSetting keyBind = new DragSetting(this, "Key Binds", new Vector2f(10, 50));
    public DragSetting potion = new DragSetting(this, "Potions", new Vector2f(90, 50));
    public DragSetting music = new DragSetting(this, "Music Player", new Vector2f(10, 400));
    public DragSetting notifications = new DragSetting(this, "Notifications", new Vector2f(0, 200));
    public DragSetting targetHudDrag = new DragSetting(this, "Target Hud", new Vector2f(90, 40));
    public DragSetting itemHud = new DragSetting(this, "Item hud", new Vector2f(200, 90));
    public DragSetting useTracker = new DragSetting(this, "Use Tracker", new Vector2f(200, 120));


    public InterFace() {
        for (DragSetting drag : new DragSetting[]{armorDrag, inventoryDrag, hotbarDrag,
                staffDrag, cooldownDrag, networkDrag, haloArray, haloCoordinates,
                haloPotions, haloStaff, haloCooldowns, haloTarget, haloNotifications,
                waterMark, information, potion, music, notifications,
                targetHudDrag, itemHud, useTracker}) {
            drag.setVisible(() -> false);
        }
        for (DragSetting drag : new DragSetting[]{armorDrag, inventoryDrag, hotbarDrag,
                staffDrag, cooldownDrag, networkDrag, music, itemHud, useTracker}) {
            drag.active = false;
        }
        notifications.lockX = true;
        for (DragSetting drag : new DragSetting[]{keyBind, notifications, targetHudDrag}) {
            drag.setVisible(() -> false);
            drag.active = false;
        }
        sizeHud.setVisible(() -> false);
        alphaHUD.setVisible(() -> false);
        ScreenBlur.setBlurAllowed(true);
    }

    public static void syncBlurToggle() {
        ScreenBlur.setBlurAllowed(true);
    }


    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (!ScreenBlur.isBlurAllowed()) syncBlurToggle();
    }

    private DragSetting[] allDrags;

    @EventHandler
    public void onDisplayEvent(EventDisplay eventDisplay) {
        if (mc.player == null || mc.world == null || !isEnabled()) return;

        if (allDrags == null) allDrags = new DragSetting[]{armorDrag, inventoryDrag, hotbarDrag,
                staffDrag, cooldownDrag, networkDrag, haloArray, haloCoordinates, haloPotions,
                haloStaff, haloCooldowns, haloTarget, haloNotifications, waterMark, information,
                potion, keyBind, notifications, targetHudDrag, itemHud, useTracker, music};
        for (DragSetting drag : allDrags) drag.active = false;
    }

}
