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

package io.github.speechlessmanbilibili.spearandshield;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.UseEffects;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.ModifyDefaultComponentsEvent;

/**
 * 矛盾同举（SpearAndShield）模组主入口。
 */
@Mod(SpearAndShieldMod.MOD_ID)
public final class SpearAndShieldMod {
    public static final String MOD_ID = "spearandshield";

    /** 与 MC 26.3 原版矛一致的满速可疾跑使用效果组件。 */
    private static final UseEffects SPEAR_FULL_SPEED_USE_EFFECTS = new UseEffects(true, false, 1.0F);

    public SpearAndShieldMod(IEventBus modEventBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.LOCAL, SpearAndShieldConfig.SPEC);
        modEventBus.addListener(EventPriority.LOWEST, this::onModifyDefaultComponents);
        NeoForge.EVENT_BUS.register(new DualBlockEventHandler());
    }

    /**
     * 为未自定义 {@link DataComponents#USE_EFFECTS}（仍停留在原版默认减速值 {@link UseEffects#DEFAULT} 或缺失）
     * 的第三方动能武器（矛）补齐原版矛同款满速可疾跑组件。
     */
    private void onModifyDefaultComponents(ModifyDefaultComponentsEvent event) {
        if (!SpearAndShieldConfig.shouldEnsureSpearNoSlowdown()) {
            return;
        }
        event.modifyMatching(
                (item, components) -> {
                    if (components.get(DataComponents.KINETIC_WEAPON) == null) {
                        return false;
                    }
                    UseEffects current = components.get(DataComponents.USE_EFFECTS);
                    return current == null || UseEffects.DEFAULT.equals(current);
                },
                (components, context, item) -> components.set(DataComponents.USE_EFFECTS, SPEAR_FULL_SPEED_USE_EFFECTS)
        );
    }
}
