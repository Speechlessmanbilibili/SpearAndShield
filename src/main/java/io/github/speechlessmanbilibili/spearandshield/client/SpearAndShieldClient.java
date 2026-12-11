package io.github.speechlessmanbilibili.spearandshield.client;

import com.google.common.reflect.TypeToken;
import io.github.speechlessmanbilibili.spearandshield.DualBlockHelper;
import io.github.speechlessmanbilibili.spearandshield.DualBlockMath;
import io.github.speechlessmanbilibili.spearandshield.SpearAndShieldMod;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import org.jetbrains.annotations.Nullable;

/**
 * 矛盾同举客户端专属入口。
 * <p>
 * 通过 NeoForge 原生 {@link RegisterRenderStateModifiersEvent} 驱动第三人称玩家与类人生物的副手举盾姿态，
 * 并接入 NeoForge 内置配置界面 {@link ConfigurationScreen}。
 */
@Mod(value = SpearAndShieldMod.MOD_ID, dist = Dist.CLIENT)
public final class SpearAndShieldClient {
    public SpearAndShieldClient(IEventBus modEventBus, ModContainer modContainer) {
        modContainer.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        modEventBus.addListener(this::onRegisterRenderStateModifiers);
    }

    /**
     * 注册渲染状态修改器，在实体处于矛盾同举状态时把副手侧手臂姿态调整为 {@link HumanoidModel.ArmPose#BLOCK}。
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
        if (entity.getMainArm() == HumanoidArm.RIGHT) {
            renderState.leftArmPose = HumanoidModel.ArmPose.BLOCK;
        } else {
            renderState.rightArmPose = HumanoidModel.ArmPose.BLOCK;
        }
    }

    /**
     * 供客户端 {@code IsUsingItem} 条件模型属性判断副手盾牌是否应切换至举盾模型（{@code shield_blocking}）。
     * <p>
     * 仅在第一人称或第三人称的副手渲染上下文中放行，避免影响物品栏、热键栏、展示框或掉落物外观。
     */
    public static boolean isVisualDualBlocking(
            @Nullable LivingEntity entity,
            ItemStack stack,
            ItemDisplayContext displayContext
    ) {
        if (entity == null || stack.isEmpty()) {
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
        return stack == offhand || ItemStack.isSameItemSameComponents(stack, offhand);
    }
}
