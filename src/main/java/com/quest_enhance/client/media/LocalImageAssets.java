package com.quest_enhance.client.media;

import com.quest_enhance.QuestEnhance;
import net.minecraft.resources.Identifier;
import net.neoforged.fml.loading.FMLPaths;

import java.nio.file.Path;

public final class LocalImageAssets {
    private static final String LOCAL_TEXTURE_PREFIX = "textures/ftb/";

    private LocalImageAssets() {
    }

    // 仅接管本模组剪贴板落盘的 PNG，底层路径越界校验与动态纹理注册委托给 HPSlib。
    public static void ensureRegistered(Identifier resource_id) {
        if (!isLocalImage(resource_id)) {
            return;
        }
        Path asset_root = FMLPaths.CONFIGDIR.get()
                .resolve(QuestEnhance.MOD_ID)
                .resolve("assets")
                .resolve(QuestEnhance.MOD_ID);
        org.hp.hpslib.media.LocalImageAssets.ensureRegistered(asset_root, resource_id);
    }

    // 仅接管本模组剪贴板落盘的 PNG，避免干预资源包中的普通图片
    private static boolean isLocalImage(Identifier resource_id) {
        return resource_id != null
                && resource_id.getNamespace().equals(QuestEnhance.MOD_ID)
                && resource_id.getPath().startsWith(LOCAL_TEXTURE_PREFIX)
                && resource_id.getPath().endsWith(".png");
    }
}
