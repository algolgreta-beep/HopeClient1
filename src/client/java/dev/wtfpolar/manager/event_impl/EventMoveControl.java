package dev.wtfpolar.manager.event_impl;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.Window;
import net.minecraft.entity.LivingEntity;
import dev.wtfpolar.manager.events.CancellableEvent;

public class EventMoveControl extends CancellableEvent {
   private boolean forward;
   private boolean left;
   private boolean backward;
   private boolean right;
   private boolean jump;
   private boolean shift;
   private LivingEntity entity;
   private boolean sprinting;
   private EventMoveControl.MovementControlType type;

   public void setShift(boolean shift) {
      this.shift = shift;
   }

   public EventMoveControl(
      boolean forward,
      boolean left,
      boolean backward,
      boolean right,
      boolean jump,
      boolean shift,
      LivingEntity entity,
      boolean sprinting,
      EventMoveControl.MovementControlType type
   ) {
      this.forward = forward;
      this.left = left;
      this.backward = backward;
      this.right = right;
      this.jump = jump;
      this.shift = shift;
      this.entity = entity;
      this.sprinting = sprinting;
      this.type = type;
   }

   @Override
   public String toString() {
      return "EventMoveControl(w="
         + this.isForward()
         + ", a="
         + this.isLeft()
         + ", s="
         + this.isBackward()
         + ", d="
         + this.isRight()
         + ", jump="
         + this.isJump()
         + ", shift="
         + this.isShift()
         + ", sprinting="
         + this.isSprinting()
         + ", type="
         + this.getType()
         + ")";
   }

   public void setJump(boolean jump) {
      this.jump = jump;
   }

   public boolean isInputControl() {
      return this.type == EventMoveControl.MovementControlType.input;
   }

   public boolean isJump() {
      return this.jump;
   }

   public boolean isSprinting() {
      return this.sprinting;
   }

   public void setEntity(LivingEntity entity) {
      this.entity = entity;
   }

   public void setType(EventMoveControl.MovementControlType type) {
      this.type = type;
   }

   public boolean isForward() {
      return this.forward;
   }

   public EventMoveControl.MovementControlType getType() {
      return this.type;
   }

   public void setLeft(boolean left) {
      this.left = left;
   }

   public boolean isShift() {
      return this.shift;
   }

   public LivingEntity getEntity() {
      return this.entity;
   }

   public void setBackward(boolean backward) {
      this.backward = backward;
   }

   public void readPhysicalMovementKeys() {
      Window handle = MinecraftClient.getInstance().getWindow();
      GameOptions options = MinecraftClient.getInstance().options;
      this.forward = InputUtil.isKeyPressed(handle, options.forwardKey.getDefaultKey().getCode());
      this.left = InputUtil.isKeyPressed(handle, options.leftKey.getDefaultKey().getCode());
      this.backward = InputUtil.isKeyPressed(handle, options.backKey.getDefaultKey().getCode());
      this.right = InputUtil.isKeyPressed(handle, options.rightKey.getDefaultKey().getCode());
      this.jump = InputUtil.isKeyPressed(handle, options.jumpKey.getDefaultKey().getCode());
   }

   public void setForward(boolean forward) {
      this.forward = forward;
   }

   public void setSprinting(boolean sprinting) {
      this.sprinting = sprinting;
   }

   public void setRight(boolean right) {
      this.right = right;
   }

   public void clearDirectionalMovement() {
      this.forward = this.left = this.backward = this.right = false;
   }

   public boolean isSprintControl() {
      return this.type == EventMoveControl.MovementControlType.sprint;
   }

   public EventMoveControl(
      boolean forward,
      boolean left,
      boolean backward,
      boolean right,
      boolean jump,
      boolean shift
   ) {
      this(
         forward,
         left,
         backward,
         right,
         jump,
         shift,
         null,
         false,
         EventMoveControl.MovementControlType.input
      );
   }

   public boolean isLeft() {
      return this.left;
   }

   public boolean isBackward() {
      return this.backward;
   }

   public boolean isRight() {
      return this.right;
   }

   public enum MovementControlType {
      input,
      sprint;
   }
}
