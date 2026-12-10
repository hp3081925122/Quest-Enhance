package com.quest_enhance.mixin;

import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.fml.loading.moddiscovery.ModFileInfo;
import org.objectweb.asm.tree.ClassNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.service.MixinService;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

// 按运行环境中 FTB Quests JAR 的真实类文件存在性分流旧版（<= 2101.1.39）与新版（>= 2101.1.40）Mixin。
public final class QuestEnhanceMixinPlugin implements IMixinConfigPlugin {
    private static final Logger LOGGER = LoggerFactory.getLogger("quest_enhance.mixin");
    private static final String V41_MARKER_RESOURCE = "dev/ftb/mods/ftbquests/client/gui/quests/QuestDescriptionTextField.class";

    private boolean ftbV41;

    @Override
    public void onLoad(String mixinPackage) {
        this.ftbV41 = hasFtbResource(V41_MARKER_RESOURCE);
        LOGGER.info("Detected FTB Quests 1.21.1 description architecture: {}", this.ftbV41 ? "v41 (2101.1.40+)" : "legacy (<= 2101.1.39)");
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (mixinClassName.endsWith("LegacyMixin")) {
            return !this.ftbV41;
        }
        if (mixinClassName.endsWith("V41Mixin")) {
            return this.ftbV41;
        }
        return true;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    private static boolean hasFtbResource(String relPath) {
        LoadingModList modList = LoadingModList.get();
        if (modList != null) {
            ModFileInfo ftbQuests = modList.getModFileById("ftbquests");
            if (ftbQuests != null) {
                Path resource = ftbQuests.getFile().findResource(relPath.split("/"));
                if (resource != null && Files.exists(resource)) {
                    return true;
                }
            }
        }
        try (InputStream in = MixinService.getService().getResourceAsStream(relPath)) {
            return in != null;
        } catch (Throwable throwable) {
            return false;
        }
    }
}
