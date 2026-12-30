package de.luis.endreise.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import de.luis.endreise.Rakete;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.FireworkRocketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;

/** Setzt die Anzahl der unendlichen Rakete nach dem Benutzen wieder zurück. */
@Mixin(FireworkRocketItem.class)
public abstract class FireworkRocketItemMixin {
	@WrapMethod(method = "use")
	private InteractionResult endreise$fliegen(Level level, Player player, InteractionHand hand, Operation<InteractionResult> original) {
		ItemStack rakete = player.getItemInHand(hand);
		boolean unendlich = Rakete.istUnendlich(rakete);
		int anzahl = rakete.getCount();
		InteractionResult ergebnis = original.call(level, player, hand);
		if (unendlich) {
			rakete.setCount(anzahl);
		}
		return ergebnis;
	}

	@WrapMethod(method = "useOn")
	private InteractionResult endreise$zuenden(UseOnContext context, Operation<InteractionResult> original) {
		ItemStack rakete = context.getItemInHand();
		boolean unendlich = Rakete.istUnendlich(rakete);
		int anzahl = rakete.getCount();
		InteractionResult ergebnis = original.call(context);
		if (unendlich) {
			rakete.setCount(anzahl);
		}
		return ergebnis;
	}
}
