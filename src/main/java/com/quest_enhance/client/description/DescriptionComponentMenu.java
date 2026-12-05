package com.quest_enhance.client.description;

import com.quest_enhance.client.canvas.ChapterCanvasText;
import com.quest_enhance.client.integration.PonderIntegration;
import com.quest_enhance.client.media.GifSelectionScreen;
import com.quest_enhance.client.media.VideoSelectionScreen;
import com.quest_enhance.client.media.VideoSupport;
import com.quest_enhance.common.description.QuestDescriptionComponents;
import com.quest_enhance.common.description.PlayerPersistentDataDescription;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.ftb.mods.ftblibrary.config.ConfigGroup;
import dev.ftb.mods.ftblibrary.config.ItemStackConfig;
import dev.ftb.mods.ftblibrary.config.NameMap;
import dev.ftb.mods.ftblibrary.config.ui.EditConfigScreen;
import dev.ftb.mods.ftblibrary.config.ui.SelectItemStackScreen;
import dev.ftb.mods.ftblibrary.icon.Icon;
import dev.ftb.mods.ftblibrary.icon.Icons;
import dev.ftb.mods.ftblibrary.icon.ItemIcon;
import dev.ftb.mods.ftblibrary.ui.ContextMenuItem;
import dev.ftb.mods.ftblibrary.ui.Panel;
import dev.ftb.mods.ftblibrary.util.client.ClientUtils;
import dev.ftb.mods.ftblibrary.util.client.ImageComponent;
import dev.ftb.mods.ftblibrary.util.client.ImageComponent.ImageAlign;
import dev.ftb.mods.ftbquests.client.ClientQuestFile;
import dev.ftb.mods.ftbquests.client.gui.SelectQuestObjectScreen;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.quest.QuestObjectBase;
import dev.ftb.mods.ftbquests.quest.QuestObjectType;
import dev.ftb.mods.ftbquests.util.ConfigQuestObject;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.KeybindContents;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.hp.hpslib.ftbquests.editor.QuestDescriptionEditorAccess;
import org.hp.hpslib.ftbquests.editor.QuestDescriptionMenuRegistry;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.regex.Pattern;

public final class DescriptionComponentMenu {
    private static final Pattern NON_EMPTY = Pattern.compile(".+");
    private static final Pattern NO_BRACES = Pattern.compile("[^{}]*");
    private static final Pattern WEB_URL = Pattern.compile("https?://[^\\s{}]+");
    private static final Pattern COMMAND = Pattern.compile("/.+");
    private static final Pattern TECHNICAL_KEY = Pattern.compile("[^\\s{}]+");

    private DescriptionComponentMenu() {
    }

    // 将本模组的描述组件分类注册到 HPSlib 统一工具栏「+ 插入组件」菜单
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

    // 收集导航与交互分组组件
    private static void collectNavigationItems(Panel parent, QuestDescriptionEditorAccess editor, List<ContextMenuItem> navigation) {
        navigation.addAll(List.of(
                new ContextMenuItem(
                        Component.translatable("quest_enhance.description_component.web_link"),
                        Icons.GLOBE,
                        button -> openTextComponentConfig(parent, editor, TextAction.WEB_LINK)
                ),
                new ContextMenuItem(
                        Component.translatable("quest_enhance.description_component.quest_page"),
                        Icons.BOOK,
                        button -> selectQuestPage(editor)
                ),
                new ContextMenuItem(
                        Component.translatable("quest_enhance.description_component.ponder"),
                        Icons.BOOK,
                        button -> openTextComponentConfig(parent, editor, TextAction.PONDER)
                ),
                new ContextMenuItem(
                        Component.translatable("quest_enhance.description_component.copy"),
                        Icons.NOTES,
                        button -> openTextComponentConfig(parent, editor, TextAction.COPY)
                ),
                new ContextMenuItem(
                        Component.translatable("quest_enhance.description_component.command"),
                        Icons.CONTROLLER,
                        button -> openTextComponentConfig(parent, editor, TextAction.COMMAND)
                ).setYesNoText(Component.translatable("quest_enhance.description_component.command.warning"))
        ));
    }

    // 收集媒体与物品分组组件
    private static void collectMediaItems(Panel parent, QuestDescriptionEditorAccess editor, List<ContextMenuItem> media) {
        media.addAll(List.of(
                new ContextMenuItem(
                        Component.translatable("quest_enhance.description_component.remote_image"),
                        Icons.GLOBE,
                        button -> openRemoteImageConfig(parent, editor)
                ),
                new ContextMenuItem(
                        Component.translatable("quest_enhance.description_component.item_icon"),
                        Icons.DIAMOND,
                        button -> selectItem(parent, editor, false)
                ),
                new ContextMenuItem(
                        Component.translatable("quest_enhance.description_component.item_hover"),
                        Icons.INFO,
                        button -> selectItem(parent, editor, true)
                )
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

    // 收集文字组件分组条目
    private static void collectTextItems(Panel parent, QuestDescriptionEditorAccess editor, List<ContextMenuItem> text) {
        text.addAll(List.of(
                new ContextMenuItem(
                        Component.translatable("quest_enhance.description_component.hover_text"),
                        Icons.CHAT,
                        button -> openTextComponentConfig(parent, editor, TextAction.HOVER_TEXT)
                ),
                new ContextMenuItem(
                        Component.translatable("quest_enhance.description_component.font"),
                        Icons.FEATHER,
                        button -> openTextComponentConfig(parent, editor, TextAction.FONT)
                ),
                new ContextMenuItem(
                        Component.translatable("quest_enhance.description_component.translation"),
                        Icons.MAP,
                        button -> openTextComponentConfig(parent, editor, TextAction.TRANSLATION)
                ),
                new ContextMenuItem(
                        Component.translatable("quest_enhance.description_component.keybind"),
                        Icons.CONTROLLER,
                        button -> KeybindSelectionScreen.open(parent, null, keybind -> {
                            if (keybind != null) {
                                editor.hpslib$insertComponent(
                                        Component.translatableWithFallback(keybind, keybind)
                                                .append(Component.literal(": "))
                                                .append(Component.keybind(keybind))
                                );
                            }
                        })
                ),
                new ContextMenuItem(
                        Component.translatable("quest_enhance.description_component.persistent_data"),
                        Icons.INFO,
                        button -> openPersistentDataConfig(
                                parent,
                                "example.key",
                                false,
                                markup -> editor.hpslib$insertAtEndOfLine("\n" + markup)
                        )
                ),
                new ContextMenuItem(
                        Component.translatable("quest_enhance.description_component.table"),
                        Icons.INV_IO,
                        button -> QuestDescriptionTable.openConfig(
                                parent,
                                QuestDescriptionTable.defaultTable(),
                                markup -> editor.hpslib$insertAtEndOfLine("\n" + markup)
                        )
                )
        ));
    }

    // 识别独立的快捷 JSON 组件，并用与插入时相同的配置页编辑原值
    public static boolean edit(Panel parent, String raw_text, Consumer<String> save) {
        Optional<QuestDescriptionTable.TableData> table = QuestDescriptionTable.decodeMarkup(raw_text);
        if (table.isPresent()) {
            QuestDescriptionTable.openConfig(parent, table.get(), save);
            return true;
        }

        JsonObject json;
        Component component;
        try {
            JsonElement element = JsonParser.parseString(raw_text);
            if (!element.isJsonObject()) {
                return false;
            }
            json = element.getAsJsonObject();
            component = Component.Serializer.fromJson(raw_text);
        } catch (RuntimeException exception) {
            return false;
        }

        // 保存时使用 1.20.1 原版序列化器生成合法组件 JSON
        Consumer<Component> component_save = edited -> save.accept(Component.Serializer.toJson(edited));
        if (component == null) {
            return false;
        }

        if (component.getContents() instanceof TranslatableContents translatable_contents
                && component.getSiblings().size() == 2
                && ": ".equals(component.getSiblings().get(0).getString())
                && component.getSiblings().get(1).getContents() instanceof KeybindContents keybind_contents
                && translatable_contents.getKey().equals(keybind_contents.getName())) {
            KeybindSelectionScreen.openSingle(parent, keybind_contents.getName(), selected_keybind -> {
                if (selected_keybind != null) {
                    component_save.accept(
                            Component.translatableWithFallback(selected_keybind, selected_keybind)
                                    .append(Component.literal(": "))
                                    .append(Component.keybind(selected_keybind))
                    );
                }
            });
            return true;
        }

        // 多组件 JSON 可能包含多个独立样式，继续交给 FTB 原编辑器
        if (!component.getSiblings().isEmpty()) {
            return false;
        }

        Style style = component.getStyle();
        ClickEvent click_event = style.getClickEvent();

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

        // 点击事件组件可直接还原动作值和显示文字
        if (click_event != null) {
            if (click_event.getAction() == ClickEvent.Action.CHANGE_PAGE
                    && click_event.getValue().startsWith(QuestDescriptionComponents.PONDER_CLICK_PREFIX)) {
                ResourceLocation item = ResourceLocation.tryParse(
                        click_event.getValue().substring(QuestDescriptionComponents.PONDER_CLICK_PREFIX.length())
                );
                if (item == null) {
                    return false;
                }
                openTextComponentConfig(
                        parent,
                        TextAction.PONDER,
                        component.getString(),
                        item.toString(),
                        ChapterCanvasText.DEFAULT_FONT,
                        component_save
                );
                return true;
            }
            TextAction action = switch (click_event.getAction()) {
                case OPEN_URL -> TextAction.WEB_LINK;
                case COPY_TO_CLIPBOARD -> TextAction.COPY;
                case RUN_COMMAND -> TextAction.COMMAND;
                default -> null;
            };
            // 指定页跳转只接管带合法页码的任务链接，普通 FTB 任务链接保持原行为
            if (click_event.getAction() == ClickEvent.Action.CHANGE_PAGE) {
                String[] fields = click_event.getValue().split("/", 2);
                if (fields.length == 2) {
                    try {
                        int page = Integer.parseInt(fields[1]);
                        Quest quest = QuestObjectBase.parseHexId(fields[0])
                                .map(ClientQuestFile.INSTANCE::getQuest)
                                .orElse(null);
                        if (quest != null && page >= 1) {
                            openQuestPageConfig(quest, component.getString(), page, component_save);
                            return true;
                        }
                    } catch (NumberFormatException exception) {
                        return false;
                    }
                }
                return false;
            }
            if (action == null) {
                return false;
            }
            openTextComponentConfig(
                    parent,
                    action,
                    component.getString(),
                    click_event.getValue(),
                    ChapterCanvasText.DEFAULT_FONT,
                    component_save
            );
            return true;
        }

        // 悬停事件分别恢复文字内容或完整物品堆栈
        HoverEvent hover_event = style.getHoverEvent();
        if (hover_event != null) {
            Component hover_text = hover_event.getValue(HoverEvent.Action.SHOW_TEXT);
            if (hover_text != null) {
                openTextComponentConfig(
                        parent,
                        TextAction.HOVER_TEXT,
                        component.getString(),
                        hover_text.getString(),
                        ChapterCanvasText.DEFAULT_FONT,
                        component_save
                );
                return true;
            }

            HoverEvent.ItemStackInfo item_info = hover_event.getValue(HoverEvent.Action.SHOW_ITEM);
            if (item_info != null) {
                openItemHoverConfig(parent, item_info.getItemStack(), component.getString(), component_save);
                return true;
            }
            return false;
        }

        // 内容类型组件从真实 contents 中恢复技术键和回退文字
        if (component.getContents() instanceof TranslatableContents contents) {
            openTextComponentConfig(
                    parent,
                    TextAction.TRANSLATION,
                    contents.getFallback() == null ? component.getString() : contents.getFallback(),
                    contents.getKey(),
                    ChapterCanvasText.DEFAULT_FONT,
                    component_save
            );
            return true;
        }
        if (component.getContents() instanceof KeybindContents contents) {
            KeybindSelectionScreen.openSingle(parent, contents.getName(), keybind -> {
                if (keybind != null) {
                    component_save.accept(
                            Component.translatableWithFallback(keybind, keybind)
                                    .append(Component.literal(": "))
                                    .append(Component.keybind(keybind))
                    );
                }
            });
            return true;
        }

        // 自定义字体只接管序列化结果中明确存在 font 字段的组件
        if (json.has("font")) {
            openTextComponentConfig(
                    parent,
                    TextAction.FONT,
                    component.getString(),
                    "",
                    style.getFont(),
                    component_save
            );
            return true;
        }
        return false;
    }

    // 根据所选类型配置显示文字和动作值，再序列化为原版文字组件
    private static void openTextComponentConfig(
            Panel parent,
            QuestDescriptionEditorAccess editor,
            TextAction action
    ) {
        String selected_text = editor.hpslib$getSelectedText();
        String display_text = selected_text.isBlank()
                ? Component.translatable(action.default_text_key).getString()
                : selected_text;
        String action_value = switch (action) {
            case HOVER_TEXT -> Component.translatable(
                    "quest_enhance.description_component.default.hover_content"
            ).getString();
            case COPY -> Component.translatable(
                    "quest_enhance.description_component.default.copy_value"
            ).getString();
            default -> action.default_value;
        };
        openTextComponentConfig(
                parent,
                action,
                display_text,
                action_value,
                ChapterCanvasText.DEFAULT_FONT,
                editor::hpslib$insertComponent
        );
    }

    // 统一承载新建和编辑组件，保证两条入口使用相同字段与生成逻辑
    private static void openTextComponentConfig(
            Panel parent,
            TextAction action,
            String initial_display_text,
            String initial_action_value,
            ResourceLocation initial_font,
            Consumer<Component> save
    ) {
        String[] display_text = {initial_display_text};
        String[] action_value = {initial_action_value};
        ResourceLocation[] font = {initial_font};

        // 确认后根据动作类型构造带样式、悬停或点击事件的组件
        ConfigGroup group = new ConfigGroup("quest_enhance", accepted -> {
            if (accepted) {
                Component component = switch (action) {
                    case WEB_LINK -> Component.literal(display_text[0]).withStyle(Style.EMPTY
                            .withColor(ChatFormatting.AQUA)
                            .withUnderlined(true)
                            .withClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, action_value[0])));
                    case HOVER_TEXT -> Component.literal(display_text[0]).withStyle(Style.EMPTY
                            .withHoverEvent(new HoverEvent(
                                    HoverEvent.Action.SHOW_TEXT,
                                    Component.literal(action_value[0])
                            )));
                    case COPY -> Component.literal(display_text[0]).withStyle(Style.EMPTY
                            .withColor(ChatFormatting.AQUA)
                            .withUnderlined(true)
                            .withClickEvent(new ClickEvent(
                                    ClickEvent.Action.COPY_TO_CLIPBOARD,
                                    action_value[0]
                            )));
                    case FONT -> Component.literal(display_text[0]).withStyle(style -> style.withFont(font[0]));
                    case TRANSLATION -> Component.translatableWithFallback(action_value[0], display_text[0]);
                    case COMMAND -> Component.literal(display_text[0]).withStyle(Style.EMPTY
                            .withColor(ChatFormatting.GOLD)
                            .withUnderlined(true)
                            .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, action_value[0])));
                    case PONDER -> Component.literal(display_text[0]).withStyle(Style.EMPTY
                            .withColor(ChatFormatting.AQUA)
                            .withUnderlined(true)
                            .withClickEvent(new ClickEvent(
                                    ClickEvent.Action.CHANGE_PAGE,
                                    QuestDescriptionComponents.PONDER_CLICK_PREFIX + action_value[0]
                            )));
                };
                save.accept(component);
            }
        }) {
            @Override
            public Component getName() {
                return Component.translatable(action.title_key);
            }
        };

        // 按组件类型只显示真正需要的配置字段
        group.addString("text", display_text[0], value -> display_text[0] = value, display_text[0], NON_EMPTY)
                .setNameKey("quest_enhance.description_component.display_text");
        switch (action) {
            case WEB_LINK -> group.addString(
                    "url",
                    action_value[0],
                    value -> action_value[0] = value,
                    action_value[0],
                    WEB_URL
            ).setNameKey("quest_enhance.description_component.url");
            case HOVER_TEXT -> group.addString(
                    "hover",
                    action_value[0],
                    value -> action_value[0] = value,
                    action_value[0],
                    NON_EMPTY
            ).setNameKey("quest_enhance.description_component.hover");
            case COPY -> group.addString(
                    "copy",
                    action_value[0],
                    value -> action_value[0] = value,
                    action_value[0],
                    NON_EMPTY
            ).setNameKey("quest_enhance.description_component.copy_value");
            case FONT -> {
                List<ResourceLocation> fonts = new ArrayList<>(ChapterCanvasText.getAvailableFonts());
                if (!fonts.contains(font[0])) {
                    fonts.add(font[0]);
                }
                NameMap<ResourceLocation> font_map = NameMap.of(font[0], fonts)
                        .name(value -> Component.literal(value.toString()))
                        .create();
                group.addEnum(
                        "font",
                        font[0],
                        value -> font[0] = value,
                        font_map,
                        font[0]
                ).setNameKey("quest_enhance.description_component.font");
            }
            case TRANSLATION -> group.addString(
                    "translation",
                    action_value[0],
                    value -> action_value[0] = value,
                    action_value[0],
                    TECHNICAL_KEY
            ).setNameKey("quest_enhance.description_component.translation_key");
            case COMMAND -> group.addString(
                    "command",
                    action_value[0],
                    value -> action_value[0] = value,
                    action_value[0],
                    COMMAND
            ).setNameKey("quest_enhance.description_component.command_value");
            case PONDER -> {
                // 只列出 The Ponderer 当前场景索引中实际存在的物品，旧配置仍保留以便修正。
                List<ResourceLocation> available_items = PonderIntegration.getAvailableItems();
                List<ResourceLocation> selectable_items = new ArrayList<>(available_items);
                ResourceLocation selected_item = ResourceLocation.tryParse(action_value[0]);
                if (selected_item != null && !selectable_items.contains(selected_item)) {
                    selectable_items.add(0, selected_item);
                }
                if (selectable_items.isEmpty()) {
                    group.addString(
                            "item_id",
                            action_value[0],
                            value -> action_value[0] = value,
                            action_value[0],
                            TECHNICAL_KEY
                    ).setNameKey("quest_enhance.description_component.ponder.item_id");
                } else {
                    if (selected_item == null) {
                        selected_item = selectable_items.get(0);
                        action_value[0] = selected_item.toString();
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
                    group.addEnum(
                            "item_id",
                            selected_item,
                            value -> action_value[0] = value.toString(),
                            ponder_items,
                            default_item
                    ).setNameKey("quest_enhance.description_component.ponder.item_id");
                }
            }
        }

        // 使用 FTB 原生配置屏幕承载输入和确认行为
        new EditConfigScreen(group) {
            @Override
            public Component getTitle() {
                return group.getName();
            }
        }.setAutoclose(true).openGui();
    }

    // 先使用 FTB 原生任务选择器选择目标任务
    private static void selectQuestPage(QuestDescriptionEditorAccess editor) {
        ConfigQuestObject<Quest> quest_config = new ConfigQuestObject<>(QuestObjectType.QUEST);
        new SelectQuestObjectScreen<>(quest_config, accepted -> {
            Quest quest = quest_config.getValue();
            SelectQuestObjectScreen<?> selector = ClientUtils.getCurrentGuiAs(SelectQuestObjectScreen.class);
            if (selector != null) {
                selector.closeGui(true);
            }
            if (accepted && quest != null) {
                String selected_text = editor.hpslib$getSelectedText();
                openQuestPageConfig(
                        quest,
                        selected_text.isBlank() ? quest.getTitle().getString() : selected_text,
                        1,
                        editor::hpslib$insertComponent
                );
            }
        }).openGui();
    }

    // 配置目标任务页码和可点击显示文字
    private static void openQuestPageConfig(
            Quest quest,
            String initial_display_text,
            int initial_page,
            Consumer<Component> save
    ) {
        int page_count = Math.max(1, quest.buildDescriptionIndex().size());
        String[] display_text = {initial_display_text};
        int[] page = {Math.max(1, Math.min(initial_page, page_count))};

        // 确认后生成 FTB 已支持的任务 ID 与页码点击值
        ConfigGroup group = new ConfigGroup("quest_enhance", accepted -> {
            if (accepted) {
                Component component = Component.literal(display_text[0]).withStyle(Style.EMPTY
                        .withColor(ChatFormatting.AQUA)
                        .withUnderlined(true)
                        .withClickEvent(new ClickEvent(
                                ClickEvent.Action.CHANGE_PAGE,
                                quest.getCodeString() + "/" + page[0]
                        )));
                save.accept(component);
            }
        }) {
            @Override
            public Component getName() {
                return Component.translatable("quest_enhance.description_component.quest_page");
            }
        };

        // 页码上限取目标任务当前实际描述页数
        group.addString(
                "text",
                display_text[0],
                value -> display_text[0] = value,
                display_text[0],
                NON_EMPTY
        ).setNameKey("quest_enhance.description_component.display_text");
        group.addInt("page", page[0], value -> page[0] = value, page[0], 1, page_count)
                .setNameKey("quest_enhance.description_component.page");
        new EditConfigScreen(group).setAutoclose(true).openGui();
    }

    // 使用 FTB Library 原生物品列表选择展示图标或悬停物品
    private static void selectItem(
            Panel parent,
            QuestDescriptionEditorAccess editor,
            boolean hover
    ) {
        ItemStackConfig item_config = new ItemStackConfig(1L);
        new SelectItemStackScreen(item_config, accepted -> {
            if (accepted && !item_config.getValue().isEmpty()) {
                if (hover) {
                    openItemHoverConfig(parent, editor, item_config.getValue());
                } else {
                    openItemIconConfig(parent, editor, item_config.getValue());
                }
            } else {
                parent.run();
            }
        }).openGui();
    }

    // 配置物品图标尺寸、对齐方式和可选悬停文字
    private static void openItemIconConfig(
            Panel parent,
            QuestDescriptionEditorAccess editor,
            ItemStack selected_stack
    ) {
        // 使用 Base64 编码保存完整 NBT、耐久和数量，彻底避免花括号嵌套导致 FTB 解析报 Invalid formatting
        ItemStack icon_stack = selected_stack.copy();
        openItemIconConfig(
                parent,
                icon_stack,
                null,
                18,
                18,
                ImageAlign.CENTER,
                false,
                selected_stack.getHoverName().getString(),
                markup -> editor.hpslib$insertAtEndOfLine("\n" + markup)
        );
    }

    // 编辑已有物品图片时保留物品图标类型和当前布局参数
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

    // 统一承载新建和编辑物品图标，优先生成无花括号嵌套的 Base64 物品图标标记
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
                    markup = com.quest_enhance.common.description.QuestDescriptionComponents.itemIcon(
                            icon_stack,
                            width[0],
                            height[0],
                            align[0].name().toLowerCase(java.util.Locale.ROOT),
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

    // 配置物品 tooltip 前方显示的可点击文字
    private static void openItemHoverConfig(
            Panel parent,
            QuestDescriptionEditorAccess editor,
            ItemStack selected_stack
    ) {
        String selected_text = editor.hpslib$getSelectedText();
        openItemHoverConfig(
                parent,
                selected_stack,
                selected_text.isBlank() ? selected_stack.getHoverName().getString() : selected_text,
                editor::hpslib$insertComponent
        );
    }

    // 统一承载新建和编辑物品悬停组件，并保留完整物品数据
    private static void openItemHoverConfig(
            Panel parent,
            ItemStack selected_stack,
            String initial_display_text,
            Consumer<Component> save
    ) {
        String[] display_text = {initial_display_text};
        ConfigGroup group = new ConfigGroup("quest_enhance", accepted -> {
            if (accepted) {
                Component component = Component.literal(display_text[0]).withStyle(Style.EMPTY.withHoverEvent(
                        new HoverEvent(
                                HoverEvent.Action.SHOW_ITEM,
                                new HoverEvent.ItemStackInfo(selected_stack.copy())
                        )
                ));
                save.accept(component);
            }
            parent.run();
        }) {
            @Override
            public Component getName() {
                return Component.translatable("quest_enhance.description_component.item_hover");
            }
        };
        group.addString(
                "text",
                display_text[0],
                value -> display_text[0] = value,
                display_text[0],
                NON_EMPTY
        ).setNameKey("quest_enhance.description_component.display_text");
        new EditConfigScreen(group).openGui();
    }

    // 配置由 FTB URLImageIcon 加载的网络图片
    private static void openRemoteImageConfig(Panel parent, QuestDescriptionEditorAccess editor) {
        openRemoteImageConfig(
                parent,
                "https://example.com/image.png",
                100,
                100,
                ImageAlign.CENTER,
                true,
                "",
                markup -> editor.hpslib$insertAtEndOfLine("\n" + markup)
        );
    }

    // 编辑已有网络图片时保留网址和当前布局参数
    public static void editRemoteImage(
            Panel parent,
            ImageComponent component,
            String hover_text,
            Consumer<String> save
    ) {
        openRemoteImageConfig(
                parent,
                component.image.toString(),
                component.width,
                component.height,
                component.align,
                component.fit,
                hover_text,
                save
        );
    }

    // 统一承载新建和编辑网络图片，避免原生纹理选择器丢失网址
    private static void openRemoteImageConfig(
            Panel parent,
            String initial_url,
            int initial_width,
            int initial_height,
            ImageAlign initial_align,
            boolean initial_fit,
            String initial_hover_text,
            Consumer<String> save
    ) {
        String[] url = {initial_url};
        int[] width = {initial_width};
        int[] height = {initial_height};
        ImageAlign[] align = {initial_align};
        boolean[] fit = {initial_fit};
        String[] hover_text = {initial_hover_text};

        // 网络图片继续使用 FTB 原生图片标记，不改变任务描述格式
        ConfigGroup group = new ConfigGroup("quest_enhance", accepted -> {
            if (accepted) {
                save.accept(imageMarkup(
                        url[0],
                        width[0],
                        height[0],
                        align[0],
                        fit[0],
                        hover_text[0]
                ));
            }
            parent.run();
        }) {
            @Override
            public Component getName() {
                return Component.translatable("quest_enhance.description_component.remote_image");
            }
        };
        group.addString("url", url[0], value -> url[0] = value, url[0], WEB_URL)
                .setNameKey("quest_enhance.description_component.url");
        addImageFields(group, width, height, align, fit, hover_text);
        new EditConfigScreen(group).openGui();
    }

    // 向物品和网络图片配置页加入相同的尺寸与显示字段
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

    // 生成 FTB Library 原生图片标记并按其规则转义属性中的空格
    private static String imageMarkup(
            String icon,
            int width,
            int height,
            ImageAlign align,
            boolean fit,
            String hover_text
    ) {
        return QuestDescriptionComponents.image(
                icon,
                width,
                height,
                align.name(),
                fit,
                hover_text
        );
    }

    // 配置任务描述中读取玩家持久化数据的键与本地化开关。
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
                save.accept(QuestDescriptionComponents.playerPersistentData(key[0], i18n[0]));
            }
            parent.run();
        }) {
            @Override
            public Component getName() {
                return Component.translatable("quest_enhance.description_component.persistent_data");
            }
        };
        group.addString(
                "key",
                key[0],
                value -> key[0] = value,
                key[0],
                PlayerPersistentDataDescription.DATA_KEY
        ).setNameKey("quest_enhance.description_component.persistent_data.key");
        group.addBool("i18n", i18n[0], value -> i18n[0] = value, i18n[0])
                .setNameKey("quest_enhance.description_component.persistent_data.i18n");
        new EditConfigScreen(group).openGui();
    }

    // 打开 Quest Enhance 已有的视频选择与显示文字配置流程
    private static void openVideoSelector(Panel parent, QuestDescriptionEditorAccess editor) {
        VideoSelectionScreen.open(parent, "", false, video_path -> {
            if (!video_path.isBlank()) {
                DescriptionVideoConfigScreen.open(parent, editor, video_path);
            }
        });
    }

    // 打开资源包 GIF 选择器并插入动态图片标记
    private static void openGifSelector(Panel parent, QuestDescriptionEditorAccess editor) {
        GifSelectionScreen.open(parent, null, resource_location ->
                editor.hpslib$insertAtEndOfLine(
                        "\n" + QuestDescriptionGif.createMarkup(resource_location)
                )
        );
    }

    // 编辑描述 GIF 时保留动态标记，并允许改选资源和调整图片布局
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

    // 为任务描述 GIF 提供与普通图片一致的尺寸、对齐、自适应和悬停文字配置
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

    private enum TextAction {
        WEB_LINK(
                "quest_enhance.description_component.web_link",
                "quest_enhance.description_component.default.web_link",
                "https://example.com"
        ),
        HOVER_TEXT(
                "quest_enhance.description_component.hover_text",
                "quest_enhance.description_component.default.hover_text",
                ""
        ),
        COPY(
                "quest_enhance.description_component.copy",
                "quest_enhance.description_component.default.copy",
                ""
        ),
        FONT(
                "quest_enhance.description_component.font",
                "quest_enhance.description_component.default.font",
                ""
        ),
        TRANSLATION(
                "quest_enhance.description_component.translation",
                "quest_enhance.description_component.default.translation",
                "quest_enhance.example"
        ),
        COMMAND(
                "quest_enhance.description_component.command",
                "quest_enhance.description_component.default.command",
                "/help"
        ),
        PONDER(
                "quest_enhance.description_component.ponder",
                "quest_enhance.description_component.default.ponder",
                "minecraft:crafting_table"
        );

        private final String title_key;
        private final String default_text_key;
        private final String default_value;

        // 保存配置页标题、默认显示文字和默认技术值
        TextAction(String title_key, String default_text_key, String default_value) {
            this.title_key = title_key;
            this.default_text_key = default_text_key;
            this.default_value = default_value;
        }
    }
}
