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

import com.mojang.logging.LogUtils;
import io.github.speechlessmanbilibili.spearandshield.DualBlockHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * Hold My Items（HMI）客户端零硬依赖桥接层。
 * <p>
 * 通过惰性缓存的不可变 {@link MethodHandle} 快照探测 HMI 配置与接管条件，不引入任何编译期或运行期强依赖；
 * 当 HMI 未安装、在配置中关闭或上游内部签名发生不兼容变更时自动静默回退至原版行为。
 */
public final class HoldMyItemsCompat {
    private static final Logger LOGGER = LogUtils.getLogger();

    private static final String HMI_CONFIG_CLASS = "com.holdmylua.source.config.HmiConfig";
    private static final String IMMERSIVE_EATING_COMPAT_CLASS = "com.holdmylua.source.compat.ImmersiveEatingCompat";
    private static final String CARRY_ON_COMPAT_CLASS = "com.holdmylua.source.compat.CarryOnCompat";

    private static final ThreadLocal<HoldMyItemsBridgeState> BRIDGE_STATE =
            ThreadLocal.withInitial(HoldMyItemsBridgeState::new);

    /**
     * 不可变反射句柄快照，通过单一 {@code volatile} 字段实现跨线程原子发布与原子失效。
     */
    private record BridgeHandles(
            MethodHandle configGet,
            MethodHandle configEnabled,
            @Nullable MethodHandle immersiveEatingHandlesHands,
            @Nullable MethodHandle carryOnCarrying
    ) {
    }

    private static volatile boolean initialized;
    private static volatile boolean reflectionFailed;
    private static volatile @Nullable BridgeHandles handles;

    private HoldMyItemsCompat() {
    }

    /**
     * 检测 Hold My Items 是否已安装且当前在配置中处于启用状态。
     */
    public static boolean isHmiEnabled() {
        ensureInitialized();
        BridgeHandles snapshot = handles;
        if (snapshot == null) {
            return false;
        }
        return readHmiEnabled(snapshot);
    }

    /**
     * 判断当前帧 Hold My Items 是否正在接管本地玩家的第一人称手部渲染。
     * <p>
     * 判定条件与 HMI {@code HeldItemRendererMixin#renderOverhaul} 保持一致：
     * HMI 已启用、玩家非望远镜瞄准状态，且未被 Immersive Eating（{@code handlesHands}）或 Carry On（{@code carrying}）接管。
     */
    public static boolean isHmiFirstPersonOverhaulActive(@Nullable LocalPlayer player) {
        if (player == null || player.isScoping()) {
            return false;
        }
        ensureInitialized();
        BridgeHandles snapshot = handles;
        if (snapshot == null || !readHmiEnabled(snapshot)) {
            return false;
        }
        if (invokeOptionalPlayerPredicate(snapshot.immersiveEatingHandlesHands(), player)) {
            return false;
        }
        return !invokeOptionalPlayerPredicate(snapshot.carryOnCarrying(), player);
    }

    /**
     * 在 HMI 评估某只手的 Lua 动画子步或蓝图信号前进入桥接作用域。
     * <p>
     * 先显式压入屏蔽帧隔绝可能存在的外层作用域，再在真实实体状态下校验矛盾同举条件与
     * {@link ItemUseAnimation#BLOCK} 动画类型；全部满足后再将栈顶升级为当前玩家，
     * 精准驱动 HMI 原生盾牌阻尼弹簧动画（如 {@code shield_block.lua}）及第三方动画包，
     * 同时避免携带 {@code BLOCKS_ATTACKS} 但主动作是吃喝、拉弓或举矛的混合物品误触发其他副手动画。
     */
    public static void beginOffhandEvaluation(
            @Nullable LocalPlayer player,
            @Nullable InteractionHand hand,
            @Nullable ItemStack renderedStack
    ) {
        HoldMyItemsBridgeState state = BRIDGE_STATE.get();
        // 先压入空屏蔽帧，确保下方 DualBlockHelper 读取到的是真实主手与使用状态，杜绝嵌套重入自相矛盾
        state.pushEvaluation(null);

        if (player == null || hand != InteractionHand.OFF_HAND || renderedStack == null || renderedStack.isEmpty()) {
            return;
        }
        if (renderedStack.getUseAnimation() != ItemUseAnimation.BLOCK) {
            return;
        }
        if (!isHmiFirstPersonOverhaulActive(player)) {
            return;
        }

        DualBlockHelper.ActiveShield active = DualBlockHelper.findActiveOffhandShield(player, false);
        if (active == null) {
            return;
        }

        ItemStack offhand = active.stack();
        if (renderedStack == offhand || ItemStack.isSameItemSameComponents(renderedStack, offhand)) {
            state.replaceTopEvaluation(player);
        }
    }

    /**
     * 退出当前 HMI 手部评估作用域。
     */
    public static void endOffhandEvaluation() {
        BRIDGE_STATE.get().popEvaluation();
    }

    /**
     * 强制清空当前线程的 HMI 评估作用域（用于 {@code ScriptTickSystem#tick} 入口与退出时的异常兜底清理）。
     */
    public static void clearEvaluationScope() {
        BRIDGE_STATE.get().clearEvaluation();
    }

    /**
     * 供客户端 {@code LivingEntity} 桥接 Mixin 查询：当前是否需要向 HMI 返回副手举盾状态。
     */
    public static boolean isSpoofingOffhandBlock(@Nullable LivingEntity entity) {
        return entity != null && BRIDGE_STATE.get().isSpoofing(entity);
    }

    /**
     * 进入第一人称手部渲染阶段。
     */
    public static void beginFirstPersonRender() {
        BRIDGE_STATE.get().enterFirstPersonRender();
    }

    /**
     * 退出第一人称手部渲染阶段。
     */
    public static void endFirstPersonRender() {
        BRIDGE_STATE.get().exitFirstPersonRender();
    }

    /**
     * 判断当前是否正处于 HMI 接管下的第一人称手部渲染阶段。
     * <p>
     * HMI 在第一人称通过 {@code THIRD_PERSON_*_HAND} 上下文渲染盾牌副本并刻意保持 {@code IsUsingItem=false}，
     * 从而由 Lua 弹簧脚本完整驱动举盾姿态；此时 {@code IsUsingItemMixin} 必须放手，同时不影响真正的 F5 第三人称与联机他视角。
     */
    public static boolean isInHmiFirstPersonRender(@Nullable LivingEntity entity) {
        if (!BRIDGE_STATE.get().isInFirstPersonRender()) {
            return false;
        }
        if (!(entity instanceof LocalPlayer localPlayer)) {
            return false;
        }
        return localPlayer == Minecraft.getInstance().player && isHmiFirstPersonOverhaulActive(localPlayer);
    }

    private static boolean readHmiEnabled(BridgeHandles snapshot) {
        try {
            Object config = snapshot.configGet().invoke();
            if (config == null) {
                return false;
            }
            return (boolean) snapshot.configEnabled().invoke(config);
        } catch (Throwable t) {
            disableBridgeOnce("读取 Hold My Items 启用状态失败，自动回退至原版第一人称举盾渲染", t);
            return false;
        }
    }

    private static void ensureInitialized() {
        if (initialized) {
            return;
        }
        synchronized (HoldMyItemsCompat.class) {
            if (initialized) {
                return;
            }
            try {
                ClassLoader loader = HoldMyItemsCompat.class.getClassLoader();
                Class<?> configClass = Class.forName(HMI_CONFIG_CLASS, false, loader);
                MethodHandles.Lookup lookup = MethodHandles.publicLookup();
                MethodHandle getHandle = lookup.findStatic(configClass, "get", MethodType.methodType(configClass));
                MethodHandle enabledHandle = lookup.findGetter(configClass, "enabled", boolean.class);
                MethodHandle eatingHandle = findOptionalStaticPredicate(
                        loader,
                        lookup,
                        IMMERSIVE_EATING_COMPAT_CLASS,
                        "handlesHands",
                        AbstractClientPlayer.class
                );
                MethodHandle carryOnHandle = findOptionalStaticPredicate(
                        loader,
                        lookup,
                        CARRY_ON_COMPAT_CLASS,
                        "carrying",
                        Player.class
                );
                handles = new BridgeHandles(getHandle, enabledHandle, eatingHandle, carryOnHandle);
            } catch (ClassNotFoundException ignored) {
                // 未安装 Hold My Items 属于常规场景，保持句柄快照为空即可
            } catch (Throwable t) {
                disableBridgeOnce("初始化 Hold My Items 反射桥接失败，自动回退至原版第一人称举盾渲染", t);
            } finally {
                initialized = true;
            }
        }
    }

    private static @Nullable MethodHandle findOptionalStaticPredicate(
            ClassLoader loader,
            MethodHandles.Lookup lookup,
            String className,
            String methodName,
            Class<?> parameterType
    ) {
        try {
            Class<?> targetClass = Class.forName(className, false, loader);
            return lookup.findStatic(targetClass, methodName, MethodType.methodType(boolean.class, parameterType));
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static boolean invokeOptionalPlayerPredicate(@Nullable MethodHandle handle, LocalPlayer player) {
        if (handle == null) {
            return false;
        }
        try {
            return (boolean) handle.invoke(player);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static void disableBridgeOnce(String message, Throwable cause) {
        handles = null;
        if (!reflectionFailed) {
            reflectionFailed = true;
            LOGGER.warn("[SpearAndShield] {}", message, cause);
        }
    }
}
