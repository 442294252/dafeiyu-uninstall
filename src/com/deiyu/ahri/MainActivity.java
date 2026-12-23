package com.deiyu.ahri;

import android.app.Activity;
import android.app.Dialog;
import android.app.WallpaperColors;
import android.app.WallpaperManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import moe.shizuku.server.IRemoteProcess;
import moe.shizuku.server.IShizukuService;
import rikka.shizuku.Shizuku;
import rikka.shizuku.ShizukuBinderWrapper;

public class MainActivity extends Activity {

    private int COLOR_BG;
    private int COLOR_CARD;
    private int COLOR_CARD_PRESS;
    private int COLOR_SEL;
    private int COLOR_PRIMARY;
    private int COLOR_ON_PRIMARY;
    private int COLOR_ON_SURFACE;
    private int COLOR_VARIANT;
    private int COLOR_MUTED;
    private int COLOR_RED;
    private int COLOR_DIALOG;
    private int COLOR_SHEET;
    private int COLOR_DISABLED;

    private static final String PLAY_STORE_PACKAGE = "com.android.vending";
    private static final String MT_DEFAULT = "bin.mt.plus";
    private static final String MT_CANARY = "bin.mt.plus.canary";
    private static final String PREFS_NAME = "dafeiyu_prefs";
    private static final String PREF_THEME = "theme";
    private static final int ACCESS_NONE = 0;
    private static final int ACCESS_ROOT = 1;
    private static final int ACCESS_SHIZUKU = 2;
    private static final int SHIZUKU_PERMISSION_REQUEST = 0x5348;
    private static final String THEME_MONET = "monet";
    private static final String THEME_OCEAN = "ocean";
    private static final String THEME_SUNSET = "sunset";
    private static final String THEME_FOREST = "forest";
    private static final String THEME_PURPLE = "purple";
    private static final String THEME_JADE = "jade";
    private static final String THEME_WISTERIA = "wisteria";
    private static final String THEME_SAKURA = "sakura";
    private static final String THEME_INK = "ink";
    private static final String THEME_CRIMSON = "crimson";
    private static final String THEME_LOTUS = "lotus";
    private static final String THEME_SEASALT = "seasalt";
    private static final String THEME_MINT = "mint";
    private String themeKey = THEME_OCEAN;

    private static final String DUMP_CMD =
            "id; echo __USERS__; pm list users; "
            + "echo __P0__; pm list packages --user 0; "
            + "echo __P0U__; pm list packages -u --user 0; "
            + "echo __P0D__; pm list packages -d --user 0; "
            + "echo __P999__; pm list packages --user 999; "
            + "echo __P999U__; pm list packages -u --user 999; "
            + "echo __P999D__; pm list packages -d --user 999";

    private final Map<Integer, String> userNames = new LinkedHashMap<>();
    private final Set<String> installed0 = new HashSet<>();
    private final Set<String> ever0 = new HashSet<>();
    private final Set<String> installed999 = new HashSet<>();
    private final Set<String> ever999 = new HashSet<>();
    private final Set<String> disabled0 = new HashSet<>();
    private final Set<String> disabled999 = new HashSet<>();
    private final Map<String, AppMeta> metaMap = new HashMap<>();
    private final List<AppItem> allApps = new ArrayList<>();
    private final List<AppItem> shownApps = new ArrayList<>();

    // 有权限执行 pm 命令：Root 版走 su，ADB 版走 Shizuku。
    private boolean rootOk = false;
    private int accessMode = ACCESS_NONE;
    private volatile boolean shizukuServiceAlive = false;
    private volatile boolean shizukuPermissionPending = false;
    private boolean rootCheckAttempted = false;
    private boolean user999Exists = false;
    private boolean loading = true;
    private int currentUser = 0;
    private int loadSeq = 0;
    private boolean hideSystem = false;
    private boolean onlyUninstalled = false;

    private TextView heroSubtitle;
    private TextView countView;
    private TextView emptyText;
    private TextView chipHideSystem;
    private TextView chipOnlyUninstalled;
    private EditText searchBox;
    private ListView listView;
    private AppAdapter adapter;
    private Drawable defaultIcon;
    private TextView rootButton;
    private UserRow user0Row;
    private UserRow user999Row;
    private Dialog themeRailDialog;
    private LinearLayout themeRailRoot;
    private final List<ThemeRailItem> themeRailItems = new ArrayList<>();

    private final Shizuku.OnRequestPermissionResultListener shizukuPermissionListener =
            new Shizuku.OnRequestPermissionResultListener() {
                @Override
                public void onRequestPermissionResult(int requestCode, int grantResult) {
                    if (requestCode != SHIZUKU_PERMISSION_REQUEST) {
                        return;
                    }
                    shizukuPermissionPending = false;
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (isFinishing()) {
                                return;
                            }
                            if (grantResult == PackageManager.PERMISSION_GRANTED) {
                                refreshAll();
                            } else {
                                loading = false;
                                rootOk = false;
                                accessMode = ACCESS_NONE;
                                updateHero();
                                updateUserUi();
                                rebuildApps();
                            }
                        }
                    });
                }
            };

    private final Shizuku.OnBinderReceivedListener shizukuBinderReceivedListener =
            new Shizuku.OnBinderReceivedListener() {
                @Override
                public void onBinderReceived() {
                    shizukuServiceAlive = true;
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (!isFinishing()) {
                                refreshAll();
                            }
                        }
                    });
                }
            };

    private final Shizuku.OnBinderDeadListener shizukuBinderDeadListener =
            new Shizuku.OnBinderDeadListener() {
                @Override
                public void onBinderDead() {
                    shizukuServiceAlive = false;
                    shizukuPermissionPending = false;
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (isFinishing()) {
                                return;
                            }
                            rootOk = false;
                            accessMode = ACCESS_NONE;
                            loading = false;
                            updateHero();
                            updateUserUi();
                            rebuildApps();
                            Toast.makeText(MainActivity.this, "Shizuku 服务已断开", Toast.LENGTH_SHORT).show();
                        }
                    });
                }
            };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        themeKey = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                .getString(PREF_THEME, THEME_OCEAN);
        Palette startPalette = paletteFor(themeKey);
        themeKey = startPalette.key;
        applyPalette(startPalette);
        Window window = getWindow();
        window.setStatusBarColor(COLOR_BG);
        window.setNavigationBarColor(BuildVersionHelper.isAtLeastO() ? COLOR_BG : COLOR_CARD);
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        int uiFlags = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        if (BuildVersionHelper.isAtLeastO()) {
            uiFlags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        window.getDecorView().setSystemUiVisibility(uiFlags);
        defaultIcon = getPackageManager().getDefaultActivityIcon();
        if (!isAdbEdition()) {
            loading = false;
        }
        buildUi();
        if (isAdbEdition()) {
            Shizuku.addRequestPermissionResultListener(shizukuPermissionListener);
            Shizuku.addBinderReceivedListenerSticky(shizukuBinderReceivedListener);
            Shizuku.addBinderDeadListener(shizukuBinderDeadListener);
            refreshAll();
        } else {
            updateHero();
            updateUserUi();
            rebuildApps();
        }
    }

    @Override
    protected void onDestroy() {
        if (isAdbEdition()) {
            try {
                Shizuku.removeRequestPermissionResultListener(shizukuPermissionListener);
                Shizuku.removeBinderReceivedListener(shizukuBinderReceivedListener);
                Shizuku.removeBinderDeadListener(shizukuBinderDeadListener);
            } catch (Throwable ignored) {
            }
        }
        loadSeq++;
        super.onDestroy();
    }

    private static class BuildVersionHelper {
        static boolean isAtLeastO() {
            return android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O;
        }
    }

    private void buildUi() {
        FrameLayout container = new FrameLayout(this);
        container.setBackgroundColor(COLOR_BG);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(COLOR_BG);

        listView = new ListView(this);
        listView.setBackgroundColor(COLOR_BG);
        listView.setDivider(new ColorDrawable(Color.TRANSPARENT));
        listView.setDividerHeight(dp(2));
        listView.setClipToPadding(false);
        // 顶部为常驻悬浮搜索框留出位置；滚动时内容会从它后面经过。
        listView.setPadding(dp(16), dp(66), dp(16), dp(92));
        listView.setSelector(new ColorDrawable(Color.TRANSPARENT));
        listView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        listView.setItemsCanFocus(true);

        listView.addHeaderView(buildHeader(), null, false);

        emptyText = new TextView(this);
        emptyText.setText("正在读取应用…");
        emptyText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        emptyText.setTextColor(COLOR_VARIANT);
        emptyText.setGravity(Gravity.CENTER);
        emptyText.setPadding(dp(24), dp(26), dp(24), dp(26));
        emptyText.setLineSpacing(dp(3), 1f);
        emptyText.setBackground(shape(COLOR_CARD, 24));
        listView.addFooterView(emptyText, null, false);

        adapter = new AppAdapter();
        listView.setAdapter(adapter);

        root.addView(listView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        container.addView(root, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        View floatingSearch = buildSearchBox();
        FrameLayout.LayoutParams searchLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP);
        searchLp.setMargins(dp(16), dp(8), dp(16), 0);
        container.addView(floatingSearch, searchLp);

        ImageView themeButton = new ImageView(this);
        themeButton.setImageResource(R.drawable.ic_palette);
        themeButton.setColorFilter(COLOR_PRIMARY);
        themeButton.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        themeButton.setPadding(dp(15), dp(15), dp(15), dp(15));
        themeButton.setBackground(pillRipple(COLOR_SEL));
        themeButton.setElevation(dp(4));
        themeButton.setClickable(true);
        themeButton.setFocusable(true);
        themeButton.setContentDescription("主题");
        themeButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleThemeRail();
            }
        });
        FrameLayout.LayoutParams fabLp = new FrameLayout.LayoutParams(dp(56), dp(56),
                Gravity.BOTTOM | Gravity.END);
        fabLp.setMargins(0, 0, dp(18), dp(18));
        container.addView(themeButton, fabLp);

        setContentView(container);
        updateChipStyles();
        updateUserUi();
    }

    private View buildHeader() {
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setLayoutParams(new ListView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        header.addView(buildHero());

        header.addView(sectionLabel("用户空间"));

        user0Row = buildUserRow(0, R.drawable.ic_person, "用户 0 · 主空间");
        user999Row = buildUserRow(999, R.drawable.ic_switch_account, "用户 999 · 双开空间");
        header.addView(user0Row.row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams secondLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        secondLp.topMargin = dp(2);
        header.addView(user999Row.row, secondLp);

        header.addView(sectionLabel("应用商店"));
        header.addView(buildStoreRow(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams storeLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        storeLp.topMargin = dp(2);
        header.addView(buildOfficialStoreRow(), storeLp);

        LinearLayout applyHeader = new LinearLayout(this);
        applyHeader.setOrientation(LinearLayout.HORIZONTAL);
        applyHeader.setGravity(Gravity.CENTER_VERTICAL);
        applyHeader.setPadding(dp(4), dp(16), 0, 0);

        TextView title = new TextView(this);
        title.setText("应用");
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        title.setTypeface(medium());
        title.setTextColor(COLOR_PRIMARY);
        applyHeader.addView(title, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        ImageView refresh = new ImageView(this);
        refresh.setImageResource(R.drawable.ic_refresh);
        refresh.setColorFilter(COLOR_PRIMARY);
        refresh.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        refresh.setPadding(dp(8), dp(8), dp(8), dp(8));
        refresh.setBackground(pillRipple(COLOR_CARD));
        refresh.setContentDescription("刷新");
        refresh.setClickable(true);
        refresh.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                refreshAll();
            }
        });
        applyHeader.addView(refresh, new LinearLayout.LayoutParams(dp(34), dp(34)));
        header.addView(applyHeader, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        countView = new TextView(this);
        countView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        countView.setTextColor(COLOR_MUTED);
        countView.setPadding(dp(4), dp(4), dp(4), dp(8));
        header.addView(countView);

        header.addView(buildChips());

        View spacer = new View(this);
        header.addView(spacer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(2)));
        return header;
    }

    private View buildHero() {
        final FrameLayout hero = new FrameLayout(this);
        GradientDrawable heroBg = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{
                        blend(COLOR_CARD, Color.WHITE, 0.10f),
                        blend(COLOR_SEL, Color.WHITE, 0.35f),
                        blend(COLOR_SEL, COLOR_PRIMARY, 0.10f)});
        heroBg.setCornerRadius(dp(28));
        hero.setBackground(heroBg);
        hero.setClipToOutline(true);

        View circle1 = new View(this);
        circle1.setBackground(oval(withAlpha(COLOR_PRIMARY, 0x26)));
        FrameLayout.LayoutParams c1lp = new FrameLayout.LayoutParams(
                dp(150), dp(150), Gravity.TOP | Gravity.END);
        circle1.setTranslationX(dp(46));
        circle1.setTranslationY(dp(-58));
        hero.addView(circle1, c1lp);

        View circle2 = new View(this);
        circle2.setBackground(oval(withAlpha(COLOR_PRIMARY, 0x14)));
        FrameLayout.LayoutParams c2lp = new FrameLayout.LayoutParams(
                dp(84), dp(84), Gravity.BOTTOM | Gravity.END);
        circle2.setTranslationX(dp(10));
        circle2.setTranslationY(dp(32));
        hero.addView(circle2, c2lp);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.HORIZONTAL);
        content.setGravity(Gravity.CENTER_VERTICAL);
        content.setPadding(dp(18), dp(18), dp(16), dp(18));

        FrameLayout emblem = new FrameLayout(this);
        ImageView flower = new ImageView(this);
        flower.setImageResource(R.drawable.ic_emblem_flower);
        flower.setScaleType(ImageView.ScaleType.FIT_CENTER);
        emblem.addView(flower, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        ImageView shield = new ImageView(this);
        shield.setImageResource(R.drawable.ic_shield);
        shield.setColorFilter(COLOR_PRIMARY);
        FrameLayout.LayoutParams shieldLp = new FrameLayout.LayoutParams(
                dp(27), dp(27), Gravity.CENTER);
        emblem.addView(shield, shieldLp);
        content.addView(emblem, new LinearLayout.LayoutParams(dp(56), dp(56)));

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.setMarginStart(dp(14));
        tlp.setMarginEnd(dp(8));

        TextView title = new TextView(this);
        title.setText("大肥鱼卸载");
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        title.setTypeface(medium());
        title.setTextColor(COLOR_ON_SURFACE);
        title.setIncludeFontPadding(false);

        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        titleRow.addView(title, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        if (!isAdbEdition()) {
            rootButton = new TextView(this);
            rootButton.setText("ROOT");
            rootButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
            rootButton.setTypeface(medium());
            rootButton.setTextColor(COLOR_PRIMARY);
            rootButton.setIncludeFontPadding(false);
            rootButton.setPadding(dp(10), dp(5), dp(10), dp(5));
            rootButton.setBackground(pillRipple(COLOR_SEL));
            rootButton.setClickable(true);
            rootButton.setFocusable(true);
            rootButton.setContentDescription("检测 Root 权限");
            rootButton.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    detectRootManually();
                }
            });
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.setMarginStart(dp(10));
            titleRow.addView(rootButton, rlp);
        }
        texts.addView(titleRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        heroSubtitle = new TextView(this);
        heroSubtitle.setText(isAdbEdition() ? "正在检测 Shizuku 授权…" : "点击 ROOT 按钮检测权限");
        heroSubtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        heroSubtitle.setTextColor(COLOR_VARIANT);
        heroSubtitle.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = dp(4);
        texts.addView(heroSubtitle, slp);
        content.addView(texts, tlp);

        FrameLayout chevronCircle = new FrameLayout(this);
        chevronCircle.setBackground(oval(0x1A1F2937));
        ImageView chevron = new ImageView(this);
        chevron.setImageResource(R.drawable.ic_chevron_right);
        chevron.setColorFilter(COLOR_VARIANT);
        chevronCircle.addView(chevron, new FrameLayout.LayoutParams(
                dp(20), dp(20), Gravity.CENTER));
        content.addView(chevronCircle, new LinearLayout.LayoutParams(dp(34), dp(34)));

        hero.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        hero.setClickable(true);
        hero.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (isAdbEdition() && !rootOk) {
                    if (shizukuServiceAlive) {
                        refreshAll();
                    } else {
                        showMessageDialog(accessUnavailableTitle(), accessUnavailableMessage());
                    }
                    return;
                }
                showInfoDialog();
            }
        });

        LinearLayout wrapper = new LinearLayout(this);
        wrapper.setOrientation(LinearLayout.VERTICAL);
        wrapper.addView(hero, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return wrapper;
    }

    private TextView sectionLabel(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        tv.setTypeface(medium());
        tv.setTextColor(COLOR_PRIMARY);
        tv.setPadding(dp(4), dp(16), dp(4), dp(8));
        return tv;
    }

    private View buildStoreRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(14), dp(12), dp(14));
        row.setMinimumHeight(dp(64));
        row.setBackground(ripple(COLOR_CARD, 24, 4, COLOR_CARD_PRESS));
        row.setClickable(true);
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openPlayStore(null);
            }
        });

        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_storefront);
        icon.setColorFilter(COLOR_PRIMARY);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(24), dp(24));
        ilp.setMarginEnd(dp(14));
        row.addView(icon, ilp);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(this);
        title.setText("Play 商店");
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        title.setTypeface(medium());
        title.setTextColor(COLOR_ON_SURFACE);
        title.setIncludeFontPadding(false);
        col.addView(title);

        TextView sub = new TextView(this);
        sub.setText("打开 Google Play 商店");
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        sub.setTextColor(COLOR_VARIANT);
        sub.setPadding(0, dp(3), 0, 0);
        col.addView(sub);
        row.addView(col, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        ImageView chevron = new ImageView(this);
        chevron.setImageResource(R.drawable.ic_chevron_right);
        chevron.setColorFilter(COLOR_MUTED);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(dp(22), dp(22));
        clp.setMarginStart(dp(6));
        row.addView(chevron, clp);
        return row;
    }

    private View buildOfficialStoreRow() {
        final StoreInfo store = resolveOfficialStore();
        final boolean available = hasLaunchableStore(store.packages);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(14), dp(12), dp(14));
        row.setMinimumHeight(dp(64));
        row.setBackground(ripple(COLOR_CARD, 4, 24, COLOR_CARD_PRESS));
        row.setClickable(true);
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openOfficialStore(store);
            }
        });

        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_storefront);
        icon.setColorFilter(COLOR_PRIMARY);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(24), dp(24));
        ilp.setMarginEnd(dp(14));
        row.addView(icon, ilp);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(this);
        title.setText(store.label);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        title.setTypeface(medium());
        title.setTextColor(COLOR_ON_SURFACE);
        title.setIncludeFontPadding(false);
        col.addView(title);

        TextView sub = new TextView(this);
        sub.setText(available ? "打开系统自带应用商店" : "未检测到可用的系统应用商店");
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        sub.setTextColor(COLOR_VARIANT);
        sub.setPadding(0, dp(3), 0, 0);
        col.addView(sub);
        row.addView(col, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        ImageView chevron = new ImageView(this);
        chevron.setImageResource(R.drawable.ic_chevron_right);
        chevron.setColorFilter(COLOR_MUTED);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(dp(22), dp(22));
        clp.setMarginStart(dp(6));
        row.addView(chevron, clp);
        return row;
    }

    private UserRow buildUserRow(final int user, int iconRes, String titleText) {
        final UserRow ur = new UserRow();

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(14), dp(14), dp(14));
        row.setMinimumHeight(dp(64));
        row.setClickable(true);

        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        icon.setColorFilter(COLOR_PRIMARY);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(24), dp(24));
        ilp.setMarginEnd(dp(14));
        row.addView(icon, ilp);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);

        TextView title = new TextView(this);
        title.setText(titleText);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        title.setTypeface(medium());
        title.setTextColor(COLOR_ON_SURFACE);
        title.setIncludeFontPadding(false);
        col.addView(title);

        TextView sub = new TextView(this);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        sub.setTextColor(COLOR_VARIANT);
        sub.setPadding(0, dp(3), 0, 0);
        sub.setLineSpacing(dp(1), 1f);
        col.addView(sub);
        row.addView(col, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        ImageView radio = new ImageView(this);
        radio.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        radio.setPadding(dp(4), dp(4), dp(4), dp(4));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(dp(26), dp(26));
        rlp.setMarginStart(dp(8));
        row.addView(radio, rlp);

        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                selectUser(user);
            }
        });

        ur.row = row;
        ur.icon = icon;
        ur.title = title;
        ur.subtitle = sub;
        ur.radio = radio;
        return ur;
    }

    private View buildSearchBox() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        // 悬浮在列表上方：背景 85% 不透明，下方内容滚动时会从后面经过。
        box.setBackground(shape(withAlpha(COLOR_CARD, 0xD9), 26));
        box.setElevation(dp(6));
        box.setPadding(dp(14), 0, dp(12), 0);
        box.setMinimumHeight(dp(50));

        ImageView search = new ImageView(this);
        search.setImageResource(R.drawable.ic_search);
        search.setColorFilter(COLOR_VARIANT);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(dp(20), dp(20));
        slp.setMarginEnd(dp(8));
        box.addView(search, slp);

        searchBox = new EditText(this);
        searchBox.setHint("搜索应用名 / 包名");
        searchBox.setHintTextColor(COLOR_MUTED);
        searchBox.setTextColor(COLOR_ON_SURFACE);
        searchBox.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        searchBox.setSingleLine(true);
        searchBox.setInputType(InputType.TYPE_CLASS_TEXT);
        searchBox.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        searchBox.setBackground(null);
        searchBox.setPadding(0, 0, 0, 0);
        searchBox.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                applyFilter();
            }
        });
        box.addView(searchBox, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        return box;
    }

    private View buildChips() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);

        chipHideSystem = makeChip("隐藏系统应用");
        chipHideSystem.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hideSystem = !hideSystem;
                updateChipStyles();
                applyFilter();
            }
        });
        LinearLayout.LayoutParams c1 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        c1.setMarginEnd(dp(8));
        row.addView(chipHideSystem, c1);

        chipOnlyUninstalled = makeChip("只看已卸载");
        chipOnlyUninstalled.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onlyUninstalled = !onlyUninstalled;
                updateChipStyles();
                applyFilter();
            }
        });
        row.addView(chipOnlyUninstalled, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        updateChipStyles();
        return row;
    }

    private TextView makeChip(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tv.setTypeface(medium());
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(14), dp(9), dp(14), dp(9));
        tv.setClickable(true);
        tv.setFocusable(true);
        return tv;
    }

    private void updateChipStyles() {
        if (chipHideSystem == null) {
            return;
        }
        styleChip(chipHideSystem, hideSystem);
        styleChip(chipOnlyUninstalled, onlyUninstalled);
    }

    private void styleChip(TextView chip, boolean selected) {
        chip.setTextColor(selected ? COLOR_PRIMARY : COLOR_VARIANT);
        chip.setBackground(pillRipple(selected ? COLOR_SEL : COLOR_CARD));
    }

    private void selectUser(int user) {
        if (currentUser == user) {
            return;
        }
        currentUser = user;
        updateUserUi();
        updateHero();
        rebuildApps();
    }

    private boolean isAdbEdition() {
        return "com.deiyu.ahri.adb".equals(getPackageName());
    }

    private String accessName() {
        return isAdbEdition() || accessMode == ACCESS_SHIZUKU ? "Shizuku" : "Root";
    }

    private String accessWaitingLabel() {
        if (!isAdbEdition()) {
            return rootCheckAttempted ? "Root 未授权" : "点击 ROOT 检测";
        }
        if (loading) {
            return "正在检测 Shizuku…";
        }
        if (!shizukuServiceAlive) {
            return "Shizuku 未运行";
        }
        return shizukuPermissionPending ? "等待 Shizuku 授权…" : "等待 Shizuku 授权";
    }

    private String accessRequiredLabel() {
        return "需要 " + accessName() + " 权限";
    }

    private String accessUnavailableTitle() {
        if (!isAdbEdition()) {
            return rootCheckAttempted ? "Root 未授权" : "未检测 Root";
        }
        return shizukuServiceAlive ? "Shizuku 未授权" : "未检测到 Shizuku";
    }

    private String accessUnavailableMessage() {
        if (isAdbEdition()) {
            if (shizukuServiceAlive) {
                return "请在 Shizuku 的授权弹窗里允许「大肥鱼卸载」，然后刷新重试。";
            }
            return "请先安装 Shizuku，并通过无线调试或电脑 ADB 启动它，保持 Shizuku 在后台运行，再回来刷新授权。";
        }
        return "请点击标题旁的 ROOT 按钮检测 Root 权限，并在 Root 管理器里允许「大肥鱼卸载」使用 su。";
    }

    private void detectRootManually() {
        if (isAdbEdition() || loading) {
            return;
        }
        loading = true;
        if (heroSubtitle != null) {
            heroSubtitle.setText("正在检测 Root 权限…");
        }
        if (rootButton != null) {
            rootButton.setEnabled(false);
        }
        final int seq = ++loadSeq;
        new Thread(new Runnable() {
            @Override
            public void run() {
                final ShellResult r = exec("su", "-c", "id");
                final boolean ok = r.code == 0 && r.output.contains("uid=0");
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (seq != loadSeq || isFinishing()) {
                            return;
                        }
                        rootCheckAttempted = true;
                        if (rootButton != null) {
                            rootButton.setEnabled(true);
                        }
                        if (ok) {
                            rootOk = true;
                            accessMode = ACCESS_ROOT;
                            Toast.makeText(MainActivity.this, "Root 已授权", Toast.LENGTH_SHORT).show();
                            refreshAll();
                        } else {
                            rootOk = false;
                            accessMode = ACCESS_NONE;
                            loading = false;
                            updateHero();
                            updateUserUi();
                            rebuildApps();
                            showMessageDialog("Root 未授权",
                                    "没能取得 Root 权限。请在 Root 管理器中允许「大肥鱼卸载」使用 su，然后再点一次标题旁的 ROOT 按钮。");
                        }
                    }
                });
            }
        }, "root-detect").start();
    }

    private void updateUserUi() {
        if (user0Row == null) {
            return;
        }
        String sub0 = rootOk ? ("已安装 " + installed0.size() + " 个应用") : accessWaitingLabel();
        styleUserRow(user0Row, 0, 24, 4, sub0);
        String sub999;
        if (user999Exists) {
            sub999 = "已安装 " + installed999.size() + " 个应用";
        } else {
            sub999 = "未检测到用户 999，先到系统的「应用双开」里开启任意应用";
        }
        if (!rootOk) {
            sub999 = accessWaitingLabel();
        }
        styleUserRow(user999Row, 999, 4, 24, sub999);
    }

    private void styleUserRow(UserRow ur, int user, float top, float bottom, String subtitle) {
        boolean selected = currentUser == user;
        ur.subtitle.setText(subtitle);
        ur.subtitle.setTextColor(COLOR_VARIANT);
        ur.row.setBackground(ripple(selected ? COLOR_SEL : COLOR_CARD, top, bottom, COLOR_CARD_PRESS));
        ur.title.setTextColor(selected ? COLOR_PRIMARY : (user == 999 && !user999Exists ? COLOR_DISABLED : COLOR_ON_SURFACE));
        boolean iconActive = user == 0 || user999Exists;
        ur.icon.setColorFilter(selected ? COLOR_PRIMARY : (iconActive ? COLOR_PRIMARY : 0xFF9AA3AD));

        GradientDrawable radioBg = new GradientDrawable();
        radioBg.setShape(GradientDrawable.OVAL);
        if (selected) {
            radioBg.setColor(COLOR_PRIMARY);
            ur.radio.setImageResource(R.drawable.ic_check);
            ur.radio.setColorFilter(COLOR_ON_PRIMARY);
        } else {
            radioBg.setColor(Color.TRANSPARENT);
            radioBg.setStroke(dp(1), Color.parseColor("#B9BFC9"));
            ur.radio.setImageDrawable(null);
        }
        ur.radio.setBackground(radioBg);
    }

    private void updateHero() {
        if (heroSubtitle == null) {
            return;
        }
        if (!rootOk) {
            if (isAdbEdition()) {
                if (shizukuServiceAlive) {
                    heroSubtitle.setText(shizukuPermissionPending
                            ? "等待 Shizuku 授权 · 请在弹窗中点击允许"
                            : "Shizuku 未授权 · 点击此处或刷新重试授权");
                } else {
                    heroSubtitle.setText("未检测到 Shizuku · 请先启动 Shizuku 服务");
                }
            } else {
                heroSubtitle.setText(rootCheckAttempted
                        ? "Root 未授权 · 点击 ROOT 按钮重新检测"
                        : "点击标题旁的 ROOT 按钮检测权限");
            }
            return;
        }
        if (loading) {
            return;
        }
        if (currentUser == 999 && !user999Exists) {
            heroSubtitle.setText(accessName() + " 已授权 · 未检测到用户 999（先在系统「应用双开」里开启）");
            return;
        }
        heroSubtitle.setText(accessName() + " 已授权 · 当前操作用户 " + currentUser
                + (currentUser == 0 ? "（主空间）" : "（双开空间）"));
    }

    private void refreshAll() {
        if (!isAdbEdition() && !rootOk) {
            loading = false;
            updateHero();
            updateUserUi();
            rebuildApps();
            return;
        }
        loading = true;
        if (heroSubtitle != null) {
            if (rootOk) {
                heroSubtitle.setText("正在读取应用列表…");
            } else {
                heroSubtitle.setText(isAdbEdition() ? "正在检测 Shizuku 授权…" : "正在检测 Root 权限…");
            }
        }
        if (shownApps.isEmpty() && emptyText != null) {
            emptyText.setText("正在读取应用…");
            emptyText.setVisibility(View.VISIBLE);
        }
        final int seq = ++loadSeq;
        final Map<String, AppMeta> oldMeta = new HashMap<>(metaMap);
        if (isAdbEdition()) {
            refreshWithShizuku(seq, oldMeta);
            return;
        }
        startSnapshotLoad(seq, oldMeta, ACCESS_ROOT);
    }

    private void refreshWithShizuku(final int seq, final Map<String, AppMeta> oldMeta) {
        boolean alive = false;
        try {
            alive = Shizuku.pingBinder();
        } catch (Throwable ignored) {
        }
        shizukuServiceAlive = alive;
        if (!alive) {
            shizukuPermissionPending = false;
            loading = false;
            rootOk = false;
            accessMode = ACCESS_NONE;
            updateHero();
            updateUserUi();
            rebuildApps();
            return;
        }
        boolean granted = false;
        try {
            granted = Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable ignored) {
        }
        if (!granted) {
            loading = false;
            rootOk = false;
            accessMode = ACCESS_NONE;
            if (!shizukuPermissionPending) {
                shizukuPermissionPending = true;
                try {
                    Shizuku.requestPermission(SHIZUKU_PERMISSION_REQUEST);
                } catch (Throwable t) {
                    shizukuPermissionPending = false;
                    Toast.makeText(this, "请求 Shizuku 授权失败", Toast.LENGTH_SHORT).show();
                }
            }
            updateHero();
            updateUserUi();
            rebuildApps();
            return;
        }
        shizukuPermissionPending = false;
        startSnapshotLoad(seq, oldMeta, ACCESS_SHIZUKU);
    }

    private void startSnapshotLoad(final int seq, final Map<String, AppMeta> oldMeta,
                                   final int mode) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                ShellResult r = execWithMode(mode, DUMP_CMD);
                Map<String, String> sec = splitSections(r.output);
                String head = sec.get("HEAD") == null ? "" : sec.get("HEAD");
                boolean ok = mode == ACCESS_SHIZUKU
                        ? head.contains("uid=") && r.output.contains("__USERS__")
                            && r.output.contains("__P0D__")
                        : head.contains("uid=0");

                Map<Integer, String> users = parseUsers(sec.get("USERS"));
                Set<String> p0 = parsePackages(sec.get("P0"));
                Set<String> p0u = parsePackages(sec.get("P0U"));
                Set<String> p0d = parsePackages(sec.get("P0D"));
                Set<String> p999 = parsePackages(sec.get("P999"));
                Set<String> p999u = parsePackages(sec.get("P999U"));
                Set<String> p999d = parsePackages(sec.get("P999D"));
                boolean has999 = users.containsKey(999) || !p999.isEmpty();

                Map<String, AppMeta> meta = new HashMap<>();
                if (ok) {
                    Set<String> all = new HashSet<>();
                    all.addAll(p0);
                    all.addAll(p0u);
                    all.addAll(p999);
                    all.addAll(p999u);
                    all.remove(getPackageName());
                    meta = buildMeta(all, oldMeta);
                }

                final Snapshot s = new Snapshot(
                        ok, ok ? mode : ACCESS_NONE, users, p0, p0u, p0d,
                        p999, p999u, p999d, has999, meta);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (seq != loadSeq || isFinishing()) {
                            return;
                        }
                        applySnapshot(s);
                    }
                });
            }
        }, "refresh-" + (mode == ACCESS_SHIZUKU ? "adb" : "root")).start();
    }

    private void applySnapshot(Snapshot s) {
        rootOk = s.rootOk;
        accessMode = s.accessMode;
        userNames.clear();
        userNames.putAll(s.users);
        installed0.clear();
        installed0.addAll(s.p0);
        ever0.clear();
        ever0.addAll(s.p0u);
        disabled0.clear();
        disabled0.addAll(s.p0d);
        installed999.clear();
        installed999.addAll(s.p999);
        ever999.clear();
        ever999.addAll(s.p999u);
        disabled999.clear();
        disabled999.addAll(s.p999d);
        metaMap.clear();
        metaMap.putAll(s.meta);
        user999Exists = s.has999;
        loading = false;
        updateHero();
        updateUserUi();
        rebuildApps();
    }

    private Map<String, AppMeta> buildMeta(Set<String> pkgs, Map<String, AppMeta> old) {
        Map<String, AppMeta> out = new HashMap<>();
        PackageManager pm = getPackageManager();
        Map<String, ApplicationInfo> byPkg = new HashMap<>();
        try {
            List<ApplicationInfo> infos = pm.getInstalledApplications(
                    PackageManager.MATCH_UNINSTALLED_PACKAGES);
            for (ApplicationInfo ai : infos) {
                if (ai != null) {
                    byPkg.put(ai.packageName, ai);
                }
            }
        } catch (Throwable ignored) {
        }

        Drawable fallback = defaultIcon;
        for (String pkg : pkgs) {
            ApplicationInfo ai = byPkg.get(pkg);
            if (ai == null) {
                try {
                    ai = pm.getApplicationInfo(pkg, PackageManager.MATCH_UNINSTALLED_PACKAGES);
                } catch (Throwable ignored) {
                }
            }
            AppMeta oldMeta = old.get(pkg);
            if (ai == null) {
                out.put(pkg, oldMeta != null ? oldMeta
                        : new AppMeta(pkg, pkg, fallback, false, ""));
                continue;
            }
            String label = null;
            Drawable icon = null;
            try {
                CharSequence cs = pm.getApplicationLabel(ai);
                if (cs != null) {
                    label = cs.toString();
                }
            } catch (Throwable ignored) {
            }
            try {
                icon = pm.getApplicationIcon(ai);
            } catch (Throwable ignored) {
            }
            if (label == null || label.equals(pkg)) {
                if (oldMeta != null && oldMeta.label != null && !oldMeta.label.equals(pkg)) {
                    label = oldMeta.label;
                } else {
                    label = pkg;
                }
            }
            if (icon == null && oldMeta != null) {
                icon = oldMeta.icon;
            }
            if (icon == null) {
                icon = fallback;
            }
            String version = null;
            try {
                PackageInfo pi = pm.getPackageInfo(pkg, PackageManager.MATCH_UNINSTALLED_PACKAGES);
                if (pi != null && pi.versionName != null) {
                    version = pi.versionName.trim();
                }
            } catch (Throwable ignored) {
            }
            if ((version == null || version.isEmpty()) && oldMeta != null) {
                version = oldMeta.version;
            }
            if (version == null) {
                version = "";
            }
            boolean system = (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            out.put(pkg, new AppMeta(pkg, label, icon, system, version));
        }
        return out;
    }

    private void rebuildApps() {
        allApps.clear();
        if (!rootOk) {
            applyFilter();
            return;
        }
        boolean user999Active = currentUser == 999;
        Set<String> installed = user999Active ? installed999 : installed0;
        Set<String> ever = user999Active ? ever999 : ever0;
        String self = getPackageName();
        for (String pkg : installed) {
            if (self.equals(pkg)) {
                continue;
            }
            allApps.add(makeAppItem(pkg, true));
        }
        for (String pkg : ever) {
            if (self.equals(pkg) || installed.contains(pkg)) {
                continue;
            }
            allApps.add(makeAppItem(pkg, false));
        }
        final java.text.Collator collator = java.text.Collator.getInstance(Locale.CHINA);
        Collections.sort(allApps, new Comparator<AppItem>() {
            @Override
            public int compare(AppItem a, AppItem b) {
                if (a.installed != b.installed) {
                    return a.installed ? -1 : 1;
                }
                int c = collator.compare(a.label, b.label);
                return c != 0 ? c : a.pkg.compareTo(b.pkg);
            }
        });
        applyFilter();
    }

    private AppItem makeAppItem(String pkg, boolean installed) {
        AppMeta meta = metaMap.get(pkg);
        if (meta == null) {
            meta = new AppMeta(pkg, pkg, defaultIcon, false, "");
        }
        boolean disabled = installed && (currentUser == 999 ? disabled999 : disabled0).contains(pkg);
        return new AppItem(meta.label, pkg, meta.system, installed, disabled, meta.icon, meta.version);
    }

    private void applyFilter() {
        if (searchBox == null) {
            return;
        }
        String q = searchBox.getText().toString().trim().toLowerCase(Locale.ROOT);
        shownApps.clear();
        int installedCount = 0;
        int retainedCount = 0;
        for (AppItem it : allApps) {
            if (it.installed) {
                installedCount++;
            } else {
                retainedCount++;
            }
            if (hideSystem && it.system) {
                continue;
            }
            if (onlyUninstalled && it.installed) {
                continue;
            }
            if (!q.isEmpty()
                    && !it.label.toLowerCase(Locale.ROOT).contains(q)
                    && !it.pkg.toLowerCase(Locale.ROOT).contains(q)) {
                continue;
            }
            shownApps.add(it);
        }

        if (loading) {
            countView.setText("读取中…");
        } else if (!rootOk) {
            countView.setText(accessWaitingLabel());
        } else if (currentUser == 999 && !user999Exists) {
            countView.setText("用户 999 未启用");
        } else {
            countView.setText("已安装 " + installedCount + " · 数据保留 "
                    + retainedCount + " · 显示 " + shownApps.size());
        }

        if (shownApps.isEmpty()) {
            emptyText.setVisibility(View.VISIBLE);
            if (loading) {
                emptyText.setText("正在读取应用…");
            } else if (!rootOk) {
                if (isAdbEdition()) {
                    if (!shizukuServiceAlive) {
                        emptyText.setText("未检测到 Shizuku\n请先安装并启动 Shizuku 服务，然后点击应用区域右上角的刷新按钮");
                    } else if (shizukuPermissionPending) {
                        emptyText.setText("等待 Shizuku 授权\n请在弹窗中点击「允许」");
                    } else {
                        emptyText.setText("Shizuku 未授权\n点击刷新按钮重新请求授权");
                    }
                } else {
                    emptyText.setText(rootCheckAttempted
                            ? "Root 未授权\n请允许 su 后点击标题旁的 ROOT 按钮重新检测"
                            : "尚未检测 Root\n点击标题旁的 ROOT 按钮检测权限");
                }
            } else if (currentUser == 999 && !user999Exists) {
                emptyText.setText("未检测到用户 999\n先在系统中的「应用双开」里开启任意应用再刷新");
            } else if (allApps.isEmpty()) {
                emptyText.setText("当前用户下没有可显示的应用");
            } else {
                emptyText.setText("没有找到匹配的应用");
            }
        } else {
            emptyText.setVisibility(View.GONE);
        }

        if (adapter != null) {
            adapter.notifyDataSetChanged();
        }
    }

    private void onAppClicked(AppItem item) {
        if (!item.installed) {
            showUninstalledDialog(item);
            return;
        }
        if (!rootOk) {
            showMessageDialog(accessUnavailableTitle(), accessUnavailableMessage());
            return;
        }
        showActionSheet(item);
    }

    private void showUninstalledDialog(final AppItem item) {
        final Dialog dialog = makeDialog();
        LinearLayout panel = dialogPanel();
        panel.addView(titleView("已卸载 · 数据保留"));

        boolean isSystem = item.system;
        String msg = "应用：" + item.label + "\n包名：" + item.pkg
                + (versionLabel(item.version).isEmpty() ? "" : "\n版本：" + versionLabel(item.version))
                + "\n用户：" + currentUser + "（" + (currentUser == 0 ? "主空间" : "双开空间") + "）"
                + "\n\nAPK 已从该用户卸载，数据仍保留在：\n/data/user/"
                + currentUser + "/" + item.pkg + "\n\n"
                + (isSystem
                    ? "这是系统预装软件，可点列表右侧的「找回」按钮恢复到用户 " + currentUser + "。"
                    : "这不是系统预装软件，无法用「找回」恢复；重新安装同签名版本的 APK 可以恢复原数据。");
        TextView text = messageView(msg);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.topMargin = dp(10);
        panel.addView(text, mlp);

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setGravity(Gravity.END);

        TextView ok = pill("好的", COLOR_PRIMARY, COLOR_ON_PRIMARY);
        ok.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        buttons.addView(ok, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = dp(16);
        panel.addView(buttons, blp);
        showCenteredDialog(dialog, panel);
    }

    private void confirmRestore(final AppItem item) {
        if (!rootOk) {
            showMessageDialog(accessUnavailableTitle(), accessUnavailableMessage());
            return;
        }
        final int user = currentUser;
        String msg = "应用：" + item.label + "\n包名：" + item.pkg + "\n用户：" + user + "\n\n"
                + "将尝试把这个系统预装软件恢复到用户 " + user + "：\n"
                + "pm unhide --user " + user + " " + item.pkg + "\n"
                + "pm install-existing --user " + user + " " + item.pkg + "\n"
                + "pm enable --user " + user + " " + item.pkg + "\n\n"
                + "APK 必须仍在设备上，否则会失败。";
        showConfirmDialog("找回应用", msg, "确认找回", false, new Runnable() {
            @Override
            public void run() {
                doRestore(item);
            }
        });
    }

    private void doRestore(final AppItem item) {
        final int user = currentUser;
        final String p = item.pkg;
        final int mode = accessMode;
        if (!p.matches("[A-Za-z0-9._]+")) {
            showMessageDialog("包名异常", p);
            return;
        }
        final String shownCmd = "pm unhide --user " + user + " " + p + "\n"
                + "pm install-existing --user " + user + " " + p + "\n"
                + "pm enable --user " + user + " " + p;
        final String script = "pm unhide --user " + user + " '" + p + "' 2>&1; "
                + "pm install-existing --user " + user + " '" + p + "' 2>&1; "
                + "pm enable --user " + user + " '" + p + "' 2>&1; "
                + "if [ -n \"$(pm path --user " + user + " '" + p
                + "' 2>/dev/null)\" ]; then echo '__RESULT_OK__'; else echo '__RESULT_FAIL__'; fi";
        Toast.makeText(this, "正在找回…", Toast.LENGTH_SHORT).show();
        new Thread(new Runnable() {
            @Override
            public void run() {
                final ShellResult r = execWithMode(mode, script);
                final boolean ok = r.output.contains("__RESULT_OK__");
                final String output = r.output
                        .replace("__RESULT_OK__", "校验结果：已安装")
                        .replace("__RESULT_FAIL__", "校验结果：未安装");
                final String summary = "应用：" + item.label + "\n包名：" + item.pkg
                        + "\n用户：" + user + "\n\n命令：\n" + shownCmd;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing()) {
                            return;
                        }
                        showResultDialog(ok ? "找回完成" : "找回失败", summary, output);
                        refreshAll();
                    }
                });
            }
        }, "restore-app").start();
    }

    private void showActionSheet(final AppItem item) {
        final Dialog dialog = makeDialog();
        final LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(shape(COLOR_SHEET, 28, 0));
        root.setPadding(dp(16), dp(8), dp(16), dp(18));

        View handle = new View(this);
        handle.setBackground(shape(Color.parseColor("#D6CDDB"), 999));
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(dp(36), dp(4));
        hlp.gravity = Gravity.CENTER_HORIZONTAL;
        root.addView(handle, hlp);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, dp(14), 0, dp(12));

        ImageView icon = new ImageView(this);
        icon.setImageDrawable(item.icon != null ? item.icon : defaultIcon);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(44), dp(44));
        ilp.setMarginEnd(dp(12));
        header.addView(icon, ilp);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView name = new TextView(this);
        name.setText(item.label);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        name.setTypeface(medium());
        name.setTextColor(COLOR_ON_SURFACE);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        name.setIncludeFontPadding(false);
        col.addView(name);

        TextView pkg = new TextView(this);
        pkg.setText(item.pkg);
        pkg.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        pkg.setTextColor(COLOR_VARIANT);
        pkg.setSingleLine(true);
        pkg.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.topMargin = dp(3);
        col.addView(pkg, plp);

        TextView meta = new TextView(this);
        String version = versionLabel(item.version);
        meta.setText((version.isEmpty() ? "" : "版本 " + version + "  ·  ")
                + "用户 " + currentUser + (item.system ? "  ·  系统应用" : ""));
        meta.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        meta.setTextColor(COLOR_MUTED);
        meta.setSingleLine(true);
        meta.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.topMargin = dp(2);
        col.addView(meta, mlp);
        header.addView(col, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        final boolean canUninstall = rootOk && item.installed;
        final boolean canClone = rootOk && user999Exists
                && installed0.contains(item.pkg) && !installed999.contains(item.pkg);

        String keepSub = canUninstall
                ? "移除 APK，保留用户 " + currentUser + " 的数据"
                : accessRequiredLabel();
        String clearSub = canUninstall
                ? "移除 APK，并清除用户 " + currentUser + " 的数据"
                : accessRequiredLabel();
        String cloneSub;
        if (!rootOk) {
            cloneSub = accessRequiredLabel();
        } else if (!user999Exists) {
            cloneSub = "未检测到用户 999，先在系统「应用双开」里开启任意应用";
        } else if (installed999.contains(item.pkg)) {
            cloneSub = "已安装在用户 999";
        } else if (!installed0.contains(item.pkg)) {
            cloneSub = "用户 0 中没有该应用的安装包";
        } else {
            cloneSub = "安装到用户 999（XSpace），主空间不受影响";
        }

        addActionRow(root, R.drawable.ic_archive, COLOR_PRIMARY,
                "保留数据卸载", keepSub, canUninstall, 24, 4, 0,
                new Runnable() {
                    @Override
                    public void run() {
                        dialog.dismiss();
                        confirmUninstall(item, true);
                    }
                });
        addActionRow(root, R.drawable.ic_delete, COLOR_RED,
                "不保留数据卸载", clearSub, canUninstall, 4, 4, 2,
                new Runnable() {
                    @Override
                    public void run() {
                        dialog.dismiss();
                        confirmUninstall(item, false);
                    }
                });
        final boolean isDisabled = item.disabled;
        String freezeTitle = isDisabled ? "启用应用" : "冻结应用";
        String freezeSub = canUninstall
                ? (isDisabled
                    ? "重新启用用户 " + currentUser + " 下的应用"
                    : "停用用户 " + currentUser + " 下的应用，数据保留")
                : accessRequiredLabel();
        addActionRow(root, isDisabled ? R.drawable.ic_lock_open : R.drawable.ic_lock,
                COLOR_PRIMARY, freezeTitle, freezeSub, canUninstall, 4, 4, 2,
                new Runnable() {
                    @Override
                    public void run() {
                        dialog.dismiss();
                        int user = currentUser;
                        String shownCmd;
                        String cmd;
                        if (isDisabled) {
                            shownCmd = "pm enable --user " + user + " " + item.pkg;
                            cmd = "pm enable --user " + user + " '" + item.pkg + "'";
                        } else {
                            shownCmd = "pm disable-user --user " + user + " " + item.pkg;
                            cmd = "pm disable-user --user " + user + " '" + item.pkg + "'";
                        }
                        String summary = "应用：" + item.label + "\n包名：" + item.pkg
                                + "\n用户：" + user + (isDisabled ? "（启用）" : "（冻结）");
                        runRootAction(summary, shownCmd, cmd, false);
                    }
                });

        addActionRow(root, R.drawable.ic_content_copy, COLOR_PRIMARY,
                "双开", cloneSub, canClone, 4, 4, 2,
                new Runnable() {
                    @Override
                    public void run() {
                        dialog.dismiss();
                        final String shownCmd = "pm install-existing --user 999 " + item.pkg;
                        final String cmd = "pm install-existing --user 999 '" + item.pkg + "'";
                        String summary = "应用：" + item.label + "\n包名：" + item.pkg
                                + "\n目标：用户 999（双开空间）";
                        runRootAction(summary, shownCmd, cmd, false);
                    }
                });

        addActionRow(root, R.drawable.ic_info, COLOR_PRIMARY,
                "应用管理", "跳转到系统的「应用信息」页面", true, 4, 4, 2,
                new Runnable() {
                    @Override
                    public void run() {
                        dialog.dismiss();
                        openAppInfo(item.pkg);
                    }
                });

        addActionRow(root, R.drawable.ic_folder, COLOR_PRIMARY,
                "MT 管理器", "默认 bin.mt.plus，备用 canary", true, 4, 4, 2,
                new Runnable() {
                    @Override
                    public void run() {
                        dialog.dismiss();
                        openMtManager();
                    }
                });

        addActionRow(root, R.drawable.ic_storefront, COLOR_PRIMARY,
                "Play 商店", "在 Google Play 中查看这个应用", true, 4, 24, 2,
                new Runnable() {
                    @Override
                    public void run() {
                        dialog.dismiss();
                        openPlayStore(item.pkg);
                    }
                });

        TextView cancel = pill("取消", COLOR_SEL, COLOR_PRIMARY);
        cancel.setGravity(Gravity.CENTER);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
        clp.topMargin = dp(14);
        root.addView(cancel, clp);

        showBottomSheetDialog(dialog, root);
    }

    private void addActionRow(LinearLayout parent, int iconRes, int iconColor,
                              String title, String subtitle, boolean enabled,
                              float top, float bottom, int topMarginDp,
                              final Runnable action) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(14), dp(12), dp(14));
        row.setMinimumHeight(dp(72));
        row.setBackground(ripple(COLOR_CARD, top, bottom, COLOR_CARD_PRESS));
        row.setAlpha(enabled ? 1f : 0.45f);

        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        icon.setColorFilter(iconColor);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(24), dp(24));
        ilp.setMarginEnd(dp(14));
        row.addView(icon, ilp);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView titleView = new TextView(this);
        titleView.setText(title);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        titleView.setTypeface(medium());
        titleView.setTextColor(COLOR_ON_SURFACE);
        titleView.setIncludeFontPadding(false);
        col.addView(titleView);

        TextView subView = new TextView(this);
        subView.setText(subtitle);
        subView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        subView.setTextColor(COLOR_VARIANT);
        subView.setLineSpacing(dp(1), 1f);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = dp(3);
        col.addView(subView, slp);
        row.addView(col, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        ImageView chevron = new ImageView(this);
        chevron.setImageResource(R.drawable.ic_chevron_right);
        chevron.setColorFilter(COLOR_MUTED);
        chevron.setVisibility(enabled ? View.VISIBLE : View.INVISIBLE);
        LinearLayout.LayoutParams chlp = new LinearLayout.LayoutParams(dp(22), dp(22));
        chlp.setMarginStart(dp(6));
        row.addView(chevron, chlp);

        if (enabled) {
            row.setClickable(true);
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    action.run();
                }
            });
        }

        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = dp(topMarginDp);
        parent.addView(row, rlp);
    }

    private void confirmUninstall(final AppItem item, final boolean keepData) {
        final int user = currentUser;
        final String shownCmd = "pm uninstall " + (keepData ? "-k " : "")
                + "--user " + user + " " + item.pkg;
        final String cmd = "pm uninstall " + (keepData ? "-k " : "")
                + "--user " + user + " '" + item.pkg + "'";
        String userText = user == 0 ? "0（主空间）" : "999（双开空间）";
        String msg = "应用：" + item.label + "\n包名：" + item.pkg
                + "\n用户：" + userText + "\n\n将执行：\n" + shownCmd + "\n\n"
                + (keepData
                    ? "APK 会被移除，用户 " + user + " 的数据保留在 /data/user/" + user
                        + "/" + item.pkg + "；重新安装同签名版本即可恢复。"
                    : "APK 与用户 " + user + " 的数据都会被清除，重新安装后无法恢复原数据。");
        final String summary = "应用：" + item.label + "\n包名：" + item.pkg + "\n用户：" + userText;
        showConfirmDialog(keepData ? "保留数据卸载" : "不保留数据卸载", msg,
                keepData ? "卸载并保留数据" : "卸载并清除数据", !keepData,
                new Runnable() {
                    @Override
                    public void run() {
                        runRootAction(summary, shownCmd, cmd, true);
                    }
                });
    }

    private void runRootAction(final String summary, final String shownCmd,
                               final String cmd, final boolean isUninstall) {
        final int mode = accessMode;
        Toast.makeText(this, "正在执行…", Toast.LENGTH_SHORT).show();
        new Thread(new Runnable() {
            @Override
            public void run() {
                final ShellResult r = execWithMode(mode, cmd);
                boolean ok;
                if (isUninstall) {
                    ok = r.output.contains("Success");
                } else {
                    ok = r.code == 0
                            && !r.output.contains("Error")
                            && !r.output.contains("Failure")
                            && !r.output.contains("Exception");
                }
                final boolean success = ok;
                final String message = summary + "\n\n命令：\n" + shownCmd;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing()) {
                            return;
                        }
                        showResultDialog(success ? "已完成" : "执行结果",
                                message, r.output + (r.code == 0 ? "" : "\n(exit " + r.code + ")"));
                        refreshAll();
                    }
                });
            }
        }, "privileged-action").start();
    }

    private void showInfoDialog() {
        String msg = "大肥鱼卸载\n\n"
                + "保留数据卸载：pm uninstall -k --user <用户> <包名>\n"
                + "不保留数据卸载：pm uninstall --user <用户> <包名>\n"
                + "冻结应用：pm disable-user --user <用户> <包名>\n"
                + "启用应用：pm enable --user <用户> <包名>\n"
                + "双开：pm install-existing --user 999 <包名>\n\n"
                + "已卸载列表里的系统预装应用，行右侧有「找回」按钮，确认后会执行 pm unhide + pm install-existing + pm enable。\n\n"
                + "点击应用后可以选择以上操作。切换「用户 0 / 用户 999」后，应用列表与卸载操作都会作用于该用户。\n\n"
                + "右下角的调色盘按钮可以换主题：莫奈、青玉绿、藕荷紫等 13 套配色。\n\n"
                + "双开依赖系统已创建用户 999（如 XSpace / Multi-App）。如果没有该用户，先在系统「应用双开」里开启任意应用，再回来刷新。\n\n"
                + (isAdbEdition()
                    ? "Shizuku：" + (rootOk ? "已授权（通过 ADB 权限执行）" : "未授权或未运行")
                    : "Root：" + (rootOk ? "已授权" : "未授权"))
                + "\n用户 999：" + (user999Exists ? "已就绪" : "未检测到");
        if (isAdbEdition()) {
            msg += "\n\nADB 版通过 Shizuku 执行命令，不需要 Root。请先启动 Shizuku 服务并在授权弹窗里允许本应用。";
        }
        showMessageDialog("使用说明", msg);
    }

    private Dialog makeDialog() {
        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        return dialog;
    }

    private LinearLayout dialogPanel() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(22), dp(22), dp(22), dp(18));
        panel.setBackground(shape(COLOR_DIALOG, 28));
        return panel;
    }

    private TextView titleView(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        tv.setTypeface(medium());
        tv.setTextColor(COLOR_ON_SURFACE);
        tv.setIncludeFontPadding(false);
        tv.setLineSpacing(dp(2), 1f);
        return tv;
    }

    private TextView messageView(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        tv.setTextColor(COLOR_VARIANT);
        tv.setLineSpacing(dp(2), 1f);
        return tv;
    }

    private void showMessageDialog(String title, String message) {
        final Dialog dialog = makeDialog();
        LinearLayout panel = dialogPanel();
        panel.addView(titleView(title));
        TextView msg = messageView(message);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.topMargin = dp(10);
        panel.addView(msg, mlp);

        TextView ok = pill("好的", COLOR_PRIMARY, COLOR_ON_PRIMARY);
        ok.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.gravity = Gravity.END;
        blp.topMargin = dp(16);
        panel.addView(ok, blp);
        showCenteredDialog(dialog, panel);
    }

    private void showConfirmDialog(String title, String message, String confirmLabel,
                                   boolean danger, final Runnable onConfirm) {
        final Dialog dialog = makeDialog();
        LinearLayout panel = dialogPanel();
        panel.addView(titleView(title));
        TextView msg = messageView(message);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.topMargin = dp(10);
        panel.addView(msg, mlp);

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setGravity(Gravity.END);

        TextView cancel = pill("取消", COLOR_SEL, COLOR_PRIMARY);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.setMarginEnd(dp(8));
        buttons.addView(cancel, clp);

        TextView ok = pill(confirmLabel, danger ? COLOR_RED : COLOR_PRIMARY, danger ? Color.WHITE : COLOR_ON_PRIMARY);
        ok.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                onConfirm.run();
            }
        });
        buttons.addView(ok, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = dp(16);
        panel.addView(buttons, blp);
        showCenteredDialog(dialog, panel);
    }

    private void showResultDialog(String title, String summary, String output) {
        final Dialog dialog = makeDialog();
        LinearLayout panel = dialogPanel();
        panel.addView(titleView(title));

        TextView msg = messageView(summary);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.topMargin = dp(10);
        panel.addView(msg, mlp);

        TextView out = new TextView(this);
        out.setText(output == null || output.isEmpty() ? "(无输出)" : output);
        out.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        out.setTypeface(Typeface.MONOSPACE);
        out.setTextColor(COLOR_ON_SURFACE);
        out.setBackground(shape(COLOR_CARD, 16));
        out.setPadding(dp(12), dp(10), dp(12), dp(10));
        out.setTextIsSelectable(true);
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        olp.topMargin = dp(12);
        panel.addView(out, olp);

        TextView ok = pill("好的", COLOR_PRIMARY, COLOR_ON_PRIMARY);
        ok.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.gravity = Gravity.END;
        blp.topMargin = dp(16);
        panel.addView(ok, blp);
        showCenteredDialog(dialog, panel);
    }

    private void showCenteredDialog(Dialog dialog, View content) {
        dialog.setContentView(content);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int width = Math.min(getResources().getDisplayMetrics().widthPixels - dp(48), dp(420));
            window.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setGravity(Gravity.CENTER);
            WindowManager.LayoutParams lp = window.getAttributes();
            lp.dimAmount = 0.35f;
            window.setAttributes(lp);
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        }
        dialog.setCanceledOnTouchOutside(true);
        dialog.show();
    }

    private void showBottomSheetDialog(Dialog dialog, View content) {
        dialog.setContentView(content);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setLayout(WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.WRAP_CONTENT);
            window.setGravity(Gravity.BOTTOM);
            WindowManager.LayoutParams lp = window.getAttributes();
            lp.dimAmount = 0.4f;
            window.setAttributes(lp);
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        }
        dialog.setCanceledOnTouchOutside(true);
        dialog.show();
    }

    private TextView pill(String text, int bg, int fg) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        tv.setTypeface(medium());
        tv.setGravity(Gravity.CENTER);
        tv.setTextColor(fg);
        tv.setPadding(dp(18), dp(11), dp(18), dp(11));
        int rippleColor = (bg == COLOR_PRIMARY || bg == COLOR_RED)
                ? 0x33FFFFFF : withAlpha(COLOR_PRIMARY, 0x22);
        tv.setBackground(pillRipple(bg, rippleColor));
        tv.setClickable(true);
        tv.setFocusable(true);
        return tv;
    }

    private static ShellResult exec(String... argv) {
        Process p = null;
        try {
            ProcessBuilder pb = new ProcessBuilder(argv);
            pb.redirectErrorStream(true);
            p = pb.start();
            StringBuilder sb = new StringBuilder();
            BufferedReader br = new BufferedReader(
                    new InputStreamReader(p.getInputStream(), "UTF-8"));
            String line;
            while ((line = br.readLine()) != null) {
                if (sb.length() > 0) {
                    sb.append('\n');
                }
                sb.append(line);
            }
            br.close();
            int code = p.waitFor();
            return new ShellResult(code, sb.toString().trim());
        } catch (Exception e) {
            return new ShellResult(-1, e.toString());
        } finally {
            if (p != null) {
                p.destroy();
            }
        }
    }

    private static ShellResult execWithMode(int mode, String cmd) {
        if (mode == ACCESS_SHIZUKU) {
            return execShizuku(cmd);
        }
        return exec("su", "-c", cmd);
    }

    /**
     * 通过 Shizuku 的 ADB shell 身份执行命令，不经过 su。
     */
    private static ShellResult execShizuku(String cmd) {
        IRemoteProcess proc = null;
        try {
            if (!Shizuku.pingBinder()) {
                return new ShellResult(-1, "Shizuku 服务未运行");
            }
            if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                return new ShellResult(-1, "Shizuku 未授权");
            }
            IShizukuService service = IShizukuService.Stub.asInterface(
                    new ShizukuBinderWrapper(Shizuku.getBinder()));
            if (service == null) {
                return new ShellResult(-1, "Shizuku 服务不可用");
            }
            proc = service.newProcess(
                    new String[]{"/system/bin/sh", "-c", "{ " + cmd + "\n} 2>&1"},
                    null, null);
            if (proc == null) {
                return new ShellResult(-1, "Shizuku 无法创建 shell 进程");
            }
            InputStream in = new ParcelFileDescriptor.AutoCloseInputStream(proc.getInputStream());
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) != -1) {
                out.write(buf, 0, n);
            }
            in.close();
            int code = proc.waitFor();
            return new ShellResult(code,
                    new String(out.toByteArray(), StandardCharsets.UTF_8).trim());
        } catch (Throwable e) {
            return new ShellResult(-1, e.toString());
        } finally {
            if (proc != null) {
                try {
                    proc.destroy();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private static Map<String, String> splitSections(String output) {
        Map<String, String> sections = new HashMap<>();
        String key = "HEAD";
        StringBuilder sb = new StringBuilder();
        for (String line : output.split("\n")) {
            String t = line.trim();
            if (t.equals("__USERS__") || t.equals("__P0__") || t.equals("__P0U__")
                    || t.equals("__P0D__") || t.equals("__P999__") || t.equals("__P999U__")
                    || t.equals("__P999D__")) {
                sections.put(key, sb.toString());
                key = t.substring(2, t.length() - 2);
                sb.setLength(0);
            } else {
                sb.append(line).append('\n');
            }
        }
        sections.put(key, sb.toString());
        return sections;
    }

    private static Set<String> parsePackages(String section) {
        Set<String> set = new HashSet<>();
        if (section == null) {
            return set;
        }
        for (String line : section.split("\n")) {
            String t = line.trim();
            if (t.startsWith("package:")) {
                String pkg = t.substring(8).trim();
                if (!pkg.isEmpty()) {
                    set.add(pkg);
                }
            }
        }
        return set;
    }

    private static Map<Integer, String> parseUsers(String section) {
        Map<Integer, String> map = new LinkedHashMap<>();
        if (section == null) {
            return map;
        }
        Matcher m = Pattern.compile("UserInfo\\{(\\d+):([^:}]*)").matcher(section);
        while (m.find()) {
            try {
                map.put(Integer.parseInt(m.group(1)), m.group(2));
            } catch (NumberFormatException ignored) {
            }
        }
        return map;
    }

    private void applyPalette(Palette p) {
        COLOR_BG = p.bg;
        COLOR_CARD = p.card;
        COLOR_CARD_PRESS = p.cardPress;
        COLOR_SEL = p.sel;
        COLOR_PRIMARY = p.primary;
        COLOR_ON_PRIMARY = p.onPrimary;
        COLOR_ON_SURFACE = p.onSurface;
        COLOR_VARIANT = p.variant;
        COLOR_MUTED = p.muted;
        COLOR_RED = p.red;
        COLOR_DIALOG = p.dialog;
        COLOR_SHEET = p.sheet;
        COLOR_DISABLED = p.disabled;
    }

    private Palette paletteFor(String key) {
        if (THEME_MONET.equals(key)) {
            return monetPalette();
        }
        if (THEME_JADE.equals(key)) {
            return makePalette(THEME_JADE, "青玉绿", 0xFF147A63, 0xFFFFFFFF, 0xFF72DCC0,
                    0xFFD2F4E8, 0xFFFBFAF7, 0xFFF3F1ED, 0xFF171614, 0xFF716E68,
                    0xFF716E68, 0xFFFFFEFC, 0xFFFFFEFC);
        }
        if (THEME_WISTERIA.equals(key)) {
            return makePalette(THEME_WISTERIA, "藤萝紫", 0xFF7655AD, 0xFFFFFFFF, 0xFFE2C8FF,
                    0xFFECE1FF, 0xFFFBFAF7, 0xFFF3F1ED, 0xFF171614, 0xFF716E68,
                    0xFF716E68, 0xFFFFFEFC, 0xFFFFFEFC);
        }
        if (THEME_SUNSET.equals(key)) {
            return makePalette(THEME_SUNSET, "日落橙", 0xFFFF7043, 0xFF000000, 0xFFFFAB40,
                    0xFFFFE0D6, 0xFFFFF8F2, 0xFFF4ECF7, 0xFF2C1A12, 0xFF8D6E63,
                    0xFF7A818F, 0xFFF7EFF9, 0xFFFBF8FD);
        }
        if (THEME_FOREST.equals(key)) {
            return makePalette(THEME_FOREST, "森林绿", 0xFF2E7D32, 0xFFFFFFFF, 0xFF66BB6A,
                    0xFFE8F5E9, 0xFFF9FBF8, 0xFFF4ECF7, 0xFF1C251C, 0xFF546854,
                    0xFF7A818F, 0xFFF7EFF9, 0xFFFBF8FD);
        }
        if (THEME_PURPLE.equals(key)) {
            return makePalette(THEME_PURPLE, "科技紫", 0xFF7B1FA2, 0xFFFFFFFF, 0xFFBA68C8,
                    0xFFF3E5F5, 0xFFFCF8FD, 0xFFF4ECF7, 0xFF1F1A21, 0xFF5D5B60,
                    0xFF7A818F, 0xFFF7EFF9, 0xFFFBF8FD);
        }
        if (THEME_SAKURA.equals(key)) {
            return makePalette(THEME_SAKURA, "樱雾粉", 0xFFB04A6E, 0xFFFFFFFF, 0xFFF3A7C0,
                    0xFFFFDDE8, 0xFFFFF7FA, 0xFFF7EAF0, 0xFF2A1A20, 0xFF6B5560,
                    0xFF7A6B72, 0xFFFDF2F6, 0xFFFFFAFC);
        }
        if (THEME_INK.equals(key)) {
            return makePalette(THEME_INK, "松烟墨", 0xFF3F4A5A, 0xFFFFFFFF, 0xFFA9B6C9,
                    0xFFE3E8F0, 0xFFF7F8FA, 0xFFECEEF3, 0xFF1B1F24, 0xFF5A626D,
                    0xFF6E7681, 0xFFF0F1F4, 0xFFFAFBFC);
        }
        if (THEME_CRIMSON.equals(key)) {
            return makePalette(THEME_CRIMSON, "赤霞红", 0xFFA8324A, 0xFFFFFFFF, 0xFFF2A6B3,
                    0xFFFFDDE3, 0xFFFFF7F8, 0xFFF7E9EC, 0xFF2B1A1D, 0xFF6D555A,
                    0xFF7D666C, 0xFFFAF0F2, 0xFFFDF8F9);
        }
        if (THEME_LOTUS.equals(key)) {
            return makePalette(THEME_LOTUS, "藕荷紫", 0xFF81639B, 0xFFFFFFFF, 0xFFCDB8E0,
                    0xFFEEE3F7, 0xFFFBF8FE, 0xFFF1E9F6, 0xFF231C28, 0xFF63596B,
                    0xFF776C7F, 0xFFF7F1FB, 0xFFFCF9FE);
        }
        if (THEME_SEASALT.equals(key)) {
            return makePalette(THEME_SEASALT, "海盐蓝", 0xFF3B7EA1, 0xFFFFFFFF, 0xFF9CCFE3,
                    0xFFD9EEF7, 0xFFF7FBFD, 0xFFE8F2F6, 0xFF172126, 0xFF4E6068,
                    0xFF66757C, 0xFFF0F7FA, 0xFFFAFDFE);
        }
        if (THEME_MINT.equals(key)) {
            return makePalette(THEME_MINT, "薄荷青", 0xFF1F8A80, 0xFFFFFFFF, 0xFF8CDDD3,
                    0xFFD5F3EF, 0xFFF6FCFB, 0xFFE7F4F1, 0xFF14211F, 0xFF4D625D,
                    0xFF62756F, 0xFFEFF9F7, 0xFFFAFEFD);
        }
        return makePalette(THEME_OCEAN, "海洋蓝", 0xFF1565C0, 0xFFFFFFFF, 0xFF4FC3F7,
                0xFFE3F2FD, 0xFFF8FBFE, 0xFFF4ECF7, 0xFF1A202C, 0xFF455A64,
                0xFF7A818F, 0xFFF7EFF9, 0xFFFBF8FD);
    }

    private Palette makePalette(String key, String name, int primary, int onPrimary, int secondary,
                                int sel, int bg, int card, int onSurface, int variant, int muted,
                                int dialog, int sheet) {
        return new Palette(key, name, primary, onPrimary, secondary, sel, bg, card, onSurface,
                variant, muted, 0xFFB3261E, dialog, sheet, 0xFF8A8F98, withAlpha(primary, 0x22));
    }

    private Palette monetPalette() {
        if (Build.VERSION.SDK_INT >= 31) {
            try {
                int primary = sysColor(android.R.color.system_accent1_700, 0xFF00668B);
                int secondary = sysColor(android.R.color.system_accent1_200, 0xFF6AD0E8);
                int sel = sysColor(android.R.color.system_accent1_50, 0xFFE0F3FF);
                int bg = sysColor(android.R.color.system_neutral1_10, 0xFFFCFCFF);
                int card = sysColor(android.R.color.system_neutral2_50, 0xFFF4ECF7);
                int onSurface = sysColor(android.R.color.system_neutral1_900, 0xFF1B1D22);
                int variant = sysColor(android.R.color.system_neutral2_600, 0xFF4E5563);
                int muted = sysColor(android.R.color.system_neutral1_500, 0xFF7A818F);
                return new Palette(THEME_MONET, "莫奈", primary, onPrimaryFor(primary),
                        secondary, sel, bg, card, onSurface, variant, muted,
                        0xFFB3261E, blend(card, Color.WHITE, 0.55f),
                        blend(card, Color.WHITE, 0.35f), 0xFF8A8F98,
                        withAlpha(primary, 0x22));
            } catch (Throwable ignored) {
            }
        }
        if (Build.VERSION.SDK_INT >= 27) {
            try {
                WallpaperManager wm = WallpaperManager.getInstance(this);
                WallpaperColors wc = wm.getWallpaperColors(WallpaperManager.FLAG_SYSTEM);
                if (wc != null && wc.getPrimaryColor() != null) {
                    int base = wc.getPrimaryColor().toArgb() | 0xFF000000;
                    int primary = readablePrimary(base);
                    int secondary = accentLight(primary);
                    int sel = blend(Color.WHITE, base, 0.18f);
                    int bg = blend(Color.WHITE, base, 0.05f);
                    int card = blend(0xFFF4ECF7, base, 0.14f);
                    return new Palette(THEME_MONET, "莫奈", primary, onPrimaryFor(primary),
                            secondary, sel, bg, card, 0xFF1B1D22, 0xFF4E5563,
                            0xFF7A818F, 0xFFB3261E, blend(card, Color.WHITE, 0.55f),
                            blend(card, Color.WHITE, 0.35f), 0xFF8A8F98,
                            withAlpha(primary, 0x22));
                }
            } catch (Throwable ignored) {
            }
        }
        int primary = 0xFF00668B;
        int secondary = 0xFF6AD0E8;
        int sel = 0xFFE0F3FF;
        int bg = 0xFFFCFCFF;
        int card = 0xFFEBF1F8;
        int onSurface = 0xFF191C1E;
        int variant = 0xFF585F65;
        int muted = 0xFF747679;
        return new Palette(THEME_MONET, "莫奈", primary, 0xFFFFFFFF, secondary, sel, bg, card,
                onSurface, variant, muted, 0xFFB3261E, blend(card, Color.WHITE, 0.55f),
                blend(card, Color.WHITE, 0.35f), 0xFF8A8F98, withAlpha(primary, 0x22));
    }

    private int sysColor(int resId, int fallback) {
        try {
            return getResources().getColor(resId, getTheme());
        } catch (Throwable t) {
            return fallback;
        }
    }

    private static int onPrimaryFor(int primary) {
        return Color.luminance(primary | 0xFF000000) > 0.45f ? Color.BLACK : Color.WHITE;
    }

    private static int readablePrimary(int color) {
        int c = color | 0xFF000000;
        float lum = Color.luminance(c);
        if (lum > 0.40f) {
            float amount = Math.min(0.65f, 0.25f + (lum - 0.40f));
            return blend(c, 0xFF000000, amount);
        }
        if (lum < 0.06f) {
            return blend(c, 0xFFFFFFFF, 0.18f);
        }
        return c;
    }

    private static int accentLight(int color) {
        float[] hsv = new float[3];
        Color.colorToHSV(color | 0xFF000000, hsv);
        hsv[1] = Math.max(0f, Math.min(1f, hsv[1] * 0.72f));
        hsv[2] = Math.max(0.68f, Math.min(1f, hsv[2] + 0.28f));
        return Color.HSVToColor(hsv) | 0xFF000000;
    }

    private static int blend(int base, int overlay, float amount) {
        float t = Math.max(0f, Math.min(1f, amount));
        int a = Math.round(Color.alpha(base) * (1f - t) + Color.alpha(overlay) * t);
        int r = Math.round(Color.red(base) * (1f - t) + Color.red(overlay) * t);
        int g = Math.round(Color.green(base) * (1f - t) + Color.green(overlay) * t);
        int b = Math.round(Color.blue(base) * (1f - t) + Color.blue(overlay) * t);
        return Color.argb(a, r, g, b);
    }

    private static int withAlpha(int color, int alpha) {
        return (alpha << 24) | (color & 0x00FFFFFF);
    }

    private void toggleThemeRail() {
        if (themeRailDialog != null && themeRailDialog.isShowing()) {
            themeRailDialog.dismiss();
        } else {
            showThemeRail();
        }
    }

    private void showThemeRail() {
        final Dialog dialog = makeDialog();
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(railBackground());
        root.setPadding(dp(6), dp(8), 0, dp(8));

        final ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);

        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);

        String[] keys = {
                THEME_MONET, THEME_OCEAN, THEME_JADE, THEME_WISTERIA, THEME_SAKURA,
                THEME_LOTUS, THEME_SUNSET, THEME_FOREST, THEME_PURPLE, THEME_INK,
                THEME_CRIMSON, THEME_SEASALT, THEME_MINT
        };
        int selectedIndex = 0;
        themeRailItems.clear();
        for (int i = 0; i < keys.length; i++) {
            if (keys[i].equals(themeKey)) {
                selectedIndex = i;
            }
            addRailItem(list, paletteFor(keys[i]));
        }
        scroll.addView(list, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        int rowH = dp(44);
        int totalH = keys.length * rowH + dp(8);
        int maxH = Math.round(getResources().getDisplayMetrics().heightPixels * 0.60f);
        int railH = Math.min(totalH, maxH);
        root.addView(scroll, new LinearLayout.LayoutParams(dp(118), railH));

        final int target = Math.max(0, selectedIndex * rowH - dp(30));
        scroll.post(new Runnable() {
            @Override
            public void run() {
                scroll.scrollTo(0, target);
            }
        });

        themeRailRoot = root;
        themeRailDialog = dialog;
        dialog.setOnDismissListener(new android.content.DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(android.content.DialogInterface d) {
                if (themeRailDialog == dialog) {
                    themeRailDialog = null;
                    themeRailRoot = null;
                    themeRailItems.clear();
                }
            }
        });
        dialog.setContentView(root);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            WindowManager.LayoutParams lp = window.getAttributes();
            lp.gravity = Gravity.END | Gravity.CENTER_VERTICAL;
            lp.width = ViewGroup.LayoutParams.WRAP_CONTENT;
            lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            lp.dimAmount = 0f;
            lp.flags &= ~WindowManager.LayoutParams.FLAG_DIM_BEHIND;
            lp.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL;
            window.setAttributes(lp);
            window.setLayout(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setWindowAnimations(R.style.ThemeRailAnimation);
        }
        dialog.setCanceledOnTouchOutside(false);
        dialog.show();
        updateThemeRail();
    }

    private void addRailItem(LinearLayout parent, final Palette p) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(6), 0, dp(2), 0);
        row.setClickable(true);
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                selectTheme(p);
            }
        });

        FrameLayout swatch = new FrameLayout(this);
        View back = new View(this);
        back.setBackground(oval(p.secondary));
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(dp(24), dp(24));
        blp.leftMargin = dp(14);
        swatch.addView(back, blp);

        FrameLayout front = new FrameLayout(this);
        front.setBackground(oval(p.primary));
        swatch.addView(front, new FrameLayout.LayoutParams(dp(24), dp(24)));
        ImageView check = new ImageView(this);
        check.setImageResource(R.drawable.ic_check);
        check.setColorFilter(p.onPrimary);
        front.addView(check, new FrameLayout.LayoutParams(
                dp(13), dp(13), Gravity.CENTER));

        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(dp(38), dp(24));
        slp.setMarginEnd(dp(6));
        row.addView(swatch, slp);

        TextView name = new TextView(this);
        name.setText(p.name);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        name.setIncludeFontPadding(false);
        row.addView(name, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        ThemeRailItem item = new ThemeRailItem();
        item.palette = p;
        item.row = row;
        item.name = name;
        item.check = check;
        themeRailItems.add(item);
        styleRailItem(item);

        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(40));
        rlp.topMargin = dp(2);
        rlp.bottomMargin = dp(2);
        parent.addView(row, rlp);
    }

    private void styleRailItem(ThemeRailItem item) {
        boolean selected = item.palette.key.equals(themeKey);
        GradientDrawable content = shape(selected ? item.palette.sel : COLOR_SHEET, 12);
        content.setStroke(Math.max(1, dp(1)),
                selected ? item.palette.primary : blend(COLOR_VARIANT, Color.WHITE, 0.60f));
        RippleDrawable rippleBg = new RippleDrawable(
                ColorStateList.valueOf(withAlpha(COLOR_PRIMARY, 0x22)),
                content, shape(Color.BLACK, 12));
        item.row.setBackground(rippleBg);
        item.name.setTextColor(selected ? item.palette.primary : COLOR_ON_SURFACE);
        item.name.setTypeface(selected ? semiBold() : light());
        item.check.setVisibility(selected ? View.VISIBLE : View.INVISIBLE);
        item.check.setColorFilter(item.palette.onPrimary);
    }

    private void updateThemeRail() {
        if (themeRailRoot == null) {
            return;
        }
        themeRailRoot.setBackground(railBackground());
        for (ThemeRailItem item : themeRailItems) {
            styleRailItem(item);
        }
    }

    private void selectTheme(final Palette p) {
        if (p.key.equals(themeKey)) {
            return;
        }
        themeKey = p.key;
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit()
                .putString(PREF_THEME, themeKey).apply();
        applyPalette(p);
        rebuildMainUi();
        updateThemeRail();
    }

    private void rebuildMainUi() {
        String query = searchBox != null ? searchBox.getText().toString() : "";
        buildUi();
        if (!query.isEmpty()) {
            searchBox.setText(query);
        }
        applyFilter();
        updateHero();
    }

    private GradientDrawable leftRounded(int color, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setColor(color);
        float r = dpF(radiusDp);
        g.setCornerRadii(new float[]{r, r, 0, 0, 0, 0, r, r});
        return g;
    }

    private GradientDrawable railBackground() {
        GradientDrawable g = leftRounded(COLOR_SHEET, 24);
        g.setStroke(Math.max(1, dp(1)), blend(COLOR_VARIANT, Color.WHITE, 0.55f));
        return g;
    }

    private StoreInfo resolveOfficialStore() {
        String brandRaw = (Build.BRAND == null ? "" : Build.BRAND) + " "
                + (Build.MANUFACTURER == null ? "" : Build.MANUFACTURER);
        String brand = brandRaw.toLowerCase(Locale.ROOT);
        StoreInfo brandStore = null;
        if (brand.contains("xiaomi") || brand.contains("redmi") || brand.contains("poco")) {
            brandStore = new StoreInfo("小米应用商店",
                    new String[]{"com.xiaomi.market"});
        } else if (brand.contains("oneplus")) {
            brandStore = new StoreInfo("一加应用商店",
                    new String[]{"com.oneplus.market", "com.heytap.market"});
        } else if (brand.contains("oppo") || brand.contains("realme")
                || brand.contains("oplus") || brand.contains("coloros")) {
            brandStore = new StoreInfo("ColorOS应用商店",
                    new String[]{"com.heytap.market", "com.oppo.market"});
        } else if (brand.contains("honor")) {
            brandStore = new StoreInfo("荣耀应用市场",
                    new String[]{"com.hihonor.appmarket", "com.huawei.appmarket"});
        } else if (brand.contains("huawei")) {
            brandStore = new StoreInfo("华为应用市场",
                    new String[]{"com.huawei.appmarket"});
        } else if (brand.contains("vivo") || brand.contains("iqoo")) {
            brandStore = new StoreInfo("vivo应用商店",
                    new String[]{"com.bbk.appstore"});
        } else if (brand.contains("samsung")) {
            brandStore = new StoreInfo("三星应用商店",
                    new String[]{"com.sec.android.app.samsungapps"});
        }
        if (brandStore != null && hasLaunchableStore(brandStore.packages)) {
            return brandStore;
        }
        StoreInfo detected = detectInstalledStore();
        if (detected != null) {
            return detected;
        }
        if (brandStore != null) {
            return brandStore;
        }
        return new StoreInfo("官方应用商店", new String[0]);
    }

    private StoreInfo detectInstalledStore() {
        String[][] known = {
                {"com.heytap.market", "ColorOS应用商店", "com.heytap.market", "com.oppo.market"},
                {"com.oppo.market", "ColorOS应用商店", "com.heytap.market", "com.oppo.market"},
                {"com.xiaomi.market", "小米应用商店", "com.xiaomi.market"},
                {"com.oneplus.market", "一加应用商店", "com.oneplus.market", "com.heytap.market"},
                {"com.huawei.appmarket", "华为应用市场", "com.huawei.appmarket"},
                {"com.hihonor.appmarket", "荣耀应用市场", "com.hihonor.appmarket", "com.huawei.appmarket"},
                {"com.bbk.appstore", "vivo应用商店", "com.bbk.appstore"},
                {"com.sec.android.app.samsungapps", "三星应用商店", "com.sec.android.app.samsungapps"},
                {"com.tencent.android.qqdownloader", "应用宝", "com.tencent.android.qqdownloader"}
        };
        for (String[] row : known) {
            String[] candidates = new String[row.length - 2];
            System.arraycopy(row, 2, candidates, 0, candidates.length);
            if (hasLaunchableStore(candidates)) {
                return new StoreInfo(row[1], candidates);
            }
        }
        return null;
    }

    private boolean hasLaunchableStore(String[] packages) {
        if (packages == null) {
            return false;
        }
        PackageManager pm = getPackageManager();
        for (String pkg : packages) {
            try {
                if (pm.getLaunchIntentForPackage(pkg) != null) {
                    return true;
                }
            } catch (Throwable ignored) {
            }
        }
        return false;
    }

    private void openOfficialStore(StoreInfo store) {
        PackageManager pm = getPackageManager();
        for (String pkg : store.packages) {
            try {
                Intent launch = pm.getLaunchIntentForPackage(pkg);
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(launch);
                    return;
                }
            } catch (Throwable ignored) {
            }
        }
        showMessageDialog("未检测到应用商店", "没有找到可用的系统应用商店。");
    }

    private String versionLabel(String raw) {
        if (raw == null) {
            return "";
        }
        String v = raw.trim();
        if (v.isEmpty()) {
            return "";
        }
        if (!(v.startsWith("v") || v.startsWith("V"))) {
            v = "v" + v;
        }
        return v;
    }

    private void openAppInfo(String pkg) {
        try {
            Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            intent.setData(Uri.parse("package:" + pkg));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (Throwable t) {
            showMessageDialog("打开失败", t.toString());
        }
    }

    private void openMtManager() {
        PackageManager pm = getPackageManager();
        String[] candidates = {MT_DEFAULT, MT_CANARY};
        for (String name : candidates) {
            try {
                Intent launch = pm.getLaunchIntentForPackage(name);
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(launch);
                    return;
                }
            } catch (Throwable ignored) {
            }
        }
        showMessageDialog("未检测到 MT 管理器",
                "已尝试 " + MT_DEFAULT + "（默认）和 " + MT_CANARY + "。");
    }

    private void openPlayStore(String pkg) {
        PackageManager pm = getPackageManager();
        Intent launch = null;
        try {
            launch = pm.getLaunchIntentForPackage(PLAY_STORE_PACKAGE);
        } catch (Throwable ignored) {
        }
        if (launch == null) {
            showMessageDialog("未检测到 Play 商店",
                    "未找到包名 " + PLAY_STORE_PACKAGE + "，或当前用户无法打开它。");
            return;
        }
        if (pkg != null) {
            try {
                Intent details = new Intent(Intent.ACTION_VIEW,
                        Uri.parse("market://details?id=" + Uri.encode(pkg)));
                details.setPackage(PLAY_STORE_PACKAGE);
                details.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(details);
                return;
            } catch (Throwable ignored) {
            }
        }
        try {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(launch);
        } catch (Throwable t) {
            showMessageDialog("打开失败", t.toString());
        }
    }

    private float dpF(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    private int dp(float v) {
        return Math.round(dpF(v));
    }

    private Typeface semiBold() {
        if (Build.VERSION.SDK_INT >= 28) {
            return Typeface.create(Typeface.create("sans-serif", Typeface.NORMAL), 600, false);
        }
        return Typeface.create("sans-serif-medium", Typeface.NORMAL);
    }

    private Typeface light() {
        if (Build.VERSION.SDK_INT >= 28) {
            return Typeface.create(Typeface.create("sans-serif", Typeface.NORMAL), 350, false);
        }
        return Typeface.create("sans-serif-light", Typeface.NORMAL);
    }

    private Typeface medium() {
        return Typeface.create("sans-serif-medium", Typeface.NORMAL);
    }

    private GradientDrawable shape(int color, float topDp, float bottomDp) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setColor(color);
        float t = dpF(topDp);
        float b = dpF(bottomDp);
        g.setCornerRadii(new float[]{t, t, t, t, b, b, b, b});
        return g;
    }

    private GradientDrawable shape(int color, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setColor(color);
        g.setCornerRadius(dpF(radiusDp));
        return g;
    }

    private GradientDrawable oval(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(color);
        return g;
    }

    private RippleDrawable ripple(int color, float topDp, float bottomDp, int rippleColor) {
        GradientDrawable content = shape(color, topDp, bottomDp);
        GradientDrawable mask = shape(Color.BLACK, topDp, bottomDp);
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), content, mask);
    }

    private RippleDrawable pillRipple(int color) {
        return pillRipple(color, withAlpha(COLOR_PRIMARY, 0x22));
    }

    private RippleDrawable pillRipple(int color, int rippleColor) {
        GradientDrawable content = shape(color, 999);
        GradientDrawable mask = shape(Color.BLACK, 999);
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), content, mask);
    }

    private static class ShellResult {
        final int code;
        final String output;

        ShellResult(int code, String output) {
            this.code = code;
            this.output = output;
        }
    }

    private static class StoreInfo {
        final String label;
        final String[] packages;

        StoreInfo(String label, String[] packages) {
            this.label = label;
            this.packages = packages;
        }
    }

    private static class ThemeRailItem {
        Palette palette;
        LinearLayout row;
        TextView name;
        ImageView check;
    }

    private static class Palette {
        final String key;
        final String name;
        final int primary;
        final int onPrimary;
        final int secondary;
        final int sel;
        final int bg;
        final int card;
        final int onSurface;
        final int variant;
        final int muted;
        final int red;
        final int dialog;
        final int sheet;
        final int disabled;
        final int cardPress;

        Palette(String key, String name, int primary, int onPrimary, int secondary, int sel,
                int bg, int card, int onSurface, int variant, int muted, int red,
                int dialog, int sheet, int disabled, int cardPress) {
            this.key = key;
            this.name = name;
            this.primary = primary;
            this.onPrimary = onPrimary;
            this.secondary = secondary;
            this.sel = sel;
            this.bg = bg;
            this.card = card;
            this.onSurface = onSurface;
            this.variant = variant;
            this.muted = muted;
            this.red = red;
            this.dialog = dialog;
            this.sheet = sheet;
            this.disabled = disabled;
            this.cardPress = cardPress;
        }
    }

    private static class AppMeta {
        final String pkg;
        final String label;
        final Drawable icon;
        final boolean system;
        final String version;

        AppMeta(String pkg, String label, Drawable icon, boolean system, String version) {
            this.pkg = pkg;
            this.label = label;
            this.icon = icon;
            this.system = system;
            this.version = version;
        }
    }

    private static class AppItem {
        final String label;
        final String pkg;
        final boolean system;
        final boolean installed;
        final boolean disabled;
        final Drawable icon;
        final String version;

        AppItem(String label, String pkg, boolean system, boolean installed,
                boolean disabled, Drawable icon, String version) {
            this.label = label;
            this.pkg = pkg;
            this.system = system;
            this.installed = installed;
            this.disabled = disabled;
            this.icon = icon;
            this.version = version;
        }
    }

    private static class Snapshot {
        final boolean rootOk;
        final int accessMode;
        final Map<Integer, String> users;
        final Set<String> p0;
        final Set<String> p0u;
        final Set<String> p0d;
        final Set<String> p999;
        final Set<String> p999u;
        final Set<String> p999d;
        final boolean has999;
        final Map<String, AppMeta> meta;

        Snapshot(boolean rootOk, int accessMode, Map<Integer, String> users,
                 Set<String> p0, Set<String> p0u, Set<String> p0d,
                 Set<String> p999, Set<String> p999u, Set<String> p999d,
                 boolean has999, Map<String, AppMeta> meta) {
            this.rootOk = rootOk;
            this.accessMode = accessMode;
            this.users = users;
            this.p0 = p0;
            this.p0u = p0u;
            this.p0d = p0d;
            this.p999 = p999;
            this.p999u = p999u;
            this.p999d = p999d;
            this.has999 = has999;
            this.meta = meta;
        }
    }

    private static class UserRow {
        View row;
        ImageView icon;
        TextView title;
        TextView subtitle;
        ImageView radio;
    }

    private class AppAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return shownApps.size();
        }

        @Override
        public Object getItem(int position) {
            return shownApps.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            final AppItem it = shownApps.get(position);
            int count = shownApps.size();
            float top;
            float bottom;
            if (count == 1) {
                top = 24;
                bottom = 24;
            } else if (position == 0) {
                top = 24;
                bottom = 4;
            } else if (position == count - 1) {
                top = 4;
                bottom = 24;
            } else {
                top = 4;
                bottom = 4;
            }

            LinearLayout row = new LinearLayout(MainActivity.this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(14), dp(12), dp(12), dp(12));
            row.setMinimumHeight(dp(68));
            row.setBackground(ripple(COLOR_CARD, top, bottom, COLOR_CARD_PRESS));
            row.setClickable(true);
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    onAppClicked(it);
                }
            });

            ImageView icon = new ImageView(MainActivity.this);
            icon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            icon.setImageDrawable(it.icon != null ? it.icon : defaultIcon);
            icon.setAlpha(it.installed && !it.disabled ? 1f : 0.45f);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(44), dp(44));
            ilp.setMarginEnd(dp(14));
            row.addView(icon, ilp);

            LinearLayout col = new LinearLayout(MainActivity.this);
            col.setOrientation(LinearLayout.VERTICAL);

            LinearLayout titleRow = new LinearLayout(MainActivity.this);
            titleRow.setOrientation(LinearLayout.HORIZONTAL);
            titleRow.setGravity(Gravity.CENTER_VERTICAL);

            TextView title = new TextView(MainActivity.this);
            if (!it.installed) {
                title.setText(it.label + "  ·  已卸载");
            } else if (it.disabled) {
                title.setText(it.label + "  ·  已冻结");
            } else {
                title.setText(it.label);
            }
            title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            title.setTypeface(medium());
            title.setTextColor(it.installed && !it.disabled ? COLOR_ON_SURFACE : COLOR_DISABLED);
            title.setSingleLine(true);
            title.setEllipsize(TextUtils.TruncateAt.END);
            title.setIncludeFontPadding(false);
            titleRow.addView(title, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            if (it.version != null && !it.version.isEmpty()) {
                TextView version = new TextView(MainActivity.this);
                String v = it.version;
                if (!(v.startsWith("v") || v.startsWith("V"))) {
                    v = "v" + v;
                }
                version.setText(v);
                version.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                version.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
                version.setTextColor(COLOR_MUTED);
                version.setSingleLine(true);
                version.setEllipsize(TextUtils.TruncateAt.END);
                version.setIncludeFontPadding(false);
                version.setMaxWidth(dp(78));
                LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                vlp.setMarginStart(dp(8));
                titleRow.addView(version, vlp);
            }
            col.addView(titleRow, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            TextView sub = new TextView(MainActivity.this);
            sub.setText(it.installed
                    ? ((it.disabled ? "已冻结 · " : "") + it.pkg
                        + (it.system ? "  ·  系统应用" : ""))
                    : (it.pkg + (it.system ? "  ·  系统预装" : "  ·  数据保留")));
            sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            sub.setTextColor(it.installed && !it.disabled ? COLOR_VARIANT : COLOR_DISABLED);
            sub.setSingleLine(true);
            sub.setEllipsize(TextUtils.TruncateAt.END);
            sub.setPadding(0, dp(3), 0, 0);
            col.addView(sub);
            row.addView(col, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            if (!it.installed && it.system) {
                TextView restoreBtn = new TextView(MainActivity.this);
                restoreBtn.setText("找回");
                restoreBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
                restoreBtn.setTypeface(medium());
                restoreBtn.setTextColor(COLOR_PRIMARY);
                restoreBtn.setGravity(Gravity.CENTER);
                restoreBtn.setPadding(dp(12), dp(6), dp(12), dp(6));
                restoreBtn.setBackground(pillRipple(COLOR_SEL));
                restoreBtn.setClickable(true);
                restoreBtn.setFocusable(true);
                restoreBtn.setContentDescription("找回 " + it.label);
                restoreBtn.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        confirmRestore(it);
                    }
                });
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rlp.setMarginStart(dp(6));
                row.addView(restoreBtn, rlp);
            }

            ImageView chevron = new ImageView(MainActivity.this);
            chevron.setImageResource(R.drawable.ic_chevron_right);
            chevron.setColorFilter(it.installed ? COLOR_MUTED : 0xFFB0B5BE);
            LinearLayout.LayoutParams chlp = new LinearLayout.LayoutParams(dp(22), dp(22));
            chlp.setMarginStart(dp(6));
            row.addView(chevron, chlp);
            return row;
        }
    }
}
