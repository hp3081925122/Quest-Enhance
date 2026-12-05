package com.quest_enhance.client.description;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.quest_enhance.client.media.GifSelectionScreen;
import com.quest_enhance.client.media.VideoSelectionScreen;
import com.quest_enhance.client.media.VideoSupport;
import com.quest_enhance.common.description.PlayerPersistentDataDescription;
import com.quest_enhance.common.description.QuestDescriptionComponents;
import dev.ftb.mods.ftblibrary.client.config.EditableConfigGroup;
import dev.ftb.mods.ftblibrary.client.config.editable.EditableItemStack;
import dev.ftb.mods.ftblibrary.client.config.gui.EditConfigScreen;
import dev.ftb.mods.ftblibrary.client.config.gui.resource.SelectItemStackScreen;
import dev.ftb.mods.ftblibrary.client.gui.widget.ContextMenuItem;
import dev.ftb.mods.ftblibrary.client.gui.widget.Panel;
import dev.ftb.mods.ftblibrary.client.util.ImageComponent;
import dev.ftb.mods.ftblibrary.client.util.ImageComponent.ImageAlign;
import dev.ftb.mods.ftblibrary.icon.Icons;
import dev.ftb.mods.ftblibrary.icon.ItemIcon;
import dev.ftb.mods.ftbquests.client.FTBQuestsClient;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import org.hp.hpslib.ftbquests.editor.QuestDescriptionEditorAccess;
import org.hp.hpslib.ftbquests.editor.QuestDescriptionMenuRegistry;
import org.hp.hpslib.ftbquests.editor.VanillaQuestDescriptionComponents;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.regex.Pattern;

// 仅向 HPSlib 统一「+ 插入组件」菜单追加 Quest Enhance 专属扩展组件（Base64 物品图标、视频、GIF、玩家持久化数据、表格）；
// 原版 FTB Quests / Minecraft 自带组件由 HPSlib 内置提供。
public final class DescriptionComponentMenu {
    private static final Pattern NO_BRACES = Pattern.compile("[^{}]*");

    private DescriptionComponentMenu() {
    }

    // 注册本模组专属组件到 HPSlib 统一工具栏菜单。
    public static void clientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            QuestDescriptionMenuRegistry.registerGroupProvider(
                    QuestDescriptionMenuRegistry.StandardGroup.MEDIA,
                    "quest_enhance:media",
                    100,
                    DescriptionComponentMenu::collectMediaItems
            );
            QuestDescriptionMenuRegistry.registerGroupProvider(
                    QuestDescriptionMenuRegistry.StandardGroup.TEXT,
                    "quest_enhance:text",
                    100,
                    DescriptionComponentMenu::collectTextItems
            );
        });
    }

    // 媒体分组仅追加本模组专属的 Base64 物品图标、视频与 GIF 入口。
    private static void collectMediaItems(Panel parent, QuestDescriptionEditorAccess editor, List<ContextMenuItem> media) {
        media.add(new ContextMenuItem(
                Component.translatable("quest_enhance.description_component.item_icon"),
                Icons.DIAMOND,
                button -> selectItemIcon(parent, editor)
        ));
        if (VideoSupport.isAvailable()) {
            media.add(new ContextMenuItem(
                    Component.translatable("quest_enhance.video.description.add"),
                    Icons.CAMERA,
                    button -> openVideoSelector(parent, editor)
            ));
        }
        media.add(new ContextMenuItem(
                Component.translatable("quest_enhance.gif.description.add"),
                Icons.CAMERA,
                button -> openGifSelector(parent, editor)
        ));
    }

    // 文字分组仅追加本模组专属的玩家持久化数据与表格入口。
    private static void collectTextItems(Panel parent, QuestDescriptionEditorAccess editor, List<ContextMenuItem> text) {
        text.add(new ContextMenuItem(
                Component.translatable("quest_enhance.description_component.persistent_data"),
                Icons.INFO,
                button -> openPersistentDataConfig(
                        parent,
                        "example.key",
                        false,
                        markup -> editor.hpslib$insertAtEndOfLine("\n" + markup)
                )
        ));
        text.add(new ContextMenuItem(
                Component.translatable("quest_enhance.description_component.table"),
                Icons.INV_IO,
                button -> QuestDescriptionTable.openConfig(
                        parent,
                        QuestDescriptionTable.defaultTable(),
                        markup -> editor.hpslib$insertAtEndOfLine("\n" + markup)
                )
        ));
    }

    // 优先识别本模组专属组件（表格、玩家持久化数据），其余原版 JSON 组件统一委托 HPSlib 编辑。
    public static boolean edit(Panel parent, String raw_text, Consumer<String> save) {
        Optional<QuestDescriptionTable.TableData> table = QuestDescriptionTable.decodeMarkup(raw_text);
        if (table.isPresent()) {
            QuestDescriptionTable.openConfig(parent, table.get(), save);
            return true;
        }

        Component component;
        try {
            JsonElement element = JsonParser.parseString(raw_text);
            if (!element.isJsonObject()) {
                return false;
            }
            component = ComponentSerialization.CODEC.parse(
                    FTBQuestsClient.holderLookup().createSerializationContext(JsonOps.INSTANCE),
                    element
            ).result().orElse(null);
        } catch (RuntimeException exception) {
            return false;
        }

        if (component != null && component.getSiblings().isEmpty()) {
            Optional<PlayerPersistentDataDescription.Placeholder> persistent_data =
                    PlayerPersistentDataDescription.get(component);
            if (persistent_data.isPresent()) {
                PlayerPersistentDataDescription.Placeholder placeholder = persistent_data.get();
                openPersistentDataConfig(parent, placeholder.key(), placeholder.i18n(), save);
                return true;
            }
        }

        return VanillaQuestDescriptionComponents.edit(parent, raw_text, save);
    }

    // 委托 HPSlib 编辑已有网络图片。
    public static void editRemoteImage(
            Panel parent,
            ImageComponent component,
            String hover_text,
            Consumer<String> save
    ) {
        VanillaQuestDescriptionComponents.editRemoteImage(parent, component, hover_text, save);
    }

    // 编辑已有物品图片时保留物品图标类型和当前布局参数。
    public static void editItemIcon(
            Panel parent,
            ImageComponent component,
            String hover_text,
            Consumer<String> save
    ) {
        ItemStack stack = component.getImage() instanceof ItemIcon item_icon ? item_icon.getStack().create() : ItemStack.EMPTY;
        openItemIconConfig(
                parent,
                stack,
                component.imageStr(),
                component.getWidth(),
                component.getHeight(),
                component.getAlign(),
                component.isFit(),
                hover_text,
                save
        );
    }

    private static void selectItemIcon(Panel parent, QuestDescriptionEditorAccess editor) {
        EditableItemStack item_config = new EditableItemStack(1L);
        new SelectItemStackScreen(item_config, accepted -> {
            if (accepted && !item_config.getValue().isEmpty()) {
                ItemStack selected_stack = item_config.getValue();
                openItemIconConfig(
                        parent,
                        selected_stack.copy(),
                        null,
                        18,
                        18,
                        ImageAlign.CENTER,
                        false,
                        selected_stack.getHoverName().getString(),
                        markup -> editor.hpslib$insertAtEndOfLine("\n" + markup)
                );
            } else {
                parent.run();
            }
        }).openGui();
    }

    private static void openItemIconConfig(
            Panel parent,
            ItemStack icon_stack,
            String fallback_item_icon,
            int initial_width,
            int initial_height,
            ImageAlign initial_align,
            boolean initial_fit,
            String initial_hover_text,
            Consumer<String> save
    ) {
        int[] width = {initial_width};
        int[] height = {initial_height};
        ImageAlign[] align = {initial_align};
        boolean[] fit = {initial_fit};
        String[] hover_text = {initial_hover_text};

        EditableConfigGroup group = new EditableConfigGroup("quest_enhance", accepted -> {
            if (accepted) {
                String safe_hover = hover_text[0] == null ? "" : hover_text[0].replace("{", "").replace("}", "");
                String markup;
                if (icon_stack != null && !icon_stack.isEmpty()) {
                    markup = QuestDescriptionComponents.itemIcon(
                            icon_stack,
                            width[0],
                            height[0],
                            align[0].name().toLowerCase(Locale.ROOT),
                            fit[0],
                            safe_hover
                    );
                } else {
                    markup = imageMarkup(
                            fallback_item_icon == null ? "" : fallback_item_icon,
                            width[0],
                            height[0],
                            align[0],
                            fit[0],
                            safe_hover
                    );
                }
                save.accept(markup);
            }
            parent.run();
        }) {
            @Override
            public Component getName() {
                return Component.translatable("quest_enhance.description_component.item_icon");
            }
        };
        addImageFields(group, width, height, align, fit, hover_text);
        new EditConfigScreen(group).openGui();
    }

    private static void addImageFields(
            EditableConfigGroup group,
            int[] width,
            int[] height,
            ImageAlign[] align,
            boolean[] fit,
            String[] hover_text
    ) {
        group.addInt("width", width[0], value -> width[0] = value, width[0], 1, 1000)
                .setNameKey("quest_enhance.description_component.width");
        group.addInt("height", height[0], value -> height[0] = value, height[0], 1, 1000)
                .setNameKey("quest_enhance.description_component.height");
        group.addEnum("align", align[0], value -> align[0] = value, ImageAlign.NAME_MAP, ImageAlign.CENTER)
                .setNameKey("quest_enhance.description_component.align");
        group.addBool("fit", fit[0], value -> fit[0] = value, fit[0])
                .setNameKey("quest_enhance.description_component.fit");
        group.addString("hover", hover_text[0], value -> hover_text[0] = value, "", NO_BRACES)
                .setNameKey("quest_enhance.description_component.hover_optional");
    }

    private static String imageMarkup(
            String icon,
            int width,
            int height,
            ImageAlign align,
            boolean fit,
            String hover_text
    ) {
        StringBuilder markup = new StringBuilder("{image:")
                .append(icon.replace(" ", "%20"))
                .append(" width:").append(width)
                .append(" height:").append(height)
                .append(" align:").append(align.getName());
        if (fit) {
            markup.append(" fit:true");
        }
        if (!hover_text.isBlank()) {
            markup.append(" text:").append(hover_text.replace(" ", "%20"));
        }
        return markup.append('}').toString();
    }

    private static void openPersistentDataConfig(
            Panel parent,
            String initial_key,
            boolean initial_i18n,
            Consumer<String> save
    ) {
        String[] key = {initial_key};
        boolean[] i18n = {initial_i18n};
        EditableConfigGroup group = new EditableConfigGroup("quest_enhance", accepted -> {
            if (accepted && PlayerPersistentDataDescription.isValidKey(key[0])) {
                save.accept(QuestDescriptionComponents.playerPersistentData(key[0], i18n[0]));
            }
            parent.run();
        }) {
            @Override
            public Component getName() {
                return Component.translatable("quest_enhance.description_component.persistent_data");
            }
        };
        group.addString("key", key[0], value -> key[0] = value, key[0], PlayerPersistentDataDescription.DATA_KEY)
                .setNameKey("quest_enhance.description_component.persistent_data.key");
        group.addBool("i18n", i18n[0], value -> i18n[0] = value, false)
                .setNameKey("quest_enhance.description_component.persistent_data.i18n");
        new EditConfigScreen(group).setAutoclose(true).openGui();
    }

    private static void openVideoSelector(Panel parent, QuestDescriptionEditorAccess editor) {
        VideoSelectionScreen.open(parent, "", false, video_path -> {
            if (!video_path.isBlank()) {
                DescriptionVideoConfigScreen.open(parent, editor, video_path);
            }
        });
    }

    private static void openGifSelector(Panel parent, QuestDescriptionEditorAccess editor) {
        GifSelectionScreen.open(parent, null, resource_location ->
                editor.hpslib$insertAtEndOfLine("\n" + QuestDescriptionGif.createMarkup(resource_location))
        );
    }
}
