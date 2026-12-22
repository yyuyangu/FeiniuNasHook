package com.example.feiniunas;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.TextUtils;
import android.text.method.ScrollingMovementMethod;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** 模块设置与更新入口；此界面不读取相册、设备空间或 NAS 的私人数据。 */
public final class MainActivity extends Activity {
    private static final String PREFS = "module_settings";
    private static final String KEY_REPOSITORY = "github_repository";
    private static final String KEY_PRERELEASE = "include_prerelease";
    private static final String PROJECT_URL = "https://github.com/Costben/coloros-feiniu-bridge";

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private SharedPreferences preferences;
    private EditText repositoryInput;
    private CheckBox prereleaseBox;
    private Button checkButton;
    private Button downloadButton;
    private TextView statusText;
    private TextView notesTitle;
    private TextView notesText;
    private LinearLayout notesCard;
    private GitHubUpdateChecker.Release latestRelease;
    private String currentDownloadUrl;
    private String currentReleasePage;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        preferences = getSharedPreferences(PREFS, MODE_PRIVATE);
        setContentView(buildContent());
        statusText.setText(TextUtils.isEmpty(repositoryInput.getText())
                ? "填写仓库地址后即可检查更新" : "可以检查 GitHub Releases 更新");
        if (savedInstanceState != null) {
            statusText.setText(savedInstanceState.getString("status", ""));
            statusText.setTextColor(savedInstanceState.getInt("statusColor", color("text_secondary")));
            String notes = savedInstanceState.getString("notes");
            if (!TextUtils.isEmpty(notes)) showNotes(savedInstanceState.getString("notesTitle"), notes);
            currentDownloadUrl = savedInstanceState.getString("downloadUrl");
            currentReleasePage = savedInstanceState.getString("releasePage");
            if (!TextUtils.isEmpty(currentDownloadUrl) || !TextUtils.isEmpty(currentReleasePage)) {
                downloadButton.setVisibility(View.VISIBLE);
            }
        }
    }

    private View buildContent() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        int padding = dp(20);
        scroll.setPadding(padding, dp(12), padding, dp(32));
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(content, new ScrollView.LayoutParams(-1, -2));

        TextView eyebrow = text("COLOROS × FNOS", 12, color("primary"));
        eyebrow.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        content.addView(eyebrow);
        TextView title = text("飞牛私有云备份", 30, color("text_primary"));
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        content.addView(title);
        TextView subtitle = text("让 ColorOS 相册和设备空间连接自己的 NAS", 15, color("text_secondary"));
        subtitle.setPadding(0, dp(6), 0, dp(24));
        content.addView(subtitle);

        LinearLayout versionCard = card();
        LinearLayout versionRow = new LinearLayout(this);
        versionRow.setOrientation(LinearLayout.HORIZONTAL);
        versionRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView versionLabel = text("当前模块", 15, color("text_primary"));
        versionLabel.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        versionRow.addView(versionLabel, new LinearLayout.LayoutParams(0, -2, 1));
        String installedVersion;
        int installedCode;
        try {
            android.content.pm.PackageInfo info = getPackageManager().getPackageInfo(getPackageName(), 0);
            installedVersion = info.versionName;
            installedCode = info.versionCode;
        } catch (Exception e) {
            installedVersion = "未知";
            installedCode = 0;
        }
        TextView version = text("v" + installedVersion + "  ·  " + installedCode,
                14, color("primary"));
        versionRow.addView(version);
        versionCard.addView(versionRow);
        TextView description = text("已包含设备空间与相册的入口解锁、token 解密兼容处理。安装更新后请强停对应应用再打开。",
                14, color("text_secondary"));
        description.setPadding(0, dp(10), 0, 0);
        versionCard.addView(description);
        content.addView(versionCard);

        LinearLayout updateCard = card();
        TextView updateTitle = text("软件更新", 19, color("text_primary"));
        updateTitle.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        updateCard.addView(updateTitle);
        TextView updateHint = text("通过 GitHub Releases 获取新版本和更新说明。", 14, color("text_secondary"));
        updateHint.setPadding(0, dp(4), 0, dp(16));
        updateCard.addView(updateHint);
        TextView repoLabel = text("GitHub 仓库", 13, color("text_primary"));
        repoLabel.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        updateCard.addView(repoLabel);
        repositoryInput = new EditText(this);
        repositoryInput.setSingleLine(true);
        repositoryInput.setTextSize(14);
        repositoryInput.setTextColor(color("text_primary"));
        repositoryInput.setHintTextColor(color("text_secondary"));
        repositoryInput.setHint("https://github.com/用户名/仓库名");
        repositoryInput.setPadding(dp(12), dp(10), dp(12), dp(10));
        repositoryInput.setBackgroundResource(android.R.drawable.edit_text);
        repositoryInput.setText(preferences.getString(KEY_REPOSITORY, UpdateConfig.DEFAULT_REPOSITORY));
        LinearLayout.LayoutParams inputParams = new LinearLayout.LayoutParams(-1, dp(50));
        inputParams.setMargins(0, dp(6), 0, 0);
        updateCard.addView(repositoryInput, inputParams);
        prereleaseBox = new CheckBox(this);
        prereleaseBox.setText("同时检查测试版更新");
        prereleaseBox.setTextSize(14);
        prereleaseBox.setTextColor(color("text_secondary"));
        prereleaseBox.setChecked(preferences.getBoolean(KEY_PRERELEASE, false));
        prereleaseBox.setOnCheckedChangeListener((button, checked) ->
                preferences.edit().putBoolean(KEY_PRERELEASE, checked).apply());
        updateCard.addView(prereleaseBox);
        checkButton = new Button(this);
        checkButton.setText("检查更新");
        checkButton.setTextSize(15);
        checkButton.setTextColor(color("button_text"));
        checkButton.setBackgroundTintList(ColorStateList.valueOf(color("primary")));
        checkButton.setOnClickListener(v -> checkForUpdates());
        updateCard.addView(checkButton, new LinearLayout.LayoutParams(-1, dp(52)));
        statusText = text("", 14, color("text_secondary"));
        statusText.setPadding(0, dp(12), 0, 0);
        statusText.setTextIsSelectable(true);
        updateCard.addView(statusText);
        downloadButton = new Button(this);
        downloadButton.setText("查看下载");
        downloadButton.setTextColor(color("primary"));
        downloadButton.setVisibility(View.GONE);
        downloadButton.setOnClickListener(v -> {
            String url = currentDownloadUrl != null ? currentDownloadUrl : currentReleasePage;
            openUrl(url, "没有找到可下载的 APK，请从 Release 页面下载");
        });
        LinearLayout.LayoutParams downloadParams = new LinearLayout.LayoutParams(-1, dp(48));
        downloadParams.setMargins(0, dp(8), 0, 0);
        updateCard.addView(downloadButton, downloadParams);
        addSupportSection(updateCard);
        content.addView(updateCard);

        notesCard = card();
        notesTitle = text("更新说明", 17, color("text_primary"));
        notesTitle.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        notesCard.addView(notesTitle);
        notesText = text("", 14, color("text_secondary"));
        notesText.setPadding(0, dp(8), 0, 0);
        notesText.setMovementMethod(new ScrollingMovementMethod());
        notesText.setTextIsSelectable(true);
        notesCard.addView(notesText);
        notesCard.setVisibility(View.GONE);
        content.addView(notesCard);

        LinearLayout helpCard = card();
        TextView helpTitle = text("使用与反馈", 18, color("text_primary"));
        helpTitle.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        helpCard.addView(helpTitle);
        TextView help = text("仅用于自己有权访问的 NAS。模块不收集数据，不记录账号、密码或 token。不同系统版本可能需要重新适配。",
                14, color("text_secondary"));
        help.setPadding(0, dp(8), 0, dp(12));
        helpCard.addView(help);
        addLinkButton(helpCard, "打开 GitHub 仓库", v -> openRepository(false));
        addLinkButton(helpCard, "提交问题反馈", v -> openRepository(true));
        addLinkButton(helpCard, "参考的开源 Bridge 项目", v -> openUrl(PROJECT_URL, null));
        addLinkButton(helpCard, "查看本应用信息", v -> {
            try {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + getPackageName())));
            } catch (ActivityNotFoundException e) {
                Toast.makeText(this, "无法打开应用信息", Toast.LENGTH_SHORT).show();
            }
        });
        content.addView(helpCard);
        return scroll;
    }

    /** 自愿支持作者，与模块功能、更新和问题反馈完全无关。 */
    private void addSupportSection(LinearLayout parent) {
        TextView divider = new TextView(this);
        divider.setBackgroundColor(color("outline"));
        LinearLayout.LayoutParams dividerParams = new LinearLayout.LayoutParams(-1, dp(1));
        dividerParams.setMargins(0, dp(18), 0, dp(6));
        parent.addView(divider, dividerParams);

        LinearLayout support = new LinearLayout(this);
        support.setOrientation(LinearLayout.VERTICAL);
        support.setVisibility(View.GONE);
        TextView title = text("支持作者", 16, color("text_primary"));
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        support.addView(title);
        TextView hint = text("如果这个项目对你有帮助，可以自愿请作者喝杯奶茶。不赞赏也能使用全部功能。",
                13, color("text_secondary"));
        hint.setPadding(0, dp(4), 0, dp(10));
        support.addView(hint);
        ImageView image = new ImageView(this);
        image.setImageResource(R.drawable.reward_qrcode);
        image.setAdjustViewBounds(true);
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        image.setBackgroundColor(0xFFFFFFFF);
        image.setContentDescription("作者的微信赞赏码");
        LinearLayout.LayoutParams imageParams = new LinearLayout.LayoutParams(dp(250), dp(250));
        imageParams.gravity = Gravity.CENTER_HORIZONTAL;
        support.addView(image, imageParams);
        TextView scan = text("微信扫一扫，或长按二维码识别", 13, color("text_secondary"));
        scan.setGravity(Gravity.CENTER);
        scan.setPadding(0, dp(8), 0, dp(6));
        support.addView(scan);

        Button supportButton = new Button(this);
        supportButton.setText("支持作者  ·  微信赞赏（自愿）");
        supportButton.setTextColor(color("primary"));
        supportButton.setOnClickListener(v -> {
            boolean show = support.getVisibility() != View.VISIBLE;
            support.setVisibility(show ? View.VISIBLE : View.GONE);
            supportButton.setText(show ? "收起赞赏码" : "支持作者  ·  微信赞赏（自愿）");
        });
        parent.addView(supportButton, new LinearLayout.LayoutParams(-1, dp(48)));
        parent.addView(support, new LinearLayout.LayoutParams(-1, -2));
    }

    private void checkForUpdates() {
        final String repository;
        try {
            repository = GitHubUpdateChecker.normalizeRepository(repositoryInput.getText().toString());
        } catch (IllegalArgumentException e) {
            showError(e.getMessage());
            return;
        }
        repositoryInput.setText(repository);
        preferences.edit().putString(KEY_REPOSITORY, repository).apply();
        hideKeyboard();
        repositoryInput.clearFocus();
        latestRelease = null;
        currentDownloadUrl = null;
        currentReleasePage = null;
        downloadButton.setVisibility(View.GONE);
        notesCard.setVisibility(View.GONE);
        checkButton.setEnabled(false);
        checkButton.setText("正在检查…");
        statusText.setTextColor(color("text_secondary"));
        statusText.setText("正在连接 GitHub，仅获取公开版本信息…");
        final boolean includePrerelease = prereleaseBox.isChecked();
        executor.execute(() -> {
            try {
                GitHubUpdateChecker.Result result = GitHubUpdateChecker.check(
                        repository, includePrerelease, currentVersion());
                main.post(() -> {
                    if (isDestroyed()) return;
                    finishChecking();
                    showResult(result);
                });
            } catch (Exception e) {
                main.post(() -> {
                    if (isDestroyed()) return;
                    finishChecking();
                    showError(e instanceof java.io.IOException
                            ? e.getMessage() : "无法读取更新信息，请稍后再试");
                });
            }
        });
    }

    private void showResult(GitHubUpdateChecker.Result result) {
        if (result.release == null) {
            statusText.setText("仓库尚未发布兼容的 Release。请先在 GitHub 创建 Release 并上传 APK。");
            return;
        }
        latestRelease = result.release;
        GitHubUpdateChecker.Release release = result.release;
        currentDownloadUrl = release.downloadUrl;
        currentReleasePage = release.pageUrl;
        showNotes(release.title, release.notes);
        if (result.hasUpdate()) {
            statusText.setTextColor(color("success"));
            statusText.setText("发现新版本  v" + trimV(release.version)
                    + (release.publishedAt.isEmpty() ? "" : "  ·  " + release.publishedAt)
                    + (release.prerelease ? "  ·  测试版" : ""));
            downloadButton.setVisibility(View.VISIBLE);
        } else if (result.comparison == 0) {
            statusText.setText("当前已是最新版本  v" + currentVersion());
        } else {
            statusText.setText("当前版本较新；GitHub 最新发布为 v" + trimV(release.version));
        }
    }

    private void showNotes(String title, String notes) {
        notesTitle.setText(title == null || title.isEmpty() ? "更新说明" : title);
        notesText.setText(notes == null || notes.trim().isEmpty() ? "本次发布未填写更新说明。" : notes.trim());
        notesCard.setVisibility(View.VISIBLE);
    }

    private void finishChecking() {
        checkButton.setEnabled(true);
        checkButton.setText("检查更新");
    }

    private void showError(String message) {
        statusText.setTextColor(0xFFC4493D);
        statusText.setText(message + "\n可以打开仓库页面确认 Release 是否已发布。");
    }

    private void openRepository(boolean issues) {
        try {
            String repo = GitHubUpdateChecker.normalizeRepository(repositoryInput.getText().toString());
            openUrl(repo + (issues ? "/issues" : ""), null);
        } catch (IllegalArgumentException e) {
            showError("开源发布后，请先填写并保存你的 GitHub 仓库地址");
        }
    }

    private void openUrl(String url, String emptyMessage) {
        if (TextUtils.isEmpty(url)) {
            if (emptyMessage != null) Toast.makeText(this, emptyMessage, Toast.LENGTH_LONG).show();
            return;
        }
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "没有可打开链接的应用", Toast.LENGTH_SHORT).show();
        }
    }

    private void addLinkButton(LinearLayout parent, String label, View.OnClickListener listener) {
        Button button = new Button(this);
        button.setText(label);
        button.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        button.setTextColor(color("primary"));
        button.setOnClickListener(listener);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(48));
        params.setMargins(0, dp(2), 0, 0);
        parent.addView(button, params);
    }

    private LinearLayout card() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18), dp(18), dp(18), dp(18));
        card.setBackgroundResource(R.drawable.card_background);
        card.setBackgroundTintList(ColorStateList.valueOf(color("surface")));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, 0, 0, dp(14));
        card.setLayoutParams(params);
        return card;
    }

    private TextView text(String value, int sp, int color) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        view.setTextColor(color);
        view.setLineSpacing(dp(3), 1f);
        return view;
    }

    private int color(String name) {
        return getResources().getColor(getResources().getIdentifier(name, "color", getPackageName()));
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private String trimV(String version) {
        return version != null && version.length() > 1 && version.charAt(0) == 'v'
                ? version.substring(1) : version;
    }

    private String currentVersion() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception ignored) {
            return "0";
        }
    }

    private void hideKeyboard() {
        InputMethodManager manager = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (manager != null) manager.hideSoftInputFromWindow(repositoryInput.getWindowToken(), 0);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString("status", statusText.getText().toString());
        outState.putInt("statusColor", statusText.getCurrentTextColor());
        outState.putString("downloadUrl", currentDownloadUrl);
        outState.putString("releasePage", currentReleasePage);
        if (notesCard.getVisibility() == View.VISIBLE) {
            outState.putString("notesTitle", notesTitle.getText().toString());
            outState.putString("notes", notesText.getText().toString());
        }
    }

    @Override
    protected void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }
}
