package com.aquarius_2026.minecraftplus.mixin;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public class ExampleMixin {
	@Inject(method = "hurt", at = @At("HEAD"), cancellable = true)
	private void onStickBlockAttack(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
		if ((Object) this instanceof Player player) {
			// 落下ダメージやコマンドキル等の「ガード不能ダメージ」は除外
			if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || source.is(DamageTypeTags.BYPASSES_SHIELD)) {
				return;
			}
			// 右クリック長押し中で、使用中のアイテムが「棒」なら攻撃を完全に防ぐ
			if (player.isUsingItem() && player.getUseItem().is(Items.STICK)) {
				if (!player.level().isClientSide()) {
					// 盾で防いだ時の効果音を再生
					player.level().playSound(
							null,
							player.getX(),
							player.getY(),
							player.getZ(),
							SoundEvents.SHIELD_BLOCK,
							player.getSoundSource(),
							1.0F,
							0.8F + player.level().random.nextFloat() * 0.4F
					);
					// 攻撃してきた相手を少しノックバックさせる
					if (source.getEntity() instanceof LivingEntity attacker) {
						attacker.knockback(0.5D, player.getX() - attacker.getX(), player.getZ() - attacker.getZ());
					}
				}
				cir.setReturnValue(false);
			}
		}
	}
}
