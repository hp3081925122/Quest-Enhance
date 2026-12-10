package com.quest_enhance.client.description;

// 供多行文本编辑器的公共与版本分支 Mixin 共享当前任务介绍区宽度。
public interface DescriptionWidthHolder {
    int quest_enhance$getDescriptionContentWidth();

    void quest_enhance$setDescriptionContentWidth(int content_width);
}
