package dev.wtfpolar.overlay.render;

public interface GuiLayerSerialAccess {
   int getLayerSerial();

   boolean hasLayerSerial();

   void bumpLayerSerial();
}
