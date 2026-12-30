package de.luis.endreise;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

public final class Rakete {
	private Rakete() {
	}

	public static boolean istUnendlich(ItemStack stack) {
		CustomData daten = stack.get(DataComponents.CUSTOM_DATA);
		return daten != null && daten.copyTag().contains("endreise_unendlich");
	}
}
