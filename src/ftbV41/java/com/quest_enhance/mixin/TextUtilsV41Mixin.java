package com.quest_enhance.mixin;

import dev.ftb.mods.ftblibrary.util.client.ClientTextComponentUtils;
import dev.ftb.mods.ftbquests.util.TextUtils;
import dev.ftb.mods.ftbquests.util.component.QuestDescriptionLine;
import dev.ftb.mods.ftbquests.util.component.TextContentLine;
import net.minecraft.core.HolderLookup;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// 仅在新版 FTB Quests（>= 2101.1.40）客户端启用：
// 新版 TextUtils.parseRawText 对除 {image:}/{open_url:}/{@pagebreak} 外的 {...} 一律按 JSON 解析并在失败时返回 <Error>，
// 此处在 HEAD 拦截本模组的 GIF、表格、视频与 Base64 物品图标标记并交回 ClientTextComponentUtils.parse，
// 使任务详情页与编辑器实时预览（PreviewPanel）都能正确解析。
@Mixin(value = TextUtils.class, remap = false)
public abstract class TextUtilsV41Mixin {
    @Inject(method = "parseRawText", at = @At("HEAD"), cancellable = true)
    private static void quest_enhance$parse_custom_markup(
            String raw,
            HolderLookup.Provider provider,
            CallbackInfoReturnable<QuestDescriptionLine> callback_info
    ) {
        if (raw == null) {
            return;
        }
        String trimmed = raw.trim();
        if (!trimmed.endsWith("}")) {
            return;
        }
        if (trimmed.startsWith("{quest_enhance_gif:")
                || trimmed.startsWith("{quest_enhance_table:")
                || trimmed.startsWith("{quest_enhance_video:")
                || trimmed.startsWith("{quest_enhance_item:")) {
            callback_info.setReturnValue(new TextContentLine(ClientTextComponentUtils.parse(trimmed)));
        }
    }
}
