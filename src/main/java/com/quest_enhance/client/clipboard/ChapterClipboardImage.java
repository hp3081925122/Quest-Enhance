package com.quest_enhance.client.clipboard;

import com.quest_enhance.QuestEnhance;
import com.quest_enhance.client.canvas.ChapterCanvasGif;
import com.quest_enhance.mixin.ChapterImageAccessor;
import dev.ftb.mods.ftblibrary.icon.Icon;
import dev.ftb.mods.ftbquests.quest.Chapter;
import dev.ftb.mods.ftbquests.quest.ChapterImage;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.loading.FMLPaths;
import org.hp.hpslib.media.AnimatedGifCache;
import org.hp.hpslib.media.LocalImageAssets;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class ChapterClipboardImage {
    private static final double MAXIMUM_SIZE = 8.0D;
    private static final double MINIMUM_SIZE = 0.25D;
    private static final double HORIZONTAL_GAP = 0.5D;

    private static long last_timestamp = 0L;
    private static int timestamp_sequence = 0;

    private ChapterClipboardImage() {
    }

    // 生成单调递增且同毫秒不冲突的剪贴板资源文件名（支持 png 与 gif）
    public static synchronized String nextFileName(String extension) {
        long now = System.currentTimeMillis();
        if (now <= last_timestamp) {
            timestamp_sequence++;
        } else {
            last_timestamp = now;
            timestamp_sequence = 0;
        }
        return timestamp_sequence == 0
                ? "clipboard_" + last_timestamp + "." + extension
                : "clipboard_" + last_timestamp + "_" + timestamp_sequence + "." + extension;
    }

    // 兼容单图调用入口：返回粘贴结果中的首张画布图片
    public static ChapterImage paste(Chapter chapter, double x, double y, double quest_button_size) {
        List<ChapterImage> pasted = pasteAll(chapter, x, y, quest_button_size);
        return pasted.isEmpty() ? null : pasted.get(0);
    }

    // 读取系统剪贴板全部图片（支持位图、多选本地静态图与 GIF 动图），按顺序从左到右不重叠摆放到章节画布
    public static List<ChapterImage> pasteAll(Chapter chapter, double x, double y, double quest_button_size) {
        List<WindowsClipboardImage.ClipboardImageItem> items;
        try {
            items = WindowsClipboardImage.readAll();
            if (items.isEmpty()) {
                return List.of();
            }
        } catch (IOException | RuntimeException exception) {
            QuestEnhance.LOGGER.error("Failed to read clipboard images for the chapter canvas", exception);
            return List.of();
        }

        Path output_directory = FMLPaths.CONFIGDIR.get()
                .resolve(QuestEnhance.MOD_ID)
                .resolve("assets")
                .resolve(QuestEnhance.MOD_ID)
                .resolve("textures")
                .resolve("ftb");
        try {
            Files.createDirectories(output_directory);
        } catch (IOException | RuntimeException exception) {
            QuestEnhance.LOGGER.error("Failed to prepare clipboard image directory {}", output_directory, exception);
            return List.of();
        }

        double safe_button_size = Math.max(1.0D, quest_button_size);
        List<ChapterImage> results = new ArrayList<>(items.size());
        double previous_right_edge = Double.NaN;

        for (WindowsClipboardImage.ClipboardImageItem item : items) {
            try {
                ChapterImage created;
                double placed_width;
                if (item.isGif()) {
                    String file_name = nextFileName("gif");
                    Path output_path = output_directory.resolve(file_name);
                    Files.write(output_path, item.gif_bytes());

                    ResourceLocation resource_location = ResourceLocation.fromNamespaceAndPath(
                            QuestEnhance.MOD_ID,
                            "textures/ftb/" + file_name
                    );
                    AnimatedGifCache.DecodedGif decoded = ChapterCanvasGif.registerLocalGif(resource_location, item.gif_bytes());
                    double[] size = computeCanvasSize(
                            decoded.isReady() ? decoded.width() : 128,
                            decoded.isReady() ? decoded.height() : 128,
                            safe_button_size
                    );
                    placed_width = size[0];
                    double center_x = Double.isNaN(previous_right_edge)
                            ? x
                            : previous_right_edge + HORIZONTAL_GAP + placed_width / 2.0D;
                    created = ChapterCanvasGif.create(chapter, resource_location, center_x, y, size[0], size[1]);
                    previous_right_edge = center_x + placed_width / 2.0D;
                    QuestEnhance.LOGGER.info("Pasted clipboard GIF to chapter canvas: {}", output_path);
                } else if (item.isStaticImage()) {
                    BufferedImage buffered_image = item.static_image();
                    String file_name = nextFileName("png");
                    Path output_path = output_directory.resolve(file_name);
                    if (!ImageIO.write(buffered_image, "png", output_path.toFile())) {
                        throw new IOException("No PNG writer is available");
                    }

                    ResourceLocation resource_location = ResourceLocation.fromNamespaceAndPath(
                            QuestEnhance.MOD_ID,
                            "textures/ftb/" + file_name
                    );
                    LocalImageAssets.registerFromFile(resource_location, output_path);

                    double[] size = computeCanvasSize(
                            buffered_image.getWidth(),
                            buffered_image.getHeight(),
                            safe_button_size
                    );
                    placed_width = size[0];
                    double center_x = Double.isNaN(previous_right_edge)
                            ? x
                            : previous_right_edge + HORIZONTAL_GAP + placed_width / 2.0D;
                    created = new ChapterImage(chapter)
                            .setPosition(center_x, y)
                            .setImage(Icon.getIcon(resource_location));
                    ChapterImageAccessor accessor = (ChapterImageAccessor) (Object) created;
                    accessor.quest_enhance$set_width(size[0]);
                    accessor.quest_enhance$set_height(size[1]);
                    previous_right_edge = center_x + placed_width / 2.0D;
                    QuestEnhance.LOGGER.info("Pasted clipboard image to chapter canvas: {}", output_path);
                } else {
                    continue;
                }
                results.add(created);
            } catch (IOException | RuntimeException exception) {
                QuestEnhance.LOGGER.error(
                        "Failed to paste clipboard image item '{}' to the chapter canvas",
                        item.source_name(),
                        exception
                );
            }
        }
        return results;
    }

    // 按原图比例换算画布尺寸，并限制最长边以避免大图占满画布
    private static double[] computeCanvasSize(int pixel_width, int pixel_height, double safe_button_size) {
        double width = Math.max(1, pixel_width) / safe_button_size;
        double height = Math.max(1, pixel_height) / safe_button_size;
        double scale = Math.min(1.0D, MAXIMUM_SIZE / Math.max(width, height));
        return new double[]{
                Math.max(MINIMUM_SIZE, width * scale),
                Math.max(MINIMUM_SIZE, height * scale)
        };
    }
}
