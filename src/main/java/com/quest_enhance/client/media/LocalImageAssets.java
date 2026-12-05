package com.quest_enhance.client.media;

import com.quest_enhance.QuestEnhance;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.file.Path;

public final class LocalImageAssets {
    private static final String LOCAL_TEXTURE_PREFIX = "textures/ftb/";

    private LocalImageAssets() {
    }

    // 仅接管本模组剪贴板落盘的 PNG，底层路径越界校验与动态纹理注册委托给 HPSlib。
    public static void ensureRegistered(ResourceLocation resourceLocation) {
        if (!isLocalImage(resourceLocation)) {
            return;
        }
        Path assetRoot = FMLPaths.CONFIGDIR.get()
                .resolve(QuestEnhance.MOD_ID)
                .resolve("assets")
                .resolve(QuestEnhance.MOD_ID);
        org.hp.hpslib.media.LocalImageAssets.ensureRegistered(assetRoot, resourceLocation);
    }

    // 仅接管本模组剪贴板落盘的 PNG，避免干预资源包中的普通图片
    private static boolean isLocalImage(ResourceLocation resourceLocation) {
        return resourceLocation != null
                && resourceLocation.getNamespace().equals(QuestEnhance.MOD_ID)
                && resourceLocation.getPath().startsWith(LOCAL_TEXTURE_PREFIX)
                && resourceLocation.getPath().endsWith(".png");
    }
}
