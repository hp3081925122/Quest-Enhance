package com.quest_enhance.common.integration;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;

// 委托 HPSlib 统一通过缓存反射读取可选 KubeJS 玩家的持久化数据。
public final class KubeJSPersistentDataBridge {
    private KubeJSPersistentDataBridge() {
    }

    public static CompoundTag get(Player player) {
        return org.hp.hpslib.data.KubeJSPersistentDataBridge.get(player);
    }
}
