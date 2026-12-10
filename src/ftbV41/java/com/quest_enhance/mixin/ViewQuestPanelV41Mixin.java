package com.quest_enhance.mixin;

import com.quest_enhance.client.description.DescriptionComponentMenu;
import com.quest_enhance.client.description.PlayerPersistentDataClient;
import com.quest_enhance.client.description.QuestDescriptionGif;
import com.quest_enhance.client.description.QuestDescriptionWidthContext;
import com.quest_enhance.client.description.V41GifImageWidget;
import dev.ftb.mods.ftblibrary.icon.Icon;
import dev.ftb.mods.ftblibrary.ui.BlankPanel;
import dev.ftb.mods.ftblibrary.ui.Panel;
import dev.ftb.mods.ftblibrary.ui.Widget;
import dev.ftb.mods.ftblibrary.util.client.ImageComponent;
import dev.ftb.mods.ftbquests.client.gui.quests.ViewQuestPanel;
import dev.ftb.mods.ftbquests.client.gui.quests.embedded.BaseContentsWidget;
import dev.ftb.mods.ftbquests.client.gui.quests.embedded.ImageContentsWidget;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.quest.translation.TranslationKey;
import dev.ftb.mods.ftbquests.util.component.Alignment;
import dev.ftb.mods.ftbquests.util.component.ImageContentLine;
import dev.ftb.mods.ftbquests.util.component.QuestDescriptionLine;
import dev.ftb.mods.ftbquests.util.component.TextContentLine;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

// 仅在新版 FTB Quests（>= 2101.1.40）启用：适配 QuestDescriptionLine 模型与 editDescLineInternal。
@Mixin(value = ViewQuestPanel.class, remap = false)
public abstract class ViewQuestPanelV41Mixin {
    @Shadow
    private BlankPanel panelText;

    @Shadow
    private Quest quest;

    // 从新版 List<QuestDescriptionLine> 中提取全部文本组件，向服务端预请求玩家持久化数据
    @Inject(method = "addWidgets", at = @At("HEAD"))
    private void quest_enhance$request_player_persistent_data(CallbackInfo callback_info) {
        if (this.quest == null) {
            return;
        }
        List<Component> components = new ArrayList<>();
        for (QuestDescriptionLine line : this.quest.getDescription()) {
            if (line instanceof TextContentLine text_line) {
                components.add(text_line.getComponent());
            }
        }
        PlayerPersistentDataClient.request(components, (Panel) (Object) this);
    }

    // 拦截新版描述行编辑入口：为新建图片默认开启自适应，并分流 GIF / 物品图片 / 网络图片 / 自定义 JSON 组件
    @Inject(method = "editDescLineInternal", at = @At("HEAD"), cancellable = true)
    private void quest_enhance$edit_description_component(
            Widget clicked_widget,
            int line,
            CallbackInfo callback_info
    ) {
        if (this.panelText != null) {
            QuestDescriptionWidthContext.activate(this.panelText.getWidth());
        }

        // 从右键菜单或快捷键新建图片时默认开启自适应宽度
        if (line == -1) {
            if (clicked_widget instanceof ImageContentsWidget image_widget) {
                image_widget.getContent().setFit(true);
            }
            return;
        }

        if (this.quest == null || line < 0 || line >= this.quest.getRawDescription().size()) {
            return;
        }

        Panel panel = (Panel) (Object) this;
        String raw_text = this.quest.getRawDescription().get(line);
        Consumer<String> save = edited -> {
            this.quest.modifyTranslatableListValue(
                    TranslationKey.QUEST_DESC,
                    description -> {
                        if (line < description.size()) {
                            description.set(line, edited);
                        }
                    }
            );
            panel.refreshWidgets();
        };

        // 本模组 GIF 标记始终交由 GIF 配置界面编辑
        if (QuestDescriptionGif.getData(raw_text).isPresent()) {
            DescriptionComponentMenu.editGif(panel, raw_text, save);
            callback_info.cancel();
            return;
        }

        // 本模组 Base64 物品图标标记（通过 V41GifImageWidget 渲染）交由物品图标配置界面编辑
        if (clicked_widget instanceof V41GifImageWidget custom_image_widget) {
            ImageComponent image_component = custom_image_widget.getImageComponent();
            String image_id = image_component.imageStr();
            if (raw_text.trim().startsWith("{quest_enhance_item:")
                    || (image_id != null && image_id.startsWith("item:"))) {
                Component raw_component = custom_image_widget.getRawComponent();
                HoverEvent hover_event = raw_component == null ? null : raw_component.getStyle().getHoverEvent();
                Component hover_component = hover_event == null
                        ? null
                        : hover_event.getValue(HoverEvent.Action.SHOW_TEXT);
                String hover_text = hover_component == null ? "" : hover_component.getString();
                DescriptionComponentMenu.editItemIcon(panel, image_component, hover_text, save);
                callback_info.cancel();
                return;
            }
        }

        // 物品图标与网络图片交由对应配置界面编辑，避免被仅支持纹理资源的原生选择器破坏
        if (clicked_widget instanceof ImageContentsWidget image_widget) {
            ImageContentLine content = image_widget.getContent();
            String image_id = content.getResource();
            if (image_id == null) {
                return;
            }
            boolean item_icon = image_id.startsWith("item:");
            boolean remote_image = image_id.startsWith("http://") || image_id.startsWith("https://");
            if (!item_icon && !remote_image) {
                return;
            }

            ImageComponent bridge = new ImageComponent();
            bridge.setImage(Icon.getIcon(image_id));
            bridge.setWidth(content.getWidth());
            bridge.setHeight(content.getHeight());
            bridge.setAlign(quest_enhance$toImageAlign(content.getAlign()));
            bridge.setFit(content.isFit());
            String hover_text = content.getTooltip() == null ? "" : content.getTooltip();
            if (item_icon) {
                DescriptionComponentMenu.editItemIcon(panel, bridge, hover_text, save);
            } else {
                DescriptionComponentMenu.editRemoteImage(panel, bridge, hover_text, save);
            }
            callback_info.cancel();
            return;
        }

        // 其他原生内嵌组件（物品、流体、分页符等）交给 FTB 原生逻辑
        if (clicked_widget instanceof BaseContentsWidget<?>) {
            return;
        }

        boolean handled = DescriptionComponentMenu.edit(panel, raw_text, save);
        if (handled) {
            callback_info.cancel();
        }
    }

    @Unique
    private static ImageComponent.ImageAlign quest_enhance$toImageAlign(Alignment align) {
        if (align == Alignment.LEFT) {
            return ImageComponent.ImageAlign.LEFT;
        }
        if (align == Alignment.RIGHT) {
            return ImageComponent.ImageAlign.RIGHT;
        }
        return ImageComponent.ImageAlign.CENTER;
    }
}
