package com.hibernet.flfmod.uiapi;

import com.hibernet.flfmod.api.registry.Identifier;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/// HMCL 原生页面的稳定位置 ID（namespace + path）。
///
/// <p>这些 ID 是 UI API 的 ABI：mod 用 {@code hmcl:settings.download} 定位页面，
/// 不依赖 HMCL 的类名或字段名。新增/改名页面时只在这里登记，已有注入点不变。</p>
///
/// <p>页面没有显式登记时，回退到由类名生成的 {@code hmcl:<simple-name>}，
/// 保证“每个已存在的页面至少有一个可注入 ID”。</p>
///
/// <p>路径使用 {@code .} 分层（{@link Identifier} 不允许 {@code /}）：
/// {@code hmcl:settings.download}、槽位 {@code hmcl:settings.download.content}。</p>
public final class UiLocations {

    public static final String NAMESPACE = "hmcl";

    // 页面位置
    public static final Identifier ROOT = id("root");
    public static final Identifier MAIN = id("main");
    public static final Identifier SETTINGS = id("settings");
    public static final Identifier SETTINGS_LAUNCHER = id("settings.launcher");
    public static final Identifier SETTINGS_GENERAL = id("settings.general");
    public static final Identifier SETTINGS_DOWNLOAD = id("settings.download");
    public static final Identifier SETTINGS_PERSONALIZATION = id("settings.personalization");
    public static final Identifier SETTINGS_JAVA = id("settings.java");
    public static final Identifier SETTINGS_HELP = id("settings.help");
    public static final Identifier SETTINGS_ABOUT = id("settings.about");
    public static final Identifier SETTINGS_FEEDBACK = id("settings.feedback");
    public static final Identifier GAME_SETTINGS = id("game.settings");
    public static final Identifier DOWNLOAD = id("download");
    public static final Identifier VERSIONS = id("versions");
    public static final Identifier VERSION = id("version");
    public static final Identifier INSTANCES = id("instances");
    public static final Identifier MODS = id("mods");
    public static final Identifier RESOURCE_PACKS = id("resourcepacks");
    public static final Identifier DATAPACKS = id("datapacks");
    public static final Identifier WORLDS = id("worlds");
    public static final Identifier WORLD_MANAGE = id("worlds.manage");
    public static final Identifier WORLD_INFO = id("worlds.info");
    public static final Identifier WORLD_BACKUPS = id("worlds.backups");
    public static final Identifier WORLD_EXPORT = id("worlds.export");
    public static final Identifier ACCOUNTS = id("accounts");
    public static final Identifier GAME_DIRECTORY = id("directory");
    public static final Identifier MODPACK = id("modpack");
    public static final Identifier MODPACK_SELECTION = id("modpack.selection");
    public static final Identifier MODPACK_REMOTE = id("modpack.remote");
    public static final Identifier MODPACK_LOCAL = id("modpack.local");
    public static final Identifier MODPACK_EXPORT = id("modpack.export");
    public static final Identifier TERRACOTTA = id("terracotta");
    public static final Identifier NBT_EDITOR = id("nbt-editor");
    public static final Identifier WEB = id("web");

    // 位置内的槽位（用于同一页面的不同插入点）
    public static final String SLOT_CONTENT = "content";
    public static final String SLOT_HEADER = "header";
    public static final String SLOT_FOOTER = "footer";
    public static final String SLOT_SIDEBAR = "sidebar";
    public static final String SLOT_SETTINGS = "settings";

    private static final Map<String, Identifier> BY_CLASS;
    private static final Map<Class<?>, Identifier> BOUND = new java.util.concurrent.ConcurrentHashMap<>();

    static {
        Map<String, Identifier> map = new LinkedHashMap<>();
        // 主框架 / 设置
        map.put("org.jackhuang.hmcl.ui.main.RootPage", ROOT);
        map.put("org.jackhuang.hmcl.ui.main.MainPage", MAIN);
        map.put("org.jackhuang.hmcl.ui.main.LauncherSettingsPage", SETTINGS_LAUNCHER);
        map.put("org.jackhuang.hmcl.ui.main.SettingsPage", SETTINGS_GENERAL);
        map.put("org.jackhuang.hmcl.ui.main.DownloadSettingsPage", SETTINGS_DOWNLOAD);
        map.put("org.jackhuang.hmcl.ui.main.PersonalizationPage", SETTINGS_PERSONALIZATION);
        map.put("org.jackhuang.hmcl.ui.main.JavaManagementPage", SETTINGS_JAVA);
        map.put("org.jackhuang.hmcl.ui.main.HelpPage", SETTINGS_HELP);
        map.put("org.jackhuang.hmcl.ui.main.AboutPage", SETTINGS_ABOUT);
        map.put("org.jackhuang.hmcl.ui.main.FeedbackPage", SETTINGS_FEEDBACK);
        map.put("org.jackhuang.hmcl.ui.game.GameSettingsPage", GAME_SETTINGS);

        // 下载 / 实例
        map.put("org.jackhuang.hmcl.ui.download.DownloadPage", DOWNLOAD);
        map.put("org.jackhuang.hmcl.ui.download.VersionsPage", VERSIONS);
        map.put("org.jackhuang.hmcl.ui.download.AbstractInstallersPage", id("download.installers"));
        map.put("org.jackhuang.hmcl.ui.download.AdditionalInstallersPage", id("download.installers.additional"));
        map.put("org.jackhuang.hmcl.ui.download.InstallersPage", id("download.installers.select"));
        map.put("org.jackhuang.hmcl.ui.download.ModpackPage", MODPACK);
        map.put("org.jackhuang.hmcl.ui.download.ModpackSelectionPage", MODPACK_SELECTION);
        map.put("org.jackhuang.hmcl.ui.download.RemoteModpackPage", MODPACK_REMOTE);
        map.put("org.jackhuang.hmcl.ui.download.LocalModpackPage", MODPACK_LOCAL);
        map.put("org.jackhuang.hmcl.ui.versions.VersionPage", VERSION);
        map.put("org.jackhuang.hmcl.ui.versions.GameListPage", INSTANCES);
        map.put("org.jackhuang.hmcl.ui.versions.ModListPage", MODS);
        map.put("org.jackhuang.hmcl.ui.versions.ResourcePackListPage", RESOURCE_PACKS);
        map.put("org.jackhuang.hmcl.ui.versions.DataPackListPage", DATAPACKS);
        map.put("org.jackhuang.hmcl.ui.versions.WorldListPage", WORLDS);
        map.put("org.jackhuang.hmcl.ui.versions.WorldManagePage", WORLD_MANAGE);
        map.put("org.jackhuang.hmcl.ui.versions.WorldInfoPage", WORLD_INFO);
        map.put("org.jackhuang.hmcl.ui.versions.WorldBackupsPage", WORLD_BACKUPS);
        map.put("org.jackhuang.hmcl.ui.versions.WorldExportPage", WORLD_EXPORT);
        map.put("org.jackhuang.hmcl.ui.versions.AddonUpdatesPage", id("addons.updates"));
        map.put("org.jackhuang.hmcl.ui.versions.InstallerListPage", id("instance.installers"));
        map.put("org.jackhuang.hmcl.ui.versions.SchematicsPage", id("schematics"));
        map.put("org.jackhuang.hmcl.ui.versions.DownloadListPage", id("download.list"));
        map.put("org.jackhuang.hmcl.ui.versions.HMCLLocalizedDownloadListPage", id("download.list.localized"));
        map.put("org.jackhuang.hmcl.ui.directory.GameDirectoryPage", GAME_DIRECTORY);
        map.put("org.jackhuang.hmcl.ui.account.AccountListPage", ACCOUNTS);

        // 导出 / 其它
        map.put("org.jackhuang.hmcl.ui.export.ModpackFileSelectionPage", id("modpack.export.files"));
        map.put("org.jackhuang.hmcl.ui.export.ModpackInfoPage", id("modpack.export.info"));
        map.put("org.jackhuang.hmcl.ui.export.ModpackTypeSelectionPage", id("modpack.export.type"));
        map.put("org.jackhuang.hmcl.ui.terracotta.TerracottaPage", TERRACOTTA);
        map.put("org.jackhuang.hmcl.ui.terracotta.TerracottaControllerPage", id("terracotta.controller"));
        map.put("org.jackhuang.hmcl.ui.nbt.NBTEditorPage", NBT_EDITOR);
        map.put("org.jackhuang.hmcl.ui.WebPage", WEB);
        map.put("org.jackhuang.hmcl.ui.wizard.WizardPage", id("wizard"));
        map.put("org.jackhuang.hmcl.ui.wizard.WizardSinglePage", id("wizard.single"));
        map.put("org.jackhuang.hmcl.ui.main.JavaInstallPage", id("settings.java.install"));
        map.put("org.jackhuang.hmcl.ui.main.JavaRestorePage", id("settings.java.restore"));
        map.put("org.jackhuang.hmcl.ui.main.ThemePackManagementPage", id("settings.personalization.theme-packs"));

        BY_CLASS = Collections.unmodifiableMap(map);
    }

    private UiLocations() {
    }

    public static Identifier id(String path) {
        return Identifier.of(NAMESPACE, path);
    }

    /// 取页面的稳定位置 ID；未登记的页面回退为类名 slug，仍然可注入。
    public static Identifier pageId(Object page) {
        if (page == null) {
            return id("unknown");
        }
        return byType(page.getClass());
    }

    public static Identifier byType(Class<?> type) {
        if (type == null) {
            return id("unknown");
        }
        Identifier bound = BOUND.get(type);
        if (bound != null) {
            return bound;
        }
        Identifier exact = BY_CLASS.get(type.getName());
        if (exact != null) {
            return exact;
        }
        for (Class<?> parent = type.getSuperclass(); parent != null && parent != Object.class;
             parent = parent.getSuperclass()) {
            Identifier parentId = BY_CLASS.get(parent.getName());
            if (parentId != null) {
                return parentId;
            }
        }
        return id(slug(type.getSimpleName()));
    }

    /// 给自定义页面/新增原生页面绑定稳定位置 ID；同名页面可重复调用覆盖。
    public static void bind(Class<?> type, Identifier id) {
        if (type == null || id == null) {
            throw new NullPointerException("type / id 不能为空");
        }
        BOUND.put(type, id);
    }

    /// 槽位 ID：`<page-id>.<slot>`，例如 `hmcl:settings.download.content`。
    public static Identifier slotId(Identifier pageId, String slot) {
        if (pageId == null) {
            return id("unknown.content");
        }
        String path = pageId.path() + "." + (slot == null || slot.isBlank() ? SLOT_CONTENT : slot);
        return Identifier.of(pageId.namespace(), path);
    }

    public static Optional<Class<?>> typeOf(Identifier id) {
        if (id == null || !NAMESPACE.equals(id.namespace())) {
            return Optional.empty();
        }
        for (Map.Entry<String, Identifier> e : BY_CLASS.entrySet()) {
            if (e.getValue().equals(id)) {
                try {
                    return Optional.of(Class.forName(e.getKey()));
                } catch (ClassNotFoundException ignored) {
                    return Optional.empty();
                }
            }
        }
        return Optional.empty();
    }

    public static Map<Identifier, String> allPages() {
        Map<Identifier, String> out = new LinkedHashMap<>();
        for (Map.Entry<String, Identifier> e : BY_CLASS.entrySet()) {
            out.putIfAbsent(e.getValue(), e.getKey());
        }
        return Collections.unmodifiableMap(out);
    }

    private static String slug(String simpleName) {
        return simpleName.replaceAll("([a-z0-9])([A-Z])", "$1-$2")
                .toLowerCase(Locale.ROOT);
    }
}
