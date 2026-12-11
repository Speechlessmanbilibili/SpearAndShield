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

import io.github.speechlessmanbilibili.spearandshield.DualBlockHelper;
import io.github.speechlessmanbilibili.spearandshield.DualBlockMath;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.component.KineticWeapon;
import net.neoforged.fml.common.asm.enumextension.EnumProxy;
import net.neoforged.neoforge.client.IArmPoseTransformer;

/**
 * 通过 NeoForge 原生 {@link EnumProxy} 与 {@link IArmPoseTransformer} 扩展的第三人称平滑举盾手臂姿态。
 * <p>
 * 依据主手矛 {@link KineticWeapon#delayTicks()} 与 {@link HumanoidRenderState#ticksUsingItem}，
 * 将副手手臂从原版 {@code ArmPose.ITEM} 平滑插值至原版 {@code ArmPose.BLOCK}，确保第三人称举盾与举矛同步完成。
 */
public final class DualBlockArmPose {
    /** 原版 ArmPose.ITEM 的手臂抬起偏置（-π/10 弧度）。 */
    private static final float ITEM_ARM_X_ROT_OFFSET = (float) (Math.PI / 10.0);
    /** 原版 HumanoidModel#poseBlockingArm 的 X 轴基础俯仰偏置。 */
    private static final float BLOCK_ARM_X_ROT_OFFSET = 0.9424779F;
    /** 原版 HumanoidModel#poseBlockingArm 的头部俯仰钳制区间。 */
    private static final float BLOCK_HEAD_X_ROT_MIN = (float) (-Math.PI * 4.0 / 9.0);
    private static final float BLOCK_HEAD_X_ROT_MAX = 0.43633232F;
    /** 原版 HumanoidModel#poseBlockingArm 的 Y 轴基础内收角度（30°）与头部偏航钳制范围（±30°）。 */
    private static final float BLOCK_ARM_Y_ROT_BASE = 30.0F * (float) (Math.PI / 180.0);
    private static final float BLOCK_HEAD_Y_ROT_LIMIT = (float) (Math.PI / 6.0);

    /**
     * 供 {@code META-INF/enumextensions.json} 引用的 NeoForge 枚举扩展代理，
     * 在客户端加载 {@link HumanoidModel.ArmPose} 时注册 {@code SPEARANDSHIELD_DUAL_BLOCK} 常量。
     */
    public static final EnumProxy<HumanoidModel.ArmPose> DUAL_BLOCK_ARM_POSE = new EnumProxy<>(
            HumanoidModel.ArmPose.class,
            false,
            false,
            (IArmPoseTransformer) DualBlockArmPose::applyThirdPersonDualBlockPose
    );

    private DualBlockArmPose() {
    }

    /**
     * 将第三人称副手手臂从普通持握姿态平滑过渡到原版举盾姿态。
     */
    private static void applyThirdPersonDualBlockPose(
            HumanoidModel<?> model,
            HumanoidRenderState state,
            HumanoidArm arm
    ) {
        boolean isRight = arm == HumanoidArm.RIGHT;
        ModelPart armPart = isRight ? model.rightArm : model.leftArm;

        float baseXRot = armPart.xRot * 0.5F;
        float idleXRot = baseXRot - ITEM_ARM_X_ROT_OFFSET;
        float idleYRot = 0.0F;

        float blockXRot = baseXRot - BLOCK_ARM_X_ROT_OFFSET
                + Mth.clamp(model.head.xRot, BLOCK_HEAD_X_ROT_MIN, BLOCK_HEAD_X_ROT_MAX);
        float blockYRot = (isRight ? -BLOCK_ARM_Y_ROT_BASE : BLOCK_ARM_Y_ROT_BASE)
                + Mth.clamp(model.head.yRot, -BLOCK_HEAD_Y_ROT_LIMIT, BLOCK_HEAD_Y_ROT_LIMIT);

        float progress = 1.0F;
        KineticWeapon kineticWeapon = state.getMainHandItemStack().get(DataComponents.KINETIC_WEAPON);
        if (kineticWeapon != null) {
            int finishTicks = DualBlockHelper.computeVisualRaiseTicks(kineticWeapon);
            float linear = DualBlockMath.computeRaiseProgress(state.ticksUsingItem, finishTicks);
            progress = DualBlockMath.easeRaiseProgress(linear);
        }

        armPart.xRot = Mth.lerp(progress, idleXRot, blockXRot);
        armPart.yRot = Mth.lerp(progress, idleYRot, blockYRot);
    }
}
