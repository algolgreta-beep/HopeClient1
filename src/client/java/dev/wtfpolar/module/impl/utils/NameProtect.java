package dev.wtfpolar.module.impl.utils;

import dev.wtfpolar.Client;
import dev.wtfpolar.manager.event_impl.TextFactoryEvent;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;

@ModuleInfo(
        name = "Name Protect",
        category = Category.OTHER,
        desc = "Скрывает ваш никнейм"
)
public class NameProtect extends Module {

    public BooleanSetting friends = new BooleanSetting(this,"Скрывать друзей",true);
    public BooleanSetting anarhy = new BooleanSetting(this,"Анархию",false);

    @EventHandler
    public void onEvent(TextFactoryEvent e) {

        if(anarhy.getValue())
        e.replaceRegex("(?ui)Анархия-(?:(?:1\\d{3})|(?:[1-9]\\d{0,2})|2000)", "apple.fun");

        e.replaceText(mc.getSession().getUsername(), "AppleClient");

        e.replaceRegex("funtime", "Успешный проект");

        e.replaceRegex("FunTime.su", "Успешный проект");
        e.replaceRegex("Анархия", "HvH");

        if (friends.getValue()) {
            replaceFriendNames(e);
        }
    }

    private void replaceFriendNames(TextFactoryEvent e) {
        Client.get().friendManager().getFriends().forEach(friend -> e.replaceText(friend, "Friend"));
    }

}
