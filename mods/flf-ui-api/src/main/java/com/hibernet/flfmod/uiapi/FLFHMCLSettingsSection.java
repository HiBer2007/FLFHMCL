package com.hibernet.flfmod.uiapi;

import com.hibernet.flfmod.api.settings.FLFHMCLSettings;
import com.hibernet.flfmod.uiapi.FLFHMCLUIApi.SettingsArea;
import javafx.geometry.Insets;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;

/// HMCL 设置中的 FLFHMCL 配置分组：早期加载语言 / 窗口后端。
public final class FLFHMCLSettingsSection {

    private FLFHMCLSettingsSection() {
    }

    public static void register() {
        boolean zh = FLFHMCLSettings.effectiveChinese();
        String title = zh ? "FLFHMCL 启动设置" : "FLFHMCL Startup";
        String languageLabel = zh ? "早期加载语言" : "Early loading language";
        String displayLabel = zh ? "早期加载窗口" : "Early loading window";
        String saveText = zh ? "保存" : "Save";

        ComboBox<String> language = new ComboBox<>();
        language.getItems().addAll(
                zh ? "跟随系统" : "Follow system",
                "简体中文",
                "English");
        language.setValue(switch (FLFHMCLSettings.language()) {
            case FLFHMCLSettings.LANGUAGE_ZH -> "简体中文";
            case FLFHMCLSettings.LANGUAGE_EN -> "English";
            default -> zh ? "跟随系统" : "Follow system";
        });
        language.setPrefWidth(180);

        ComboBox<String> display = new ComboBox<>();
        display.getItems().addAll(
                zh ? "自动" : "Auto",
                "Swing",
                "LWJGL/GLFW",
                zh ? "关闭早期窗口" : "Disabled");
        display.setValue(switch (FLFHMCLSettings.earlyDisplay()) {
            case FLFHMCLSettings.DISPLAY_SWING -> "Swing";
            case FLFHMCLSettings.DISPLAY_LWJGL -> "LWJGL/GLFW";
            case FLFHMCLSettings.DISPLAY_OFF -> zh ? "关闭早期窗口" : "Disabled";
            default -> zh ? "自动" : "Auto";
        });
        display.setPrefWidth(180);

        Label status = new Label(zh ? "修改后下次启动生效。" : "Changes take effect on next launch.");
        status.setStyle("-fx-text-fill: #8a8a8a; -fx-font-size: 11px;");

        HBox languageRow = new HBox(10, new Label(languageLabel), language);
        languageRow.setPadding(new Insets(4, 0, 4, 0));
        HBox displayRow = new HBox(10, new Label(displayLabel), display);
        displayRow.setPadding(new Insets(4, 0, 4, 0));
        HBox.setHgrow(language, Priority.ALWAYS);
        HBox.setHgrow(display, Priority.ALWAYS);

        var save = FLFComponents.button(saveText, () -> {
            FLFHMCLSettings.language(switch (language.getValue()) {
                case "简体中文" -> FLFHMCLSettings.LANGUAGE_ZH;
                case "English" -> FLFHMCLSettings.LANGUAGE_EN;
                default -> FLFHMCLSettings.LANGUAGE_AUTO;
            });
            FLFHMCLSettings.earlyDisplay(switch (display.getValue()) {
                case "Swing" -> FLFHMCLSettings.DISPLAY_SWING;
                case "LWJGL/GLFW" -> FLFHMCLSettings.DISPLAY_LWJGL;
                case "关闭早期窗口", "Disabled" -> FLFHMCLSettings.DISPLAY_OFF;
                default -> FLFHMCLSettings.DISPLAY_AUTO;
            });
            status.setText(zh ? "已保存，下次启动生效。" : "Saved. Takes effect on next launch.");
        });

        FLFHMCLUIApi.instance().registerSettingsSection(SettingsArea.LAUNCHER, title,
                FLFComponents.card(
                        FLFComponents.title(title),
                        languageRow,
                        displayRow,
                        save,
                        status));
    }
}
