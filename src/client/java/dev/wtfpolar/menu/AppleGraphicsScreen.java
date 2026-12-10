package dev.wtfpolar.menu;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.option.VideoOptionsScreen;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.TextWidget;

public final class AppleGraphicsScreen extends AppleWrappedOptionsScreen {
   private final List<ClickableWidget> extras = new ArrayList<>();

   public AppleGraphicsScreen(Screen parent, MinecraftClient client) {
      super(new VideoOptionsScreen(parent, client, client.options));
      this.extras.addAll(SodiumOptionsBridge.build());
   }

   @Override
   protected List<Item> items() {
      List<Item> out = super.items();
      for (ClickableWidget widget : this.extras) {
         out.add(new Item(widget, widget instanceof TextWidget, true));
      }
      return out;
   }

   @Override
   protected void goBack() {
      SodiumOptionsBridge.apply();
      super.goBack();
   }
}
