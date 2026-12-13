/*
 * SpearAndShield - Simultaneous spear charging and offhand shield blocking for Minecraft.
 * Copyright (C) 2026 Speechlessmanbilibili
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package io.github.speechlessmanbilibili.spearandshield.client;

import com.google.common.reflect.TypeToken;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.speechlessmanbilibili.spearandshield.DualBlockHelper;
import io.github.speechlessmanbilibili.spearandshield.DualBlockMath;
import io.github.speechlessmanbilibili.spearandshield.SpearAndShieldConfig;
import io.github.speechlessmanbilibili.spearandshield.SpearAndShieldMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;

/**
 * 矛盾同举客户端专属入口。
 * <p>
 * 通过 NeoForge 原生 {@link RenderHandEvent} 驱动第一人称平滑同步举盾过渡动画，
 * 通过 {@link RegisterRenderStateModifiersEvent} 配合 {@link DualBlockArmPose} 驱动第三人称平滑同步举盾姿态，
 * 并接入 NeoForge 内置配置界面 {@link ConfigurationScreen}。
 */
@Mod(value = SpearAndShieldMod.MOD_ID, dist = Dist.CLIENT)
public final class SpearAndShieldClient {
    /** 原版 FirstPersonHandsAndItemsRenderer#applyItemArmTransform 的手臂基准平移常量。 */
    private static final float ARM_BASE_X = 0.56F;
    private static final float ARM_BASE_Y = -0.52F;
    private static final float ARM_EQUIP_Y_SCALE = -0.6F;
    private static final float ARM_BASE_Z = -0.72F;

    /** 原版 shield.json 与 shield_blocking.json 在 firstperson_lefthand（经 leftHand X 翻转）下的精确平移坐标（单位：方块）。 */
    private static final float SHIELD_LEFT_IDLE_X = -10.0F / 16.0F;
    private static final float SHIELD_LEFT_IDLE_Y = 0.0F;
    private static final float SHIELD_LEFT_IDLE_Z = -10.0F / 16.0F;
    private static final float SHIELD_LEFT_BLOCK_X = -5.0F / 16.0F;
    private static final float SHIELD_LEFT_BLOCK_Y = 5.0F / 16.0F;
    private static final float SHIELD_LEFT_BLOCK_Z = -11.0F / 16.0F;
    private static final float SHIELD_LEFT_DELTA_Z_DEG = -10.0F;

    /** 原版 shield.json 与 shield_blocking.json 在 firstperson_righthand 下的精确平移坐标（单位：方块）。 */
    private static final float SHIELD_RIGHT_IDLE_X = -10.0F / 16.0F;
    private static final float SHIELD_RIGHT_IDLE_Y = 1.75F / 16.0F;
    private static final float SHIELD_RIGHT_IDLE_Z = -10.0F / 16.0F;
    private static final float SHIELD_RIGHT_BLOCK_X = -15.0F / 16.0F;
    private static final float SHIELD_RIGHT_BLOCK_Y = 3.25F / 16.0F;
    private static final float SHIELD_RIGHT_BLOCK_Z = -11.0F / 16.0F;
    private static final float SHIELD_RIGHT_DELTA_Z_DEG = 10.0F;

    /** 原版 FirstPersonHandsAndItemsRenderer 非 ShieldItem 格挡物品的平移与欧拉角增量。 */
    private static final float GENERIC_BLOCK_TRANSLATE_X = -0.14142136F;
    private static final float GENERIC_BLOCK_TRANSLATE_Y = 0.08F;
    private static final float GENERIC_BLOCK_TRANSLATE_Z = 0.14142136F;
    private static final float GENERIC_BLOCK_ROT_X_DEG = -102.25F;
    private static final float GENERIC_BLOCK_ROT_Y_DEG = 13.365F;
    private static final float GENERIC_BLOCK_ROT_Z_DEG = 78.05F;

    public SpearAndShieldClient(IEventBus modEventBus, ModContainer modContainer) {
        modContainer.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        modEventBus.addListener(this::onRegisterRenderStateModifiers);
        NeoForge.EVENT_BUS.register(this);
    }

    /**
     * 在第一人称副手渲染前按主手矛抬起进度施加精确矩阵插值，使盾牌平滑抬至原版举盾位并与举矛同步完成。
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onRenderHand(RenderHandEvent event) {
        if (event.getHand() != InteractionHand.OFF_HAND) {
            return;
        }

        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }

        // Hold My Items 接管第一人称手部渲染时，由其原生盾牌弹簧脚本驱动举盾动画，避免叠加原版第一人称矩阵
        if (HoldMyItemsCompat.isHmiFirstPersonOverhaulActive(player)) {
            return;
        }

        DualBlockHelper.ActiveShield active = DualBlockHelper.findActiveOffhandShield(player, false);
        if (active == null) {
            return;
        }

        ItemStack renderedStack = event.getItemStack();
        if (renderedStack.isEmpty() || !renderedStack.has(DataComponents.BLOCKS_ATTACKS)) {
            return;
        }
        ItemStack offhand = active.stack();
        if (renderedStack != offhand && !ItemStack.isSameItemSameComponents(renderedStack, offhand)) {
            return;
        }

        boolean smoothEnabled = SpearAndShieldConfig.isSmoothVisualRaiseEnabled();
        int finishTicks = DualBlockHelper.computeVisualRaiseTicks(active.kineticWeapon());
        boolean isShieldItem = renderedStack.getItem() instanceof ShieldItem;

        // 对原版/继承 ShieldItem 的盾牌：到达终点后交由 IsUsingItemMixin 切换 shield_blocking.json，避免双重变换
        if (isShieldItem && DualBlockMath.shouldUseBlockingModelInFirstPerson(smoothEnabled, player.getTicksUsingItem(), finishTicks)) {
            return;
        }

        float progress;
        if (!smoothEnabled || finishTicks <= 0) {
            progress = 1.0F;
        } else {
            float timeHeld = DualBlockMath.computeFirstPersonTimeHeld(player.getTicksUsingItem(), event.getPartialTick());
            progress = DualBlockMath.easeRaiseProgress(DualBlockMath.computeRaiseProgress(timeHeld, finishTicks));
        }
        if (progress <= 0.0F) {
            return;
        }

        HumanoidArm offhandArm = player.getMainArm().getOpposite();
        boolean isLeftHand = offhandArm == HumanoidArm.LEFT;
        int invert = isLeftHand ? -1 : 1;

        float armX = invert * ARM_BASE_X;
        float armY = ARM_BASE_Y + event.getEquipProgress() * ARM_EQUIP_Y_SCALE;
        float armZ = ARM_BASE_Z;

        PoseStack poseStack = event.getPoseStack();
        if (isShieldItem) {
            applyShieldFirstPersonLerp(poseStack, isLeftHand, armX, armY, armZ, progress);
        } else {
            applyGenericBlockFirstPersonLerp(poseStack, invert, armX, armY, armZ, progress);
        }
    }

    /**
     * 通过共轭旋转矩阵 {@code T(arm + lerp(t0, t1, p)) * Rz(deltaZ * p) * T(-(arm + t0))}，
     * 使 {@code p = 0} 恒等对齐 {@code shield.json}、{@code p = 1} 精确对齐 {@code shield_blocking.json}（无终点跳变）。
     */
    private static void applyShieldFirstPersonLerp(
            PoseStack poseStack,
            boolean isLeftHand,
            float armX,
            float armY,
            float armZ,
            float progress
    ) {
        float idleX = isLeftHand ? SHIELD_LEFT_IDLE_X : SHIELD_RIGHT_IDLE_X;
        float idleY = isLeftHand ? SHIELD_LEFT_IDLE_Y : SHIELD_RIGHT_IDLE_Y;
        float idleZ = isLeftHand ? SHIELD_LEFT_IDLE_Z : SHIELD_RIGHT_IDLE_Z;

        float blockX = isLeftHand ? SHIELD_LEFT_BLOCK_X : SHIELD_RIGHT_BLOCK_X;
        float blockY = isLeftHand ? SHIELD_LEFT_BLOCK_Y : SHIELD_RIGHT_BLOCK_Y;
        float blockZ = isLeftHand ? SHIELD_LEFT_BLOCK_Z : SHIELD_RIGHT_BLOCK_Z;
        float deltaZDeg = isLeftHand ? SHIELD_LEFT_DELTA_Z_DEG : SHIELD_RIGHT_DELTA_Z_DEG;

        float curX = Mth.lerp(progress, idleX, blockX);
        float curY = Mth.lerp(progress, idleY, blockY);
        float curZ = Mth.lerp(progress, idleZ, blockZ);

        poseStack.translate(armX + curX, armY + curY, armZ + curZ);
        poseStack.rotateDegrees(Axis.ZP, deltaZDeg * progress);
        poseStack.translate(-(armX + idleX), -(armY + idleY), -(armZ + idleZ));
    }

    /**
     * 对非 {@link ShieldItem} 但带有 {@link DataComponents#BLOCKS_ATTACKS} 的自定义格挡物品施加平滑举盾变换。
     */
    private static void applyGenericBlockFirstPersonLerp(
            PoseStack poseStack,
            int invert,
            float armX,
            float armY,
            float armZ,
            float progress
    ) {
        poseStack.translate(
                armX + invert * GENERIC_BLOCK_TRANSLATE_X * progress,
                armY + GENERIC_BLOCK_TRANSLATE_Y * progress,
                armZ + GENERIC_BLOCK_TRANSLATE_Z * progress
        );
        poseStack.rotateDegrees(Axis.XP, GENERIC_BLOCK_ROT_X_DEG * progress);
        poseStack.rotateDegrees(Axis.YP, invert * GENERIC_BLOCK_ROT_Y_DEG * progress);
        poseStack.rotateDegrees(Axis.ZP, invert * GENERIC_BLOCK_ROT_Z_DEG * progress);
        poseStack.translate(-armX, -armY, -armZ);
    }

    /**
     * 注册渲染状态修改器，在实体处于矛盾同举状态时驱动第三人称副手手臂平滑或直接进入举盾姿态。
     */
    private void onRegisterRenderStateModifiers(RegisterRenderStateModifiersEvent event) {
        event.registerAvatarEntityModifier(new AvatarRenderStateModifier() {
            @Override
            public <T extends Avatar & ClientAvatarEntity> void accept(T avatar, AvatarRenderState renderState) {
                applyOffhandBlockArmPose(avatar, renderState);
            }
        });

        event.registerEntityModifier(
                new TypeToken<HumanoidMobRenderer<Mob, HumanoidRenderState, ?>>() {},
                SpearAndShieldClient::applyOffhandBlockArmPose
        );
    }

    private static void applyOffhandBlockArmPose(LivingEntity entity, ArmedEntityRenderState renderState) {
        if (DualBlockHelper.findActiveOffhandShield(entity, false) == null) {
            return;
        }
        HumanoidModel.ArmPose targetPose = SpearAndShieldConfig.isSmoothVisualRaiseEnabled()
                ? DualBlockArmPose.DUAL_BLOCK_ARM_POSE.getValue()
                : HumanoidModel.ArmPose.BLOCK;
        if (entity.getMainArm() == HumanoidArm.RIGHT) {
            renderState.leftArmPose = targetPose;
        } else {
            renderState.rightArmPose = targetPose;
        }
    }

    /**
     * 供客户端 {@code IsUsingItem} 条件模型属性判断副手盾牌是否应切换至举盾模型（{@code shield_blocking}）。
     * <p>
     * 仅在第一人称或第三人称的副手渲染上下文中放行，并在开启平滑动画时于举盾完成瞬间精准交接，
     * 避免影响物品栏、热键栏、展示框或掉落物外观。
     */
    public static boolean isVisualDualBlocking(
            @Nullable LivingEntity entity,
            ItemStack stack,
            ItemDisplayContext displayContext
    ) {
        if (entity == null || stack.isEmpty()) {
            return false;
        }

        // Hold My Items 在第一人称经由 THIRD_PERSON_*_HAND 渲染独立盾牌副本并刻意保持 IsUsingItem=false，
        // 交由其 Lua 弹簧脚本驱动举盾姿态；此处同步放手，避免与原生弹簧动画叠加导致模型翻折
        if (HoldMyItemsCompat.isInHmiFirstPersonRender(entity)) {
            return false;
        }

        boolean isLeftHandContext = displayContext == ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                || displayContext == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
        boolean isRightHandContext = displayContext == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                || displayContext == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;

        if (!DualBlockMath.matchesOffhandHandedness(
                entity.getMainArm() == HumanoidArm.RIGHT,
                isLeftHandContext,
                isRightHandContext
        )) {
            return false;
        }

        DualBlockHelper.ActiveShield active = DualBlockHelper.findActiveOffhandShield(entity, false);
        if (active == null) {
            return false;
        }

        ItemStack offhand = active.stack();
        if (stack != offhand && !ItemStack.isSameItemSameComponents(stack, offhand)) {
            return false;
        }

        boolean smoothEnabled = SpearAndShieldConfig.isSmoothVisualRaiseEnabled();
        int finishTicks = DualBlockHelper.computeVisualRaiseTicks(active.kineticWeapon());
        if (displayContext.firstPerson()) {
            return DualBlockMath.shouldUseBlockingModelInFirstPerson(smoothEnabled, entity.getTicksUsingItem(), finishTicks);
        }
        return DualBlockMath.shouldUseBlockingModelInThirdPerson(smoothEnabled, entity.getTicksUsingItem(), finishTicks);
    }
}
