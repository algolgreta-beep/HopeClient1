package dev.wtfpolar.menu;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.imageio.ImageIO;
import net.minecraft.SharedConstants;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.network.MultiplayerServerListPinger;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.option.ServerList;
import net.minecraft.network.NetworkingBackend;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import dev.wtfpolar.menu.gfx.MenuGL;
import dev.wtfpolar.menu.gfx.TextCache;

public class AppleServersScreen extends AppleScreenBase {
   public static boolean vanilla;

   private static final float ROW_STEP = 88.0F, ROW_H = 80.0F;

   private static final ExecutorService PING_POOL = Executors.newFixedThreadPool(5, r -> {
      Thread t = new Thread(r, "Apple Server Pinger");
      t.setDaemon(true);
      return t;
   });

   private ServerList servers;
   private final MultiplayerServerListPinger pinger = new MultiplayerServerListPinger();
   private ServerInfo selected;

   private Mode mode = Mode.LIST;
   private ServerInfo editing;
   private final MenuTextField direct = this.textField(128, c -> c > ' ' && c != 127);
   private final MenuTextField nameField = this.textField(48, c -> c >= ' ' && c != 127);
   private final MenuTextField addressField = this.textField(128, c -> c > ' ' && c != 127);

   private final Map<ServerInfo, float[]> rowAnim = new IdentityHashMap<>();
   private final Map<ServerInfo, Favicon> favicons = new IdentityHashMap<>();
   private float scroll;
   private float scrollTarget;
   private ServerInfo deleteArmed;
   private long deleteArmedUntil;

   public AppleServersScreen(Screen parent) {
      super("Servers", parent);
   }

   @Override
   protected void init() {
      if (this.servers == null) {
         this.servers = new ServerList(this.client);
         this.servers.loadFile();
      } else {
         for (int i = 0; i < this.servers.size(); i++) {
            if (this.servers.get(i).getStatus() == ServerInfo.Status.PINGING) {
               this.servers.get(i).setStatus(ServerInfo.Status.INITIAL);
            }
         }
      }
   }

   @Override
   public void tick() {
      this.pinger.tick();
   }

   @Override
   public void removed() {
      this.pinger.cancel();
      for (Favicon f : this.favicons.values()) {
         deleteTexture(f.tex);
      }
      this.favicons.clear();
   }

   @Override
   protected void openVanilla() {
      vanilla = true;
      this.client.setScreen(new MultiplayerScreen(this.parent));
   }

   @Override
   protected String headerTitle() {
      return "Servers";
   }

   @Override
   protected String headerCount() {
      return String.valueOf(this.servers.size());
   }

   @Override
   protected String headerChip() {
      return this.onlineCount() + " online";
   }

   @Override
   protected int headerChipDot() {
      return this.onlineCount() > 0 ? GREEN : MUTED;
   }

   private int onlineCount() {
      int online = 0;
      for (int i = 0; i < this.servers.size(); i++) {
         if (this.servers.get(i).getStatus() == ServerInfo.Status.SUCCESSFUL) {
            online++;
         }
      }
      return online;
   }


   @Override
   protected void renderColumn(float dt) {
      if (this.mode == Mode.LIST) {
         this.renderActions(dt);
      } else {
         this.renderForm(dt);
      }
   }

   private void renderActions(float dt) {
      float x = COL_X;
      float w = COL_W;
      this.label("Direct connect", x, 300.0F);
      this.field(this.direct, x, 312.0F, w, F_LINK, "Server address", dt);
      this.primaryButton("join-direct", x, 364.0F, w, F_PLAY, "Join", this::joinDirect, dt);

      this.label("Selected server", x, 448.0F);
      boolean has = this.selected != null;
      float prev = MenuGL.alpha();
      MenuGL.setAlpha(prev * (has ? 1.0F : 0.45F));
      this.button("join-sel", x, 460.0F, w, F_PLAY, has ? "Join " + this.safe(this.selected.name) : "Join selected", ACCENT, TEXT, has ? () -> this.join(this.selected) : null, dt);
      this.button("edit-sel", x, 512.0F, w, F_EDIT, "Edit", -10985354, TEXT, has ? () -> this.openForm(this.selected) : null, dt);
      boolean armed = has && this.deleteArmed == this.selected && System.currentTimeMillis() < this.deleteArmedUntil;
      this.button("del-sel", x, 564.0F, w, F_TRASH, armed ? "Click again to delete" : "Delete", RED, armed ? -3118731 : RED, has ? () -> this.requestDelete(this.selected) : null, dt);
      MenuGL.setAlpha(prev);

      this.label("List", x, 648.0F);
      this.button("add", x, 660.0F, w, F_PLUS, "Add server", ACCENT, TEXT, () -> this.openForm(null), dt);
      this.button("refresh", x, 712.0F, w, F_REFRESH, "Refresh", -10985354, TEXT, this::refresh, dt);
      if (ViaFabricHook.available()) {
         this.button("via-settings", x, 764.0F, w, 0xf0ac, "ViaFabric", -10985354, TEXT, () -> this.client.setScreen(new AppleViaScreen(this)), dt);
      }
   }

   private void renderForm(float dt) {
      float x = COL_X;
      float w = COL_W;
      this.label(this.mode == Mode.ADD ? "Add server" : "Edit server", x, 300.0F);
      this.field(this.nameField, x, 312.0F, w, F_TAG, "Server name", dt);
      this.field(this.addressField, x, 364.0F, w, F_LINK, "Server address", dt);
      this.primaryButton("save", x, 428.0F, w, F_CHECK, this.mode == Mode.ADD ? "Add server" : "Save changes", this::saveForm, dt);
      this.button("cancel", x, 480.0F, w, F_X, "Cancel", -10985354, TEXT, this::closeForm, dt);
      TextCache.draw(TextCache.Face.MEDIUM, 11.2F, "Enter — save,  Tab — next field", x + 2.0F, 556.0F, -7366488, TextCache.Align.LEFT);
   }


   @Override
   protected void renderList(float dt) {
      int count = this.servers.size();
      if (count == 0) {
         this.renderEmpty("No servers yet", "Add one on the left or join by address");
         return;
      }

      float content = count * ROW_STEP;
      float maxScroll = Math.max(0.0F, content - (LIST_BOTTOM - LIST_TOP) + 8.0F);
      this.scrollTarget = Math.max(0.0F, Math.min(maxScroll, this.scrollTarget));
      this.scroll += (this.scrollTarget - this.scroll) * (1.0F - (float) Math.exp(-dt * 16.0F));
      MenuGL.setClip(LIST_X, LIST_TOP, LIST_W, LIST_BOTTOM - LIST_TOP, this.scroll > 1.0F ? 24.0F : 0.0F, maxScroll > 0.0F ? 28.0F : 0.0F);
      boolean overList = this.overList();
      List<ServerInfo> seen = new ArrayList<>();

      for (int i = 0; i < count; i++) {
         ServerInfo info = this.servers.get(i);
         seen.add(info);
         if (info.getStatus() == ServerInfo.Status.INITIAL) {
            this.ping(info);
         }
         float itemY = LIST_TOP + 4.0F + i * ROW_STEP - this.scroll;
         float[] anim = this.rowAnim.computeIfAbsent(info, k -> new float[]{itemY + 12.0F, 0.0F});
         anim[0] += (itemY - anim[0]) * (1.0F - (float) Math.exp(-dt * 14.0F));
         anim[1] += (1.0F - anim[1]) * (1.0F - (float) Math.exp(-dt * 10.0F));
         if (anim[0] + ROW_H >= LIST_TOP && anim[0] <= LIST_BOTTOM) {
            this.renderRow(info, i, count, anim[0], anim[1], overList, dt);
         }
      }

      this.rowAnim.keySet().retainAll(seen);
      this.favicons.entrySet().removeIf(en -> {
         if (seen.contains(en.getKey())) {
            return false;
         }
         deleteTexture(en.getValue().tex);
         return true;
      });
      MenuGL.resetClip();
      this.scrollbar(this.scroll, maxScroll, content, overList);
   }

   private void renderRow(ServerInfo info, int index, int count, float top, float appearT, boolean overList, float dt) {
      float bx = LIST_X;
      float bw = LIST_W;
      float center = top + ROW_H / 2.0F;
      String key = "row:" + System.identityHashCode(info);
      boolean inside = overList && this.inside(bx, top, bw, ROW_H);
      AppleMenuScreen.Hover hv = this.hover(key, bx, top, bw, ROW_H, dt, inside);
      float prev = MenuGL.alpha();
      MenuGL.setAlpha(prev * appearT);
      this.rowBackground(bx, top, bw, ROW_H, hv, info == this.selected);
      if (overList) {
         this.hit(bx, top, bw, ROW_H, () -> {
            if (this.doubleClick && this.selected == info) {
               this.join(info);
            } else {
               this.selected = info;
            }
         });
      }

      int tex = this.favicon(info);
      float fx = bx + 12.0F;
      float fy = center - 28.0F;
      if (tex != 0) {
         MenuGL.texture(tex, fx, fy, 56.0F, 56.0F, -1, 0, 10.0F, false);
      } else {
         MenuGL.rect(fx, fy, 56.0F, 56.0F, 10.0F).fill(-1840653).draw();
         TextCache.icon(TextCache.Face.FA, F_SERVER, 18.0F, fx + 28.0F, fy + 28.0F, -6643540);
      }

      float tx = bx + 82.0F;
      float rightCol = 150.0F;
      float textW = bw - 82.0F - rightCol;
      TextCache.draw(TextCache.Face.SEMIBOLD, 15.4F, this.ellipsize(TextCache.Face.SEMIBOLD, 15.4F, this.safe(info.name), textW), tx, center - 12.0F, -15129289, TextCache.Align.LEFT);

      ServerInfo.Status st = info.getStatus();
      if (st == ServerInfo.Status.PINGING || st == ServerInfo.Status.INITIAL) {
         int dots = (int) (this.time * 3.0F) % 4;
         TextCache.draw(TextCache.Face.MEDIUM, 11.8F, "Pinging" + ".".repeat(dots), tx, center + 9.0F, TEXT_2, TextCache.Align.LEFT);
      } else if (st == ServerInfo.Status.UNREACHABLE) {
         String err = info.label == null ? "Can't connect to server" : this.safe(Formatting.strip(info.label.getString()));
         TextCache.draw(TextCache.Face.MEDIUM, 11.8F, this.ellipsize(TextCache.Face.MEDIUM, 11.8F, err, textW), tx, center + 9.0F, RED, TextCache.Align.LEFT);
      } else {
         List<List<Seg>> lines = info.label == null ? List.of() : styled(info.label);
         for (int l = 0; l < Math.min(2, lines.size()); l++) {
            this.drawSegments(lines.get(l), tx, center + 7.0F + l * 16.0F, textW);
         }
      }

      float rx = bx + bw - 16.0F;
      this.drawBars(rx - 22.0F, center - 22.0F, pingBars(info), pingColor(info), st);
      String players = "";
      if (st == ServerInfo.Status.SUCCESSFUL && info.playerCountLabel != null) {
         players = this.safe(Formatting.strip(info.playerCountLabel.getString()));
      } else if (st == ServerInfo.Status.INCOMPATIBLE && info.version != null) {
         players = this.safe(Formatting.strip(info.version.getString()));
      }
      if (!players.isEmpty()) {
         int pc = st == ServerInfo.Status.INCOMPATIBLE ? RED : TEXT_2;
         TextCache.draw(TextCache.Face.MEDIUM, 12.4F, this.ellipsize(TextCache.Face.MEDIUM, 12.4F, players, rightCol - 40.0F), rx - 32.0F, center - 12.0F, pc, TextCache.Align.RIGHT);
      }

      float buttons = AppleMenuScreen.smooth(hv.p);
      boolean armed = this.deleteArmed == info && System.currentTimeMillis() < this.deleteArmedUntil;
      float iy = center + 2.0F;
      float delX = rx - 26.0F;
      float downX = delX - 32.0F;
      float upX = downX - 32.0F;
      if (st == ServerInfo.Status.SUCCESSFUL && buttons < 0.5F && !armed) {
         TextCache.draw(TextCache.Face.MEDIUM, 11.2F, info.ping + " ms", rx, center + 21.0F, AppleMenuScreen.withAlpha(-7366488, 1.0F - buttons * 2.0F), TextCache.Align.RIGHT);
      }
      if (buttons > 0.01F || armed) {
         float ba = armed ? 1.0F : buttons;
         this.iconButton(key + ":up", upX, iy, F_UP, index > 0, ba, -2299910, ACCENT, inside, () -> this.move(index, index - 1), dt);
         this.iconButton(key + ":down", downX, iy, F_DOWN, index < count - 1, ba, -2299910, ACCENT, inside, () -> this.move(index, index + 1), dt);
         this.iconButton(key + ":del", delX, iy, armed ? F_CHECK : F_TRASH, true, ba, -401951, RED, inside, () -> this.requestDelete(info), dt);
      }

      MenuGL.setAlpha(prev);
   }

   private void drawBars(float x, float y, int bars, int color, ServerInfo.Status st) {
      if (st == ServerInfo.Status.UNREACHABLE) {
         TextCache.icon(TextCache.Face.FA, F_X, 13.0F, x + 9.0F, y + 7.0F, RED);
         return;
      }
      boolean pinging = st == ServerInfo.Status.PINGING || st == ServerInfo.Status.INITIAL;
      int wave = (int) (this.time * 8.0F) % 8;
      for (int i = 0; i < 5; i++) {
         float h = 4.0F + i * 2.5F;
         int c;
         if (pinging) {
            int k = wave < 5 ? wave : 8 - wave;
            c = i == k ? MUTED : LINE;
         } else {
            c = i < bars ? color : LINE;
         }
         MenuGL.rect(x + i * 4.0F, y + 14.0F - h, 3.0F, h, 1.0F).fill(c).draw();
      }
   }


   @Override
   protected void goBack() {
      if (this.mode != Mode.LIST) {
         this.closeForm();
      } else {
         this.client.setScreen(this.parent);
      }
   }

   private void joinDirect() {
      String address = this.direct.text.trim();
      if (address.isEmpty()) {
         this.focus(this.direct);
         this.setStatus("Type a server address first");
         return;
      }
      if (!ServerAddress.isValid(address)) {
         this.setStatus("Invalid address");
         return;
      }
      this.join(new ServerInfo("Direct connect", address, ServerInfo.ServerType.OTHER));
   }

   private void join(ServerInfo info) {
      if (info == null) {
         return;
      }
      if (!ServerAddress.isValid(info.address)) {
         this.setStatus("Invalid address: " + info.address);
         return;
      }
      ConnectScreen.connect(this, this.client, ServerAddress.parse(info.address), info, false, null);
   }

   private void openForm(ServerInfo target) {
      this.editing = target;
      this.mode = target == null ? Mode.ADD : Mode.EDIT;
      this.nameField.set(target == null ? "Minecraft Server" : target.name);
      this.addressField.set(target == null ? "" : target.address);
      this.focus(target == null ? this.addressField : this.nameField);
   }

   private void closeForm() {
      this.mode = Mode.LIST;
      this.editing = null;
      this.focus(null);
   }

   private void saveForm() {
      String name = this.nameField.text.trim();
      String address = this.addressField.text.trim();
      if (address.isEmpty() || !ServerAddress.isValid(address)) {
         this.focus(this.addressField);
         this.setStatus(address.isEmpty() ? "Type a server address" : "Invalid address");
         return;
      }
      if (name.isEmpty()) {
         name = "Minecraft Server";
      }
      if (this.mode == Mode.ADD) {
         ServerInfo info = new ServerInfo(name, address, ServerInfo.ServerType.OTHER);
         this.servers.add(info, false);
         this.selected = info;
         this.scrollTarget = Float.MAX_VALUE;
         this.setStatus(name + " added");
      } else if (this.editing != null) {
         boolean changed = !address.equals(this.editing.address);
         this.editing.name = name;
         this.editing.address = address;
         if (changed) {
            this.editing.setStatus(ServerInfo.Status.INITIAL);
         }
         this.setStatus("Saved");
      }
      this.servers.saveFile();
      this.closeForm();
   }

   private void requestDelete(ServerInfo info) {
      long now = System.currentTimeMillis();
      if (this.deleteArmed == info && now < this.deleteArmedUntil) {
         this.servers.remove(info);
         this.servers.saveFile();
         if (this.selected == info) {
            this.selected = null;
         }
         this.deleteArmed = null;
         this.setStatus(this.safe(info.name) + " removed");
      } else {
         this.deleteArmed = info;
         this.deleteArmedUntil = now + 3000L;
      }
   }

   private void move(int from, int to) {
      if (to < 0 || to >= this.servers.size() || from == to) {
         return;
      }
      this.servers.swapEntries(from, to);
      this.servers.saveFile();
   }

   private void refresh() {
      this.pinger.cancel();
      String keepAddress = this.selected == null ? null : this.selected.address;
      this.servers = new ServerList(this.client);
      this.servers.loadFile();
      this.selected = null;
      if (keepAddress != null) {
         for (int i = 0; i < this.servers.size(); i++) {
            if (this.servers.get(i).address.equals(keepAddress)) {
               this.selected = this.servers.get(i);
               break;
            }
         }
      }
      this.setStatus("Refreshing…");
   }

   private void ping(ServerInfo info) {
      info.setStatus(ServerInfo.Status.PINGING);
      info.label = Text.empty();
      info.playerCountLabel = Text.empty();
      MinecraftClient mc = this.client;
      ServerList list = this.servers;
      MultiplayerServerListPinger p = this.pinger;
      NetworkingBackend backend = NetworkingBackend.remote(mc.options.shouldUseNativeTransport());
      PING_POOL.submit(() -> {
         try {
            p.add(info, () -> mc.execute(list::saveFile), () -> info.setStatus(
               info.protocolVersion == SharedConstants.getProtocolVersion() ? ServerInfo.Status.SUCCESSFUL : ServerInfo.Status.INCOMPATIBLE
            ), backend);
         } catch (UnknownHostException e) {
            info.setStatus(ServerInfo.Status.UNREACHABLE);
            info.label = Text.literal("Can't resolve hostname");
         } catch (Exception e) {
            info.setStatus(ServerInfo.Status.UNREACHABLE);
            info.label = Text.literal("Can't connect to server");
         }
      });
   }


   @Override
   public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
      this.scrollTarget -= (float) vertical * 64.0F;
      return true;
   }

   @Override
   protected boolean closeFieldOnEsc(MenuTextField field) {
      return field == this.direct;
   }

   @Override
   protected void onSubmit(MenuTextField field) {
      if (field == this.direct) {
         this.joinDirect();
      } else {
         this.saveForm();
      }
   }

   @Override
   public boolean keyPressed(KeyInput input) {
      if (this.mode != Mode.LIST && input.key() == 258) {
         this.focus(this.nameField.focused ? this.addressField : this.nameField);
         return true;
      }
      return super.keyPressed(input);
   }

   @Override
   protected boolean onKey(int key, int mods) {
      if (this.mode != Mode.LIST) {
         return false;
      }
      if (key == 257 || key == 335) {
         this.join(this.selected);
         return true;
      }
      if (key == 294) {
         this.refresh();
         return true;
      }
      if (key == 261) {
         if (this.selected != null) {
            this.requestDelete(this.selected);
         }
         return true;
      }
      if (key == 265 || key == 264) {
         this.moveSelection(key == 265 ? -1 : 1, (mods & 1) != 0);
         return true;
      }
      return false;
   }

   private void moveSelection(int dir, boolean shift) {
      int n = this.servers.size();
      if (n == 0) {
         return;
      }
      int idx = -1;
      for (int i = 0; i < n; i++) {
         if (this.servers.get(i) == this.selected) {
            idx = i;
         }
      }
      if (shift && idx >= 0) {
         this.move(idx, idx + dir);
         return;
      }
      int next = idx < 0 ? 0 : Math.max(0, Math.min(n - 1, idx + dir));
      this.selected = this.servers.get(next);
      float rowTop = next * ROW_STEP;
      float view = LIST_BOTTOM - LIST_TOP;
      if (rowTop < this.scrollTarget) {
         this.scrollTarget = rowTop;
      } else if (rowTop + ROW_STEP > this.scrollTarget + view) {
         this.scrollTarget = rowTop + ROW_STEP - view + 8.0F;
      }
   }

   private enum Mode {
      LIST, ADD, EDIT
   }


   private int favicon(ServerInfo info) {
      byte[] data = info.getFavicon();
      Favicon f = this.favicons.get(info);
      if (f != null && f.src == data) {
         return f.tex;
      }
      if (f != null) {
         deleteTexture(f.tex);
      }
      int tex = 0;
      if (data != null) {
         try {
            BufferedImage img = ImageIO.read(new ByteArrayInputStream(data));
            if (img != null) {
               tex = upload(img);
            }
         } catch (Exception ignored) {
         }
      }
      this.favicons.put(info, new Favicon(data, tex));
      return tex;
   }

   private record Favicon(byte[] src, int tex) {
   }


   private static int pingBars(ServerInfo info) {
      if (info.getStatus() != ServerInfo.Status.SUCCESSFUL && info.getStatus() != ServerInfo.Status.INCOMPATIBLE) {
         return 0;
      }
      long p = info.ping;
      if (p < 0L) return 0;
      if (p < 150L) return 5;
      if (p < 300L) return 4;
      if (p < 600L) return 3;
      if (p < 1000L) return 2;
      return 1;
   }

   private static int pingColor(ServerInfo info) {
      if (info.getStatus() == ServerInfo.Status.INCOMPATIBLE) {
         return RED;
      }
      long p = info.ping;
      if (p < 150L) return GREEN;
      if (p < 300L) return YELLOW;
      if (p < 600L) return ORANGE;
      return RED;
   }


   record Seg(String text, int color, boolean bold) {
   }

   static List<List<Seg>> styled(Text text) {
      List<List<Seg>> lines = new ArrayList<>();
      lines.add(new ArrayList<>());
      text.visit((style, str) -> {
         Integer base = style.getColor() == null ? null : style.getColor().getRgb();
         boolean baseBold = style.isBold();
         Integer color = base;
         boolean bold = baseBold;
         StringBuilder sb = new StringBuilder();
         for (int i = 0; i < str.length(); i++) {
            char c = str.charAt(i);
            if (c == '§' && i + 1 < str.length()) {
               Formatting f = Formatting.byCode(str.charAt(i + 1));
               i++;
               if (f == null) {
                  continue;
               }
               flush(lines, sb, color, bold);
               if (f.isColor()) {
                  color = f.getColorValue();
                  bold = false;
               } else if (f == Formatting.BOLD) {
                  bold = true;
               } else if (f == Formatting.RESET) {
                  color = base;
                  bold = baseBold;
               }
            } else if (c == '\n') {
               flush(lines, sb, color, bold);
               lines.add(new ArrayList<>());
            } else {
               sb.append(c);
            }
         }
         flush(lines, sb, color, bold);
         return Optional.empty();
      }, Style.EMPTY);
      for (List<Seg> line : lines) {
         if (!line.isEmpty()) {
            Seg first = line.get(0);
            line.set(0, new Seg(first.text.stripLeading(), first.color, first.bold));
         }
      }
      lines.removeIf(l -> l.stream().allMatch(s -> s.text.isBlank()));
      return lines;
   }

   private static void flush(List<List<Seg>> lines, StringBuilder sb, Integer color, boolean bold) {
      if (sb.length() > 0) {
         String clean = sanitize(sb.toString());
         if (!clean.isEmpty()) {
            lines.get(lines.size() - 1).add(new Seg(clean, color == null ? TEXT_2 : readable(color), bold));
         }
         sb.setLength(0);
      }
   }

   void drawSegments(List<Seg> segs, float x, float baseline, float maxW) {
      float cx = x;
      float limit = x + maxW;
      for (Seg s : segs) {
         TextCache.Face face = s.bold ? TextCache.Face.SEMIBOLD : TextCache.Face.MEDIUM;
         float w = TextCache.measure(face, 11.8F, s.text);
         if (cx + w <= limit) {
            TextCache.draw(face, 11.8F, s.text, cx, baseline, s.color, TextCache.Align.LEFT);
            cx += w;
         } else {
            TextCache.draw(face, 11.8F, this.ellipsize(face, 11.8F, s.text, limit - cx), cx, baseline, s.color, TextCache.Align.LEFT);
            return;
         }
      }
   }
}
