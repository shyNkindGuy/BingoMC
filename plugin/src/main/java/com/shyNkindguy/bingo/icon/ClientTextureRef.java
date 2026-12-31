package com.shyNkindguy.bingo.icon;

// Referencia a una textura PNG que ya viene dentro del cliente oficial de Minecraft ("minecraft:item/diamond.png",
// "minecraft:block/torch.png"), cuántos cuadros verticales trae (`frames` = alto / ancho; > 1 en tiras animadas) y
// las dimensiones reales del primer cuadro (`actualWidth` = última columna no transparente + 1, `frameHeight` = alto
// de un cuadro) para calcular el avance exacto que usa BitmapProvider de 1.21.11 a cualquier `height`.
public record ClientTextureRef(String clientFile, int frames, int actualWidth, int frameHeight) {

    public int advanceAt(int definedHeight) {
        float scale = (float) definedHeight / (float) frameHeight;
        return (int) (0.5D + (double) ((float) actualWidth * scale)) + 1;
    }

    public int advanceAt14() {
        return advanceAt(IconLoader.HUD_ITEM_HEIGHT);
    }
}
