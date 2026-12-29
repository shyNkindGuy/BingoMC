package com.shyNkindguy.bingo.icon;

import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class IconRegistryTest {

    private static boolean samePixels(IconDefinition a, IconDefinition b) {
        if (a.getWidth() != b.getWidth() || a.getHeight() != b.getHeight()) return false;
        for (int y = 0; y < a.getHeight(); y++) {
            for (int x = 0; x < a.getWidth(); x++) {
                if (a.getPixel(x, y) != b.getPixel(x, y)) return false;
            }
        }
        return true;
    }

    @Test
    void losColoresYHerramientasSeDistinguenInclusoSinConexion() {
        IconDefinition lanaRoja = IconRegistry.getFallback(Material.RED_WOOL);
        IconDefinition lanaAzul = IconRegistry.getFallback(Material.BLUE_WOOL);
        IconDefinition lingoteOro = IconRegistry.getFallback(Material.GOLD_INGOT);
        IconDefinition lingoteHierro = IconRegistry.getFallback(Material.IRON_INGOT);
        IconDefinition lingoteCobre = IconRegistry.getFallback(Material.COPPER_INGOT);
        IconDefinition picoHierro = IconRegistry.getFallback(Material.IRON_PICKAXE);
        IconDefinition hachaHierro = IconRegistry.getFallback(Material.IRON_AXE);
        IconDefinition palaHierro = IconRegistry.getFallback(Material.IRON_SHOVEL);

        assertFalse(samePixels(lanaRoja, lanaAzul));
        assertFalse(samePixels(lingoteOro, lingoteHierro));
        assertFalse(samePixels(lingoteOro, lingoteCobre));
        assertFalse(samePixels(picoHierro, hachaHierro));
        assertFalse(samePixels(picoHierro, palaHierro));
        assertFalse(samePixels(hachaHierro, palaHierro));

        for (Material m : Arrays.asList(Material.EMERALD, Material.ZOMBIE_HEAD, Material.CREEPER_HEAD,
                Material.SKELETON_SKULL, Material.SHIELD, Material.BOW, Material.TORCH, Material.POPPY)) {
            assertNotNull(IconRegistry.getFallback(m));
        }
    }
}
