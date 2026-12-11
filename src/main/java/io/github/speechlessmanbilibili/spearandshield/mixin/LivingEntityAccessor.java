package io.github.speechlessmanbilibili.spearandshield.mixin;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * 通过 Mixin Accessor 与 Invoker 桥接访问 {@link LivingEntity} 的受保护成员。
 * <p>
 * 保持原方法与字段的 {@code protected} 可见性不变，避免与原版 {@code Ravager}、{@code Hoglin}、
 * {@code Zoglin} 或第三方模组生物的 {@code protected} 覆写产生权限冲突，同时保留完整虚方法分派。
 */
@Mixin(LivingEntity.class)
public interface LivingEntityAccessor {
    /**
     * 读取上一击记录的基础伤害，用于与无敌帧（{@code damageCooldownTime}）联合判定被无敌帧吞掉的伤害。
     */
    @Accessor("lastHurt")
    float spearandshield$getLastHurt();

    /**
     * 虚分派调用原版近战格挡反震回调（含攻击者反震击退、劫掠兽撞盾眩晕与疣猪兽反震）。
     */
    @Invoker("blockedByItem")
    void spearandshield$invokeBlockedByItem(
            LivingEntity defender,
            DamageSource source,
            float damage,
            boolean fullBlock
    );
}
