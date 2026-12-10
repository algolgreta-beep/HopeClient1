package dev.wtfpolar.mixin;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.wtfpolar.autobuy.delta.AuctionControls;

@Mixin(HandledScreen.class)
public abstract class AutoBuyAuctionMixin extends Screen {
 protected AutoBuyAuctionMixin(Text title) {super(title);}
 @Unique private AuctionControls.Controls apple$auctionControls;
 @Unique private dev.wtfpolar.screen.ContainerTransferControls apple$containerControls;
 @Unique private net.minecraft.client.gui.widget.ButtonWidget apple$anarchyFinder;
 @Inject(method="init",at=@At("TAIL"))
 private void apple$initAuctionControls(CallbackInfo ci) {
  apple$containerControls=dev.wtfpolar.screen.ContainerTransferControls.create((HandledScreen<?>)(Object)this,b->this.addDrawableChild(b));
  apple$auctionControls=AuctionControls.create((HandledScreen<?>)(Object)this,b->this.addDrawableChild(b));
  apple$anarchyFinder=dev.wtfpolar.screen.AnarchyFinder.createButton((HandledScreen<?>)(Object)this,b->this.addDrawableChild(b));
 }
 @Inject(method="render",at=@At("HEAD"))
 private void apple$updateAuctionControls(DrawContext context,int mouseX,int mouseY,float delta,CallbackInfo ci) {
  if(apple$containerControls!=null)apple$containerControls.update();
  if(apple$auctionControls!=null)apple$auctionControls.update();
  if(apple$anarchyFinder!=null)dev.wtfpolar.screen.AnarchyFinder.updateButton((HandledScreen<?>)(Object)this,apple$anarchyFinder);
 }
 @Inject(method="render",at=@At("TAIL"))
 private void apple$auctionHistory(DrawContext context,int mouseX,int mouseY,float delta,CallbackInfo ci) {
  if(apple$auctionControls!=null)apple$auctionControls.renderHistory(context,mouseX,mouseY);
 }
 @Inject(method="mouseScrolled",at=@At("HEAD"),cancellable=true)
 private void apple$auctionScroll(double mouseX,double mouseY,double horizontal,double vertical,CallbackInfoReturnable<Boolean> cir) {
  if(apple$auctionControls!=null&&apple$auctionControls.historyScroll(mouseX,mouseY,vertical))cir.setReturnValue(true);
 }
 @Inject(method="mouseClicked",at=@At("HEAD"),cancellable=true)
 private void apple$auctionClick(Click click,boolean doubled,CallbackInfoReturnable<Boolean> cir) {
  if(apple$auctionControls!=null&&apple$auctionControls.historyClick(click.x(),click.y(),click.button()))cir.setReturnValue(true);
 }
}
