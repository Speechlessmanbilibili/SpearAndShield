package io.github.speechlessmanbilibili.spearandshield.mixin.client;

import io.github.speechlessmanbilibili.spearandshield.client.SpearAndShieldClient;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.conditional.IsUsingItem;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 轻量客户端模型条件桥接：在实体主手举矛蓄力时，使副手盾牌的 {@code minecraft:using_item} 模型条件
 * 返回 {@code true}，从而在不覆写任何材质与模型 JSON 的前提下无缝启用第一人称与第三人称原版举盾朝向。
 */
@Mixin(IsUsingItem.class)
public abstract class IsUsingItemMixin {
    @Inject(method = "get", at = @At("RETURN"), cancellable = true)
    private void spearandshield$onIsUsingItem(
            ItemStack stack,
            @Nullable ClientLevel level,
            @Nullable LivingEntity entity,
            int seed,
            ItemDisplayContext displayContext,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (!cir.getReturnValueZ() && SpearAndShieldClient.isVisualDualBlocking(entity, stack, displayContext)) {
            cir.setReturnValue(true);
        }
    }
}
