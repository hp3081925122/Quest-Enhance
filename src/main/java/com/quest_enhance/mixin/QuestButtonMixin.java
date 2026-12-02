package com.quest_enhance.mixin;

import com.quest_enhance.QuestEnhance;
import com.quest_enhance.client.canvas.DecorativeLineMenus;
import com.quest_enhance.client.canvas.HiddenDependencyLineMenus;
import com.quest_enhance.client.config.QuestEnhanceClientConfig;
import com.quest_enhance.client.media.VideoSupport;
import com.quest_enhance.client.quest.KillTaskEntityPreview;
import com.quest_enhance.client.quest.QuestEntityModel;
import com.quest_enhance.client.quest.QuestVideoData;
import com.quest_enhance.client.quest.BulkQuestEdit;
import com.quest_enhance.client.quest.QuestBackgroundMenus;
import com.quest_enhance.client.quest.QuestButtonDrawHook;
import com.quest_enhance.client.quest.QuestSelectionTransform;
import com.quest_enhance.common.QuestBackground;
import dev.ftb.mods.ftblibrary.icon.Color4I;
import dev.ftb.mods.ftblibrary.icon.Icon;
import dev.ftb.mods.ftblibrary.client.icon.IconHelper;
import dev.ftb.mods.ftblibrary.client.gui.widget.ContextMenuItem;
import dev.ftb.mods.ftblibrary.client.gui.widget.Panel;
import dev.ftb.mods.ftblibrary.client.gui.theme.Theme;
import dev.ftb.mods.ftblibrary.client.gui.input.MouseButton;
import dev.ftb.mods.ftbquests.client.gui.ContextMenuBuilder;
import dev.ftb.mods.ftbquests.client.gui.quests.QuestButton;
import dev.ftb.mods.ftbquests.client.gui.quests.QuestLinkButton;
import dev.ftb.mods.ftbquests.client.gui.quests.QuestScreen;
import dev.ftb.mods.ftbquests.quest.Movable;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.quest.QuestObjectBase;
import dev.ftb.mods.ftbquests.quest.task.KillTask;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import dev.ftb.mods.ftblibrary.client.gui.widget.Button;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(value = QuestButton.class, priority = 1500, remap = false)
public abstract class QuestButtonMixin extends Button implements QuestButtonDrawHook {
    protected QuestButtonMixin(Panel panel, Component title, Icon<?> icon) {
        super(panel, title, icon);
    }

    @Shadow
    @Final
    protected QuestScreen questScreen;

    @Shadow
    @Final
    Quest quest;

    @Unique
    private KillTaskEntityPreview quest_enhance$entity_preview;

    @Unique
    private boolean quest_enhance$background_render_logged;

    @Unique
    private boolean quest_enhance$entity_model_render_logged;

    @Unique
    private Icon<?> quest_enhance$saved_icon;

    @Unique
    private boolean quest_enhance$vanilla_draw_reached;

    @Unique
    private boolean quest_enhance$logged_compat_fallback;

    @Override
    @Unique
    public void quest_enhance$prepare_draw() {
        this.quest_enhance$vanilla_draw_reached = false;
        this.quest_enhance$saved_icon = null;
        if (this.quest_enhance$should_hide_original_icon()) {
            this.quest_enhance$saved_icon = this.icon;
            this.icon = Color4I.empty();
        }
    }

    @Unique
    private boolean quest_enhance$should_hide_original_icon() {
        ItemStack raw_icon = ((QuestObjectBaseAccessor) (Object) this.quest).quest_enhance$get_raw_icon();
        return this.quest_enhance$get_entity_model() != null
                || QuestVideoData.isPlaceholder(raw_icon);
    }

    // 阻止原图标绘制，为手动模型或自动击杀任务模型保留节点中央区域
    @Redirect(
            method = "draw",
            at = @At(
                    value = "INVOKE",
                    target = "Ldev/ftb/mods/ftblibrary/icon/Icon;isEmpty()Z",
                    ordinal = 0
            )
    )
    private boolean quest_enhance$hide_replaced_icon(Icon icon) {
        return this.quest_enhance$should_hide_original_icon() || icon.isEmpty();
    }

    // 由 PanelMixin 在 drawWidget 结束后调用，恢复图标、补绘被其它模组跳过的自定义内容并绘制视频播放区域
    @Override
    @Unique
    public void quest_enhance$finish_draw(
            GuiGraphicsExtractor graphics,
            Theme theme,
            int x,
            int y,
            int width,
            int height
    ) {
        if (this.quest_enhance$saved_icon != null) {
            this.icon = this.quest_enhance$saved_icon;
            this.quest_enhance$saved_icon = null;
        }

        // 若其它模组在 HEAD 取消了原版 draw，则补绘本模组的自定义背景与 3D 实体模型
        if (!this.quest_enhance$vanilla_draw_reached) {
            if (!this.quest_enhance$logged_compat_fallback) {
                QuestEnhance.LOGGER.debug(
                        "QuestButton.draw was intercepted before vanilla path; applying Quest Enhance fallback rendering for quest {}",
                        this.quest.getId()
                );
                this.quest_enhance$logged_compat_fallback = true;
            }
            boolean drew_custom_background = this.quest_enhance$render_custom_background(graphics, x, y, width, height);
            if (drew_custom_background && !this.quest_enhance$should_hide_original_icon() && !this.icon.isEmpty()) {
                int icon_size = (int) ((float) width * 0.6666667F * (float) this.quest.getIconScale());
                int icon_x = x + (width - icon_size) / 2;
                int icon_y = y + (height - icon_size) / 2;
                IconHelper.renderIcon(this.icon, graphics, icon_x, icon_y, icon_size, icon_size);
            }
            this.quest_enhance$render_entity_model(graphics, x, y, width, height);
        }

        ItemStack raw_icon = ((QuestObjectBaseAccessor) (Object) this.quest).quest_enhance$get_raw_icon();
        if (QuestVideoData.getVideo(raw_icon).isEmpty()) {
            return;
        }

        int button_size = Math.max(8, Math.min(14, Math.min(width, height) / 2));
        int button_x = x + width - button_size;
        int button_y = y + height - button_size;
        graphics.fill(button_x, button_y, button_x + button_size, button_y + button_size, 0xD0000000);
        graphics.centeredText(
                Minecraft.getInstance().font,
                Component.literal("▶"),
                button_x + button_size / 2,
                button_y + (button_size - 8) / 2,
                0xFFFFFFFF
        );
    }

    // 只拦截播放区域的普通左键，节点其余区域仍按 FTB 原逻辑打开任务
    @Inject(method = "onClicked", at = @At("HEAD"), cancellable = true)
    private void quest_enhance$open_quest_video(MouseButton mouse_button, CallbackInfo callback_info) {
        if (!mouse_button.isLeft() || Minecraft.getInstance().hasControlDown() || Minecraft.getInstance().hasAltDown()) {
            return;
        }

        ItemStack raw_icon = ((QuestObjectBaseAccessor) (Object) this.quest).quest_enhance$get_raw_icon();
        String video_path = QuestVideoData.getVideo(raw_icon).orElse(null);
        if (video_path == null) {
            return;
        }

        QuestButton button = (QuestButton) (Object) this;
        int button_size = Math.max(8, Math.min(14, Math.min(button.getWidth(), button.getHeight()) / 2));
        int mouse_x = button.getMouseX();
        int mouse_y = button.getMouseY();
        if (mouse_x >= button.getX() + button.getWidth() - button_size
                && mouse_y >= button.getY() + button.getHeight() - button_size) {
            VideoSupport.open(video_path);
            callback_info.cancel();
        }
    }

    // 在任务或辅助点组成的批量操作菜单中加入装饰线与前置线操作
    @ModifyArg(
            method = "onClicked",
            at = @At(
                    value = "INVOKE",
                    target = "Ldev/ftb/mods/ftblibrary/client/gui/widget/BaseScreen;openContextMenu(Ljava/util/List;)Ldev/ftb/mods/ftblibrary/client/gui/widget/ContextMenu;"
            ),
            index = 0
    )
    private List<ContextMenuItem> quest_enhance$add_decorative_line_menu(
            List<ContextMenuItem> context_menu
    ) {
        Movable clicked_object = (Object) this instanceof QuestLinkButton
                ? ((QuestLinkButtonAccessor) (Object) this).quest_enhance$get_link()
                : this.quest;
        BulkQuestEdit.append(context_menu, this.questScreen);
        if (!((Object) this instanceof QuestLinkButton)) {
            QuestBackgroundMenus.appendBulk(context_menu, this.questScreen);
        }
        DecorativeLineMenus.append(context_menu, this.questScreen, clicked_object);
        List<ContextMenuItem> appended_menu = HiddenDependencyLineMenus.append(
                context_menu,
                this.questScreen,
                clicked_object
        );
        if (((QuestScreenAccessor) (Object) this.questScreen)
                .quest_enhance$get_selected_objects()
                .stream()
                .distinct()
                .count() > 1L) {
            int separator_index = appended_menu.indexOf(ContextMenuItem.SEPARATOR);
            if (separator_index < 0) {
                separator_index = appended_menu.size();
            }
            appended_menu.add(separator_index, QuestSelectionTransform.createMenu(this.questScreen));
        }
        return appended_menu;
    }

    // 在未选中任务的原版右键菜单顶部加入前置线编辑入口
    @Redirect(
            method = "onClicked",
            at = @At(
                    value = "INVOKE",
                    target = "Ldev/ftb/mods/ftbquests/client/gui/ContextMenuBuilder;create(Ldev/ftb/mods/ftbquests/quest/QuestObjectBase;Ldev/ftb/mods/ftbquests/client/gui/quests/QuestScreen;Ldev/ftb/mods/ftblibrary/client/gui/widget/Button;)Ldev/ftb/mods/ftbquests/client/gui/ContextMenuBuilder;"
            )
    )
    private ContextMenuBuilder quest_enhance$add_dependency_line_to_standard_menu(
            QuestObjectBase object,
            QuestScreen quest_screen,
            Button button
    ) {
        ContextMenuBuilder context_menu = ContextMenuBuilder.create(object, quest_screen, button);
        List<ContextMenuItem> appended_menu = HiddenDependencyLineMenus.append(
                new java.util.ArrayList<>(),
                quest_screen,
                (Object) this instanceof QuestLinkButton
                        ? ((QuestLinkButtonAccessor) (Object) this).quest_enhance$get_link()
                        : this.quest
        );
        if (!((Object) this instanceof QuestLinkButton)) {
            appended_menu.add(0, QuestBackgroundMenus.createSingle(this.quest, quest_screen));
            appended_menu.add(1, QuestBackgroundMenus.createViewSingle(this.quest, quest_screen));
        }
        context_menu.insertAtTop(appended_menu);
        return context_menu;
    }

    // 在节点底色绘制完成后、轮廓和图标绘制前绘制普通任务背景图片
    @Inject(
            method = "draw",
            at = @At(
                    value = "INVOKE",
                    target = "Ldev/ftb/mods/ftblibrary/client/icon/IconHelper;renderIcon(Ldev/ftb/mods/ftblibrary/icon/Icon;Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIII)V",
                    ordinal = 1,
                    shift = At.Shift.AFTER
            )
    )
    private void quest_enhance$draw_quest_background(
            GuiGraphicsExtractor graphics,
            Theme theme,
            int x,
            int y,
            int width,
            int height,
            CallbackInfo callback_info
    ) {
        this.quest_enhance$render_custom_background(graphics, x, y, width, height);
    }

    @Unique
    private boolean quest_enhance$render_custom_background(
            GuiGraphicsExtractor graphics,
            int x,
            int y,
            int width,
            int height
    ) {
        if ((Object) this instanceof QuestLinkButton) {
            return false;
        }

        Identifier resource_id = QuestBackground.get(this.quest).orElse(null);
        if (resource_id == null) {
            return false;
        }

        Icon<?> background_icon = Icon.getIcon(resource_id);
        if (!this.quest_enhance$background_render_logged) {
            this.quest_enhance$background_render_logged = true;
            QuestEnhance.LOGGER.debug(
                    "Rendering quest background: quest={}, resource={}, iconType={}, empty={}",
                    this.quest.getId(),
                    resource_id,
                    background_icon.getClass().getSimpleName(),
                    background_icon.isEmpty()
            );
        }
        if (background_icon.isEmpty()) {
            return false;
        }

        IconHelper.renderIcon(background_icon, graphics, x, y, width, height);
        return true;
    }

    // 在节点背景之后、状态覆盖图标之前绘制实体模型
    @Inject(
            method = "draw",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;pose()Lorg/joml/Matrix3x2fStack;",
                    shift = At.Shift.BEFORE
            )
    )
    private void quest_enhance$draw_quest_entity_model(
            GuiGraphicsExtractor graphics,
            Theme theme,
            int x,
            int y,
            int width,
            int height,
            CallbackInfo callback_info
    ) {
        this.quest_enhance$vanilla_draw_reached = true;
        this.quest_enhance$render_entity_model(graphics, x, y, width, height);
    }

    @Unique
    private void quest_enhance$render_entity_model(
            GuiGraphicsExtractor graphics,
            int x,
            int y,
            int width,
            int height
    ) {
        Identifier entity_id = this.quest_enhance$get_entity_model();
        if (entity_id == null) {
            return;
        }

        // 按 FTB 原节点图标缩放规则计算模型占用区域
        if (this.quest_enhance$entity_preview == null) {
            this.quest_enhance$entity_preview = new KillTaskEntityPreview();
        }
        int model_size = Math.max(1, Math.min(
                Math.min(width, height),
                Math.round(width * 0.6666667F * (float) this.quest.getIconScale())
        ));
        int model_x = x + (width - model_size) / 2;
        int model_y = y + (height - model_size) / 2;
        boolean rendered = this.quest_enhance$entity_preview.render(
                entity_id,
                graphics,
                model_x,
                model_y,
                model_size,
                model_size,
                false
        );
        if (!this.quest_enhance$entity_model_render_logged) {
            this.quest_enhance$entity_model_render_logged = true;
            QuestEnhance.LOGGER.debug(
                    "Rendered quest entity model: quest={}, entity={}, rendered={}, taskCount={}",
                    this.quest.getId(),
                    entity_id,
                    rendered,
                    this.quest.getTasks().size()
            );
        }
    }

    // 手动模型优先，普通自定义图标次之，最后使用单个击杀任务的目标实体
    @Unique
    private Identifier quest_enhance$get_entity_model() {
        if (!QuestEnhanceClientConfig.RENDER_KILL_TASK_ENTITY_MODELS.get()) {
            return null;
        }

        ItemStack raw_icon = ((QuestObjectBaseAccessor) (Object) this.quest).quest_enhance$get_raw_icon();
        Identifier explicit_model = QuestEntityModel.getEntityModel(raw_icon).orElse(null);
        if (explicit_model != null) {
            return explicit_model;
        }
        if (!raw_icon.isEmpty() && !QuestVideoData.isPlaceholder(raw_icon)) {
            return null;
        }

        // 任务可以同时包含勾选任务和一个击杀任务，仍然使用唯一击杀任务的实体模型
        KillTask kill_task = null;
        for (Object task : this.quest.getTasks()) {
            if (!(task instanceof KillTask candidate)) {
                continue;
            }
            if (kill_task != null) {
                return null;
            }
            kill_task = candidate;
        }
        return kill_task == null
                ? null
                : ((KillTaskAccessor) kill_task).quest_enhance$get_entity();
    }
}
