package com.shyNkindguy.bingo.icon;

// Referencia a una textura PNG que ya viene dentro del cliente oficial de Minecraft ("minecraft:item/diamond.png",
// "minecraft:block/torch.png"), cuántos cuadros verticales trae (`frames` = alto / ancho; > 1 en tiras animadas) y
// el avance exacto en píxeles que calcula BitmapProvider del cliente cuando se dibuja con `height: 14`.
public record ClientTextureRef(String clientFile, int frames, int advanceAt14) {
}
