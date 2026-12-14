package com.aquarius_2026.minecraftplus;

import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.*;

public class EnchantmentEvents {
    public static final ResourceKey<Enchantment> KNOCK_UP = MinecraftPlus.KNOCK_UP;
    public static final ResourceKey<Enchantment> CHAIN_MINE = MinecraftPlus.CHAIN_MINE;
    public static final ResourceKey<Enchantment> ENEMY_EXPLODE = MinecraftPlus.ENEMY_EXPLODE;

    private static final TagKey<Block> COMMON_ORES = TagKey.create(
            Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath("c", "ores")
    );
    private static final TagKey<Block> COMMON_LOGS = TagKey.create(
            Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath("c", "logs")
    );
    private static final TagKey<Block> COMMON_LEAVES = TagKey.create(
            Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath("c", "leaves")
    );

    private static boolean isChainMining = false;
    private static boolean isExploding = false;

    public static void register() {
        // 3. 棒を右クリック長押しでガード構え（blocks_attacks の再現）
        UseItemCallback.EVENT.register((player, world, hand) -> {
            ItemStack stack = player.getItemInHand(hand);
            if (stack.is(Items.STICK)) {
                player.startUsingItem(hand);
                return InteractionResultHolder.consume(stack);
            }
            return InteractionResultHolder.pass(stack);
        });
        // 1. 打ち上げ (knock_up) & 敵自爆 (enemy_explode) ＋ 無敵時間なし
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (world.isClientSide() || !(world instanceof ServerLevel serverLevel)) {
                return InteractionResult.PASS;
            }
            if (!(entity instanceof LivingEntity target)) {
                return InteractionResult.PASS;
            }

            ItemStack mainHand = player.getMainHandItem();
            ItemStack offHand = player.getOffhandItem();
            var registry = serverLevel.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);

            // 無敵時間をリセット
            target.invulnerableTime = 0;

            // 打ち上げ (KNOCK_UP)
            var knockUpHolder = registry.get(KNOCK_UP);
            if (knockUpHolder.isPresent()) {
                int level = Math.max(
                        EnchantmentHelper.getItemEnchantmentLevel(knockUpHolder.get(), mainHand),
                        EnchantmentHelper.getItemEnchantmentLevel(knockUpHolder.get(), offHand)
                );
                if (level > 0) {
                    double launchVelocity = 0.55 + (0.30 * level);
                    Vec3 current = target.getDeltaMovement();
                    target.setDeltaMovement(current.x, launchVelocity, current.z);
                    target.hurtMarked = true;
                }
            }

            // 敵自爆 (ENEMY_EXPLODE)
            if (!isExploding) {
                var explodeHolder = registry.get(ENEMY_EXPLODE);
                if (explodeHolder.isPresent()) {
                    int level = Math.max(
                            EnchantmentHelper.getItemEnchantmentLevel(explodeHolder.get(), mainHand),
                            EnchantmentHelper.getItemEnchantmentLevel(explodeHolder.get(), offHand)
                    );
                    if (level > 0) {
                        isExploding = true;
                        try {
                            float power = 1.5f + (0.5f * level);
                            double radius = 3.0 + (0.8 * level);

                            // 視覚・音の爆風（ブロック破壊なし）
                            serverLevel.explode(
                                    player,
                                    target.getX(),
                                    target.getY(0.5),
                                    target.getZ(),
                                    power,
                                    false,
                                    Level.ExplosionInteraction.NONE
                            );

                            // 殴った本人を除く周囲のモブにダメージ（無敵時間なし）＆敵対化
                            AABB area = target.getBoundingBox().inflate(radius);
                            List<LivingEntity> nearby = serverLevel.getEntitiesOfClass(
                                    LivingEntity.class, area, e -> e != player && e.isAlive()
                            );
                            float explosionDamage = 2.0f + (1.5f * level);
                            for (LivingEntity victim : nearby) {
                                victim.invulnerableTime = 0;
                                victim.hurt(serverLevel.damageSources().explosion(player, player), explosionDamage);
                                victim.invulnerableTime = 0;

                                if (victim instanceof Mob mob) {
                                    mob.setTarget(player);
                                }
                            }
                        } finally {
                            isExploding = false;
                        }
                    }
                }
            }

            return InteractionResult.PASS;
        });

        // 2. 作業効率強化 (chain_mine): メイン or オフハンドにあれば一括破壊（スニーク中はオフ）
        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> {
            if (isChainMining) return;
            if (!(world instanceof ServerLevel level)) return;
            if (!(player instanceof ServerPlayer serverPlayer)) return;
            if (serverPlayer.isShiftKeyDown()) return;

            ItemStack mainHand = serverPlayer.getMainHandItem();
            ItemStack offHand = serverPlayer.getOffhandItem();
            var registry = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
            var holder = registry.get(CHAIN_MINE);
            if (holder.isEmpty()) return;

            int enchantLevel = Math.max(
                    EnchantmentHelper.getItemEnchantmentLevel(holder.get(), mainHand),
                    EnchantmentHelper.getItemEnchantmentLevel(holder.get(), offHand)
            );
            if (enchantLevel <= 0) return;

            boolean isLog = state.is(BlockTags.LOGS) || state.is(COMMON_LOGS);
            boolean isOre = state.is(COMMON_ORES)
                    || state.is(BlockTags.COAL_ORES) || state.is(BlockTags.IRON_ORES)
                    || state.is(BlockTags.COPPER_ORES) || state.is(BlockTags.GOLD_ORES)
                    || state.is(BlockTags.REDSTONE_ORES) || state.is(BlockTags.EMERALD_ORES)
                    || state.is(BlockTags.LAPIS_ORES) || state.is(BlockTags.DIAMOND_ORES);

            if (!isLog && !isOre) return;

            int maxBlocks = 16 * (1 << (Math.min(enchantLevel, 10) - 1));
            Block targetBlock = state.getBlock();
            Set<BlockPos> visited = new HashSet<>();
            Queue<BlockPos> queue = new ArrayDeque<>();
            visited.add(pos);
            queue.add(pos);

            isChainMining = true;
            try {
                int brokenCount = 0;
                while (!queue.isEmpty() && brokenCount < maxBlocks) {
                    BlockPos current = queue.poll();
                    for (int dx = -1; dx <= 1; dx++) {
                        for (int dy = -1; dy <= 1; dy++) {
                            for (int dz = -1; dz <= 1; dz++) {
                                if (dx == 0 && dy == 0 && dz == 0) continue;
                                BlockPos next = current.offset(dx, dy, dz);
                                if (visited.contains(next)) continue;
                                BlockState nextState = level.getBlockState(next);
                                boolean shouldBreak = isLog
                                        ? (nextState.is(BlockTags.LOGS) || nextState.is(BlockTags.LEAVES) || nextState.is(COMMON_LOGS) || nextState.is(COMMON_LEAVES))
                                        : nextState.is(targetBlock);
                                if (shouldBreak) {
                                    visited.add(next);
                                    queue.add(next);
                                    if (serverPlayer.gameMode.destroyBlock(next)) {
                                        brokenCount++;
                                        if (brokenCount >= maxBlocks) break;
                                    }
                                }
                            }
                            if (brokenCount >= maxBlocks) break;
                        }
                        if (brokenCount >= maxBlocks) break;
                    }
                }
            } finally {
                isChainMining = false;
            }
        });
    }
}
