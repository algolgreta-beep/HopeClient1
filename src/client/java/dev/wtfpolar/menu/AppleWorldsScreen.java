package dev.wtfpolar.menu;

import com.mojang.datafixers.util.Pair;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import javax.imageio.ImageIO;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.world.CreateWorldScreen;
import net.minecraft.client.gui.screen.world.EditWorldScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.toast.SystemToast;
import net.minecraft.client.world.GeneratorOptionsHolder;
import net.minecraft.util.WorldSavePath;
import net.minecraft.world.GameMode;
import net.minecraft.world.level.LevelInfo;
import net.minecraft.world.level.storage.LevelStorage;
import net.minecraft.world.level.storage.LevelSummary;
import dev.wtfpolar.menu.gfx.MenuGL;
import dev.wtfpolar.menu.gfx.TextCache;

public class AppleWorldsScreen extends AppleScreenBase {
   private static final float ROW_STEP = 88.0F, ROW_H = 80.0F;
   private static final SimpleDateFormat DATE = new SimpleDateFormat("dd.MM.yyyy, HH:mm", Locale.ROOT);

   private CompletableFuture<List<LevelSummary>> loading;
   private List<LevelSummary> worlds = List.of();
   private String loadError;
   private String selected;
   private String deleteArmed;
   private long deleteArmedUntil;

   private final MenuTextField search = this.textField(32, c -> c >= ' ' && c != 127);
   private final Map<String, float[]> rowAnim = new HashMap<>();
   private final Map<String, Icon> icons = new HashMap<>();
   private float scroll;
   private float scrollTarget;

   public AppleWorldsScreen(Screen parent) {
      super("Worlds", parent);
   }

   @Override
   protected void init() {
      this.reload();
   }

   private void reload() {
      this.loadError = null;
      try {
         LevelStorage storage = this.client.getLevelStorage();
         LevelStorage.LevelList list = storage.getLevelList();
         this.loading = list.isEmpty() ? CompletableFuture.completedFuture(List.of()) : storage.loadSummaries(list);
      } catch (Exception e) {
         this.loading = null;
         this.worlds = List.of();
         this.loadError = "Couldn't read the saves folder";
      }
   }

   private void pollLoading() {
      if (this.loading != null && this.loading.isDone()) {
         try {
            List<LevelSummary> list = new ArrayList<>(this.loading.join());
            Collections.sort(list);
            this.worlds = list;
         } catch (Exception e) {
            this.worlds = List.of();
            this.loadError = "Couldn't load worlds";
         }
         this.loading = null;
         if (this.selected != null && this.find(this.selected) == null) {
            this.selected = null;
         }
         for (Icon icon : this.icons.values()) {
            deleteTexture(icon.tex);
         }
         this.icons.clear();
      }
   }

   @Override
   public void removed() {
      for (Icon icon : this.icons.values()) {
         deleteTexture(icon.tex);
      }
      this.icons.clear();
   }

   @Override
   protected void openVanilla() {
      AppleServersScreen.vanilla = true;
      this.client.setScreen(new SelectWorldScreen(this.parent));
   }

   @Override
   protected String headerTitle() {
      return "Worlds";
   }

   @Override
   protected String headerCount() {
      return String.valueOf(this.worlds.size());
   }

   @Override
   protected String headerChip() {
      if (this.loading != null) {
         return "Loading…";
      }
      if (this.worlds.isEmpty()) {
         return null;
      }
      long last = 0L;
      for (LevelSummary s : this.worlds) {
         last = Math.max(last, s.getLastPlayed());
      }
      return last <= 0L ? null : "Last played " + ago(last);
   }

   @Override
   protected int headerChipDot() {
      return this.loading != null ? YELLOW : GREEN;
   }

   private LevelSummary find(String name) {
      for (LevelSummary s : this.worlds) {
         if (s.getName().equals(name)) {
            return s;
         }
      }
      return null;
   }

   private List<LevelSummary> filtered() {
      String q = this.search.text.trim().toLowerCase(Locale.ROOT);
      if (q.isEmpty()) {
         return this.worlds;
      }
      List<LevelSummary> out = new ArrayList<>();
      for (LevelSummary s : this.worlds) {
         if (s.getDisplayName().toLowerCase(Locale.ROOT).contains(q) || s.getName().toLowerCase(Locale.ROOT).contains(q)) {
            out.add(s);
         }
      }
      return out;
   }


   @Override
   protected void renderColumn(float dt) {
      this.pollLoading();
      float x = COL_X;
      float w = COL_W;
      this.label("Search", x, 300.0F);
      this.field(this.search, x, 312.0F, w, F_SEARCH, "Search worlds", dt);
      this.primaryButton("create", x, 364.0F, w, F_PLUS, "Create new world", this::create, dt);

      LevelSummary sel = this.selected == null ? null : this.find(this.selected);
      this.label("Selected world", x, 448.0F);
      float prev = MenuGL.alpha();
      MenuGL.setAlpha(prev * (sel != null ? 1.0F : 0.45F));
      boolean canPlay = sel != null && !sel.isUnavailable();
      this.button("play", x, 460.0F, w, F_PLAY, sel != null ? "Play " + this.safe(sel.getDisplayName()) : "Play selected", ACCENT, TEXT, canPlay ? () -> this.play(sel) : null, dt);
      this.button("edit", x, 512.0F, w, F_EDIT, "Edit", -10985354, TEXT, sel != null && sel.isEditable() ? () -> this.edit(sel) : null, dt);
      this.button("recreate", x, 564.0F, w, F_RECYCLE, "Re-create", -10985354, TEXT, sel != null && sel.isRecreatable() ? () -> this.recreate(sel) : null, dt);
      boolean armed = sel != null && sel.getName().equals(this.deleteArmed) && System.currentTimeMillis() < this.deleteArmedUntil;
      this.button("delete", x, 616.0F, w, F_TRASH, armed ? "Click again to delete" : "Delete", RED, armed ? -3118731 : RED, sel != null && sel.isDeletable() ? () -> this.requestDelete(sel) : null, dt);
      MenuGL.setAlpha(prev);

      this.label("List", x, 700.0F);
      this.button("refresh", x, 712.0F, w, F_REFRESH, "Refresh", -10985354, TEXT, () -> {
         this.reload();
         this.setStatus("Refreshing…");
      }, dt);
   }


   @Override
   protected void renderList(float dt) {
      if (this.loadError != null) {
         this.renderEmpty(this.loadError, "Check your .minecraft/saves folder");
         return;
      }
      if (this.loading != null && this.worlds.isEmpty()) {
         int dots = (int) (this.time * 3.0F) % 4;
         this.renderEmpty("Loading worlds" + ".".repeat(dots), "Reading your saves");
         return;
      }
      List<LevelSummary> list = this.filtered();
      if (list.isEmpty()) {
         if (this.worlds.isEmpty()) {
            this.renderEmpty("No worlds yet", "Create one with the button on the left");
         } else {
            this.renderEmpty("Nothing found", "No world matches “" + this.search.text.trim() + "”");
         }
         return;
      }

      float content = list.size() * ROW_STEP;
      float maxScroll = Math.max(0.0F, content - (LIST_BOTTOM - LIST_TOP) + 8.0F);
      this.scrollTarget = Math.max(0.0F, Math.min(maxScroll, this.scrollTarget));
      this.scroll += (this.scrollTarget - this.scroll) * (1.0F - (float) Math.exp(-dt * 16.0F));
      MenuGL.setClip(LIST_X, LIST_TOP, LIST_W, LIST_BOTTOM - LIST_TOP, this.scroll > 1.0F ? 24.0F : 0.0F, maxScroll > 0.0F ? 28.0F : 0.0F);
      boolean overList = this.overList();
      List<String> seen = new ArrayList<>();

      for (int i = 0; i < list.size(); i++) {
         LevelSummary s = list.get(i);
         seen.add(s.getName());
         float itemY = LIST_TOP + 4.0F + i * ROW_STEP - this.scroll;
         float[] anim = this.rowAnim.computeIfAbsent(s.getName(), k -> new float[]{itemY + 12.0F, 0.0F});
         anim[0] += (itemY - anim[0]) * (1.0F - (float) Math.exp(-dt * 14.0F));
         anim[1] += (1.0F - anim[1]) * (1.0F - (float) Math.exp(-dt * 10.0F));
         if (anim[0] + ROW_H >= LIST_TOP && anim[0] <= LIST_BOTTOM) {
            this.renderRow(s, anim[0], anim[1], overList, dt);
         }
      }

      this.rowAnim.keySet().retainAll(seen);
      MenuGL.resetClip();
      this.scrollbar(this.scroll, maxScroll, content, overList);
   }

   private void renderRow(LevelSummary s, float top, float appearT, boolean overList, float dt) {
      float bx = LIST_X;
      float bw = LIST_W;
      float center = top + ROW_H / 2.0F;
      String name = s.getName();
      String key = "world:" + name;
      boolean inside = overList && this.inside(bx, top, bw, ROW_H);
      AppleMenuScreen.Hover hv = this.hover(key, bx, top, bw, ROW_H, dt, inside);
      boolean isSelected = name.equals(this.selected);
      float prev = MenuGL.alpha();
      MenuGL.setAlpha(prev * appearT);
      this.rowBackground(bx, top, bw, ROW_H, hv, isSelected);
      if (overList) {
         this.hit(bx, top, bw, ROW_H, () -> {
            if (this.doubleClick && name.equals(this.selected)) {
               this.play(s);
            } else {
               this.selected = name;
            }
         });
      }

      int tex = this.icon(s);
      float fx = bx + 12.0F;
      float fy = center - 28.0F;
      if (tex != 0) {
         MenuGL.texture(tex, fx, fy, 56.0F, 56.0F, -1, 0, 10.0F, false);
      } else {
         MenuGL.rect(fx, fy, 56.0F, 56.0F, 10.0F).fill(-1840653).draw();
         TextCache.icon(TextCache.Face.FA, 0xf1b2, 18.0F, fx + 28.0F, fy + 28.0F, -6643540);
      }
      if (s.isLocked()) {
         MenuGL.rect(fx + 38.0F, fy + 38.0F, 22.0F, 22.0F, 11.0F).fill(-1).shadow(513782484, 6.0F, 0.0F, 2.0F, 0.0F).draw();
         TextCache.icon(TextCache.Face.FA, F_LOCK, 10.0F, fx + 49.0F, fy + 49.0F, RED);
      }

      float tx = bx + 82.0F;
      float rightCol = 130.0F;
      float textW = bw - 82.0F - rightCol;
      TextCache.draw(TextCache.Face.SEMIBOLD, 15.4F, this.ellipsize(TextCache.Face.SEMIBOLD, 15.4F, this.safe(s.getDisplayName()), textW), tx, center - 14.0F, -15129289, TextCache.Align.LEFT);
      String sub = name + (s.getLastPlayed() > 0L ? "  ·  " + DATE.format(new Date(s.getLastPlayed())) : "");
      TextCache.draw(TextCache.Face.MEDIUM, 11.6F, this.ellipsize(TextCache.Face.MEDIUM, 11.6F, this.safe(sub), textW), tx, center + 3.0F, TEXT_2, TextCache.Align.LEFT);

      float cx = tx;
      float cy = center + 21.0F;
      if (s.isUnavailable() || s.requiresConversion()) {
         cx += this.chip(s.isUnavailable() ? "Unavailable" : "Needs conversion", cx, cy, RED, -401951) + 6.0F;
      } else if (s.isLocked()) {
         cx += this.chip("In use", cx, cy, RED, -401951) + 6.0F;
      }
      if (s.isHardcore()) {
         cx += this.chip("Hardcore", cx, cy, RED, -401951) + 6.0F;
      } else {
         GameMode gm = s.getGameMode();
         int[] c = modeColors(gm);
         cx += this.chip(modeName(gm), cx, cy, c[0], c[1]) + 6.0F;
      }
      if (s.hasCheats()) {
         cx += this.chip("Cheats", cx, cy, -10985354, -1840653) + 6.0F;
      }
      String version = s.getVersion() == null ? "" : this.safe(s.getVersion().getString());
      if (!version.isEmpty()) {
         this.chip(version, cx, cy, TEXT_2, -1840653);
      }

      float rx = bx + bw - 16.0F;
      float buttons = AppleMenuScreen.smooth(hv.p);
      boolean armed = name.equals(this.deleteArmed) && System.currentTimeMillis() < this.deleteArmedUntil;
      if (s.getLastPlayed() > 0L && buttons < 0.5F && !armed) {
         TextCache.draw(TextCache.Face.MEDIUM, 11.8F, ago(s.getLastPlayed()), rx, center - 12.0F, AppleMenuScreen.withAlpha(TEXT_2, 1.0F - buttons * 2.0F), TextCache.Align.RIGHT);
      }
      if (buttons > 0.01F || armed) {
         float ba = armed ? 1.0F : buttons;
         float iy = center - 13.0F;
         float delX = rx - 26.0F;
         float editX = delX - 32.0F;
         float playX = editX - 32.0F;
         this.iconButton(key + ":play", playX, iy, F_PLAY, !s.isUnavailable(), ba, -2299910, ACCENT, inside, () -> this.play(s), dt);
         this.iconButton(key + ":edit", editX, iy, F_EDIT, s.isEditable(), ba, -2299910, ACCENT, inside, () -> this.edit(s), dt);
         this.iconButton(key + ":del", delX, iy, armed ? F_CHECK : F_TRASH, s.isDeletable(), ba, -401951, RED, inside, () -> this.requestDelete(s), dt);
      }

      MenuGL.setAlpha(prev);
   }

   private static String modeName(GameMode gm) {
      if (gm == null) {
         return "Unknown";
      }
      return switch (gm) {
         case CREATIVE -> "Creative";
         case ADVENTURE -> "Adventure";
         case SPECTATOR -> "Spectator";
         default -> "Survival";
      };
   }

   private static int[] modeColors(GameMode gm) {
      if (gm == null) {
         return new int[]{TEXT_2, -1840653};
      }
      return switch (gm) {
         case CREATIVE -> new int[]{ACCENT, -2299910};
         case ADVENTURE -> new int[]{-3964416, -400691};
         case SPECTATOR -> new int[]{-10985354, -1840653};
         default -> new int[]{GREEN, -2427695};
      };
   }

   private static String ago(long millis) {
      long d = Math.max(0L, System.currentTimeMillis() - millis) / 1000L;
      if (d < 60L) return "just now";
      if (d < 3600L) return d / 60L + " min ago";
      if (d < 86400L) return d / 3600L + " h ago";
      if (d < 86400L * 30L) return d / 86400L + " d ago";
      if (d < 86400L * 365L) return d / (86400L * 30L) + " mo ago";
      return d / (86400L * 365L) + " y ago";
   }

   private int icon(LevelSummary s) {
      Icon cached = this.icons.get(s.getName());
      if (cached != null) {
         return cached.tex;
      }
      int tex = 0;
      try {
         Path path = s.getIconPath();
         if (path != null && Files.isRegularFile(path)) {
            BufferedImage img = ImageIO.read(path.toFile());
            if (img != null) {
               tex = upload(img);
            }
         }
      } catch (Exception ignored) {
      }
      this.icons.put(s.getName(), new Icon(tex));
      return tex;
   }

   private record Icon(int tex) {
   }


   private void create() {
      CreateWorldScreen.show(this.client, () -> this.client.setScreen(this));
   }

   private void play(LevelSummary s) {
      if (s == null) {
         return;
      }
      if (s.isUnavailable()) {
         this.setStatus("This world can't be opened");
         return;
      }
      if (s.isLocked()) {
         this.setStatus("World is open in another game");
         return;
      }
      this.client.createIntegratedServerLoader().start(s.getName(), () -> this.client.setScreen(this));
   }

   private void edit(LevelSummary s) {
      String name = s.getName();
      LevelStorage.Session session;
      try {
         session = this.client.getLevelStorage().createSession(name);
      } catch (Exception e) {
         SystemToast.addWorldAccessFailureToast(this.client, name);
         this.reload();
         return;
      }
      try {
         EditWorldScreen screen = EditWorldScreen.create(this.client, session, edited -> {
            session.tryClose();
            this.client.setScreen(this);
         });
         this.client.setScreen(screen);
      } catch (Exception e) {
         session.tryClose();
         SystemToast.addWorldAccessFailureToast(this.client, name);
         this.reload();
      }
   }

   private void recreate(LevelSummary s) {
      try (LevelStorage.Session session = this.client.getLevelStorage().createSession(s.getName())) {
         Pair<LevelInfo, GeneratorOptionsHolder> pair = this.client.createIntegratedServerLoader().loadForRecreation(session);
         LevelInfo info = pair.getFirst();
         GeneratorOptionsHolder holder = pair.getSecond();
         Path dataPacks = CreateWorldScreen.copyDataPack(session.getDirectory(WorldSavePath.DATAPACKS), this.client);
         holder.initializeIndexedFeaturesLists();
         this.client.setScreen(CreateWorldScreen.create(this.client, () -> this.client.setScreen(this), info, holder, dataPacks));
      } catch (Exception e) {
         this.setStatus("Couldn't re-create this world");
      }
   }

   private void requestDelete(LevelSummary s) {
      String name = s.getName();
      long now = System.currentTimeMillis();
      if (name.equals(this.deleteArmed) && now < this.deleteArmedUntil) {
         try (LevelStorage.Session session = this.client.getLevelStorage().createSessionWithoutSymlinkCheck(name)) {
            session.deleteSessionLock();
            this.setStatus(this.safe(s.getDisplayName()) + " deleted");
         } catch (Exception e) {
            SystemToast.addWorldDeleteFailureToast(this.client, name);
         }
         this.deleteArmed = null;
         if (name.equals(this.selected)) {
            this.selected = null;
         }
         this.reload();
      } else {
         this.deleteArmed = name;
         this.deleteArmedUntil = now + 3000L;
         this.setStatus("Click again to delete — this can't be undone");
      }
   }


   @Override
   public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
      this.scrollTarget -= (float) vertical * 64.0F;
      return true;
   }

   @Override
   protected boolean closeFieldOnEsc(MenuTextField field) {
      return true;
   }

   @Override
   protected void onSubmit(MenuTextField field) {
      List<LevelSummary> list = this.filtered();
      if (!list.isEmpty()) {
         this.play(list.get(0));
      }
   }

   @Override
   protected boolean onKey(int key, int mods) {
      LevelSummary sel = this.selected == null ? null : this.find(this.selected);
      if (key == 257 || key == 335) {
         this.play(sel);
         return true;
      }
      if (key == 294) {
         this.reload();
         return true;
      }
      if (key == 261) {
         if (sel != null && sel.isDeletable()) {
            this.requestDelete(sel);
         }
         return true;
      }
      if (key == 265 || key == 264) {
         this.moveSelection(key == 265 ? -1 : 1);
         return true;
      }
      return false;
   }

   private void moveSelection(int dir) {
      List<LevelSummary> list = this.filtered();
      if (list.isEmpty()) {
         return;
      }
      int idx = -1;
      for (int i = 0; i < list.size(); i++) {
         if (list.get(i).getName().equals(this.selected)) {
            idx = i;
         }
      }
      int next = idx < 0 ? 0 : Math.max(0, Math.min(list.size() - 1, idx + dir));
      this.selected = list.get(next).getName();
      float rowTop = next * ROW_STEP;
      float view = LIST_BOTTOM - LIST_TOP;
      if (rowTop < this.scrollTarget) {
         this.scrollTarget = rowTop;
      } else if (rowTop + ROW_STEP > this.scrollTarget + view) {
         this.scrollTarget = rowTop + ROW_STEP - view + 8.0F;
      }
   }
}
