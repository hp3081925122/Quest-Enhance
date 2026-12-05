package com.quest_enhance.client.description;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.quest_enhance.client.integration.PonderIntegration;
import com.quest_enhance.client.media.GifSelectionScreen;
import com.quest_enhance.client.media.VideoSelectionScreen;
import com.quest_enhance.client.media.VideoSupport;
import com.quest_enhance.common.description.PlayerPersistentDataDescription;
import com.quest_enhance.common.description.QuestDescriptionComponents;
import dev.ftb.mods.ftblibrary.config.ConfigGroup;
import dev.ftb.mods.ftblibrary.config.ItemStackConfig;
import dev.ftb.mods.ftblibrary.config.NameMap;
import dev.ftb.mods.ftblibrary.config.ui.EditConfigScreen;
import dev.ftb.mods.ftblibrary.config.ui.SelectItemStackScreen;
import dev.ftb.mods.ftblibrary.icon.Icons;
import dev.ftb.mods.ftblibrary.icon.ItemIcon;
import dev.ftb.mods.ftblibrary.ui.ContextMenuItem;
import dev.ftb.mods.ftblibrary.ui.Panel;
import dev.ftb.mods.ftblibrary.util.client.ImageComponent;
import dev.ftb.mods.ftblibrary.util.client.ImageComponent.ImageAlign;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.hp.hpslib.ftbquests.editor.QuestDescriptionEditorAccess;
import org.hp.hpslib.ftbquests.editor.QuestDescriptionMenuRegistry;
import org.hp.hpslib.ftbquests.editor.VanillaQuestDescriptionComponents;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.regex.Pattern;

// 仅向 HPSlib 统一「+ 插入组件」菜单追加 Quest Enhance 专属扩展组件（思索、Base64 物品图标、视频、GIF、玩家持久化数据、表格）；
// 原版 FTB Quests / Minecraft 自带组件由 HPSlib 内置提供。
public final class DescriptionComponentMenu {
    private static final Pattern NON_EMPTY = Pattern.compile(".+");
    private static final Pattern NO_BRACES = Pattern.compile("[^{}]*");
    private static final Pattern TECHNICAL_KEY = Pattern.compile("[^\\s{}]+");

    private DescriptionComponentMenu() {
    }

    // 注册本模组专属组件到 HPSlib 统一工具栏菜单。
    public static void clientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            QuestDescriptionMenuRegistry.registerGroupProvider(
                    QuestDescriptionMenuRegistry.StandardGroup.NAVIGATION,
                    "quest_enhance:navigation",
                    100,
                    DescriptionComponentMenu::collectNavigationItems
            );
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

    // 导航分组仅追加本模组专属的点击思索入口。
    private static void collectNavigationItems(Panel parent, QuestDescriptionEditorAccess editor, List<ContextMenuItem> navigation) {
        navigation.add(new ContextMenuItem(
                Component.translatable("quest_enhance.description_component.ponder"),
                Icons.BOOK,
                button -> openPonderConfig(parent, editor)
        ));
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

    // 优先识别本模组专属组件（表格、玩家持久化数据、思索），其余原版 JSON 组件统一委托 HPSlib 编辑。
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
            component = Component.Serializer.fromJson(raw_text);
        } catch (RuntimeException exception) {
            return false;
        }

        if (component != null && component.getSiblings().isEmpty()) {
            Optional<PlayerPersistentDataDescription.Placeholder> persistent_data = PlayerPersistentDataDescription.get(component);
            if (persistent_data.isPresent()) {
                openPersistentDataConfig(
                        parent,
                        persistent_data.get().key(),
                        persistent_data.get().i18n(),
                        save
                );
                return true;
            }
            ClickEvent click_event = component.getStyle().getClickEvent();
            if (click_event != null
                    && click_event.getAction() == ClickEvent.Action.CHANGE_PAGE
                    && click_event.getValue().startsWith(QuestDescriptionComponents.PONDER_CLICK_PREFIX)) {
                ResourceLocation item = ResourceLocation.tryParse(
                        click_event.getValue().substring(QuestDescriptionComponents.PONDER_CLICK_PREFIX.length())
                );
                if (item != null) {
                    openPonderConfig(
                            parent,
                            component.getString(),
                            item.toString(),
                            edited -> save.accept(Component.Serializer.toJson(edited))
                    );
                    return true;
                }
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
        ItemStack stack = component.image instanceof ItemIcon item_icon ? item_icon.getStack().copy() : ItemStack.EMPTY;
        openItemIconConfig(
                parent,
                stack,
                component.image.toString(),
                component.width,
                component.height,
                component.align,
                component.fit,
                hover_text,
                save
        );
    }

    // 编辑描述 GIF 时保留动态标记，并允许改选资源和调整图片布局。
    public static void editGif(Panel parent, String raw_text, Consumer<String> save) {
        QuestDescriptionGif.getData(raw_text).ifPresent(data -> GifSelectionScreen.open(
                parent,
                data.resource_location(),
                resource_location -> openGifConfig(
                        parent,
                        new QuestDescriptionGif.GifData(
                                resource_location,
                                data.width(),
                                data.height(),
                                data.align(),
                                data.fit(),
                                data.hover_text()
                        ),
                        save
                )
        ));
    }

    private static void openPonderConfig(Panel parent, QuestDescriptionEditorAccess editor) {
        String selected_text = editor.hpslib$getSelectedText();
        String display_text = selected_text.isBlank()
                ? Component.translatable("quest_enhance.description_component.default.ponder").getString()
                : selected_text;
        openPonderConfig(parent, display_text, "minecraft:crafting_table", editor::hpslib$insertComponent);
    }

    private static void openPonderConfig(
            Panel parent,
            String initial_display_text,
            String initial_item_id,
            Consumer<Component> save
    ) {
        String[] display_text = {initial_display_text};
        String[] item_id = {initial_item_id};

        ConfigGroup group = new ConfigGroup("quest_enhance", accepted -> {
            if (accepted) {
                Component component = Component.literal(display_text[0]).withStyle(Style.EMPTY
                        .withColor(ChatFormatting.AQUA)
                        .withUnderlined(true)
                        .withClickEvent(new ClickEvent(
                                ClickEvent.Action.CHANGE_PAGE,
                                QuestDescriptionComponents.PONDER_CLICK_PREFIX + item_id[0]
                        )));
                save.accept(component);
            }
            parent.run();
        }) {
            @Override
            public Component getName() {
                return Component.translatable("quest_enhance.description_component.ponder");
            }
        };

        group.addString("text", display_text[0], value -> display_text[0] = value, display_text[0], NON_EMPTY)
                .setNameKey("quest_enhance.description_component.display_text");

        // 只列出 The Ponderer 当前场景索引中实际存在的物品，旧配置仍保留以便修正。
        List<ResourceLocation> available_items = PonderIntegration.getAvailableItems();
        List<ResourceLocation> selectable_items = new ArrayList<>(available_items);
        ResourceLocation selected_item = ResourceLocation.tryParse(item_id[0]);
        if (selected_item != null && !selectable_items.contains(selected_item)) {
            selectable_items.add(0, selected_item);
        }
        if (selectable_items.isEmpty()) {
            group.addString("item_id", item_id[0], value -> item_id[0] = value, item_id[0], TECHNICAL_KEY)
                    .setNameKey("quest_enhance.description_component.ponder.item_id");
        } else {
            if (selected_item == null) {
                selected_item = selectable_items.get(0);
                item_id[0] = selected_item.toString();
            }
            ResourceLocation default_item = selected_item;
            NameMap<ResourceLocation> ponder_items = NameMap.of(default_item, selectable_items)
                    .id(ResourceLocation::toString)
                    .name(value -> {
                        if (!available_items.contains(value)) {
                            return Component.translatable("quest_enhance.description_component.ponder.unavailable")
                                    .append(": ")
                                    .append(Component.literal(value.toString()));
                        }
                        return new ItemStack(BuiltInRegistries.ITEM.get(value)).getHoverName()
                                .copy()
                                .append(Component.literal(" (" + value + ")").withStyle(ChatFormatting.DARK_GRAY));
                    })
                    .icon(value -> ItemIcon.getItemIcon(BuiltInRegistries.ITEM.get(value)))
                    .create();
            group.addEnum("item_id", selected_item, value -> item_id[0] = value.toString(), ponder_items, default_item)
                    .setNameKey("quest_enhance.description_component.ponder.item_id");
        }

        new EditConfigScreen(group) {
            @Override
            public Component getTitle() {
                return group.getName();
            }
        }.setAutoclose(true).openGui();
    }

    private static void selectItemIcon(Panel parent, QuestDescriptionEditorAccess editor) {
        ItemStackConfig item_config = new ItemStackConfig(1L);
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

        ConfigGroup group = new ConfigGroup("quest_enhance", accepted -> {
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
                    markup = QuestDescriptionComponents.image(
                            fallback_item_icon == null ? "" : fallback_item_icon,
                            width[0],
                            height[0],
                            align[0].name(),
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
            ConfigGroup group,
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

    private static void openPersistentDataConfig(
            Panel parent,
            String initial_key,
            boolean initial_i18n,
            Consumer<String> save
    ) {
        String[] key = {initial_key};
        boolean[] i18n = {initial_i18n};
        ConfigGroup group = new ConfigGroup("quest_enhance", accepted -> {
            if (accepted) {
                save.accept(PlayerPersistentDataDescription.create(key[0], i18n[0]));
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
        group.addBool("i18n", i18n[0], value -> i18n[0] = value, i18n[0])
                .setNameKey("quest_enhance.description_component.persistent_data.i18n");
        new EditConfigScreen(group).openGui();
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

    private static void openGifConfig(
            Panel parent,
            QuestDescriptionGif.GifData initial_data,
            Consumer<String> save
    ) {
        int[] width = {initial_data.width()};
        int[] height = {initial_data.height()};
        ImageAlign[] align = {initial_data.align()};
        boolean[] fit = {initial_data.fit()};
        String[] hover_text = {initial_data.hover_text()};
        ConfigGroup group = new ConfigGroup("quest_enhance", accepted -> {
            if (accepted) {
                save.accept(QuestDescriptionGif.createMarkup(new QuestDescriptionGif.GifData(
                        initial_data.resource_location(),
                        width[0],
                        height[0],
                        align[0],
                        fit[0],
                        hover_text[0]
                )));
            }
            parent.run();
        }) {
            @Override
            public Component getName() {
                return Component.translatable("quest_enhance.gif.description.add");
            }
        };
        addImageFields(group, width, height, align, fit, hover_text);
        new EditConfigScreen(group).openGui();
    }
}
