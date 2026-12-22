package com.example.feiniunas;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 只读 GitHub Releases；不下载、不安装、不收集任何用户数据。 */
public final class GitHubUpdateChecker {
    private static final Pattern GITHUB_PATH = Pattern.compile(
            "^/([A-Za-z0-9_.-]+)/([A-Za-z0-9_.-]+?)(?:\\.git)?/?$");
    private static final int MAX_RESPONSE_BYTES = 3 * 1024 * 1024;

    private GitHubUpdateChecker() {
    }

    public static String normalizeRepository(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("请填写 GitHub 仓库地址");
        }
        String text = value.trim();
        if (text.startsWith("http://")) text = "https://" + text.substring(7);
        try {
            URI uri = new URI(text);
            String host = uri.getHost();
            if (!"https".equalsIgnoreCase(uri.getScheme()) || host == null
                    || !("github.com".equalsIgnoreCase(host) || "www.github.com".equalsIgnoreCase(host))) {
                throw new IllegalArgumentException("请输入 GitHub 仓库地址，而不是其他网站");
            }
            Matcher matcher = GITHUB_PATH.matcher(uri.getPath());
            if (!matcher.matches()) {
                throw new IllegalArgumentException("格式应为 https://github.com/用户名/仓库名");
            }
            return "https://github.com/" + matcher.group(1) + "/" + matcher.group(2);
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException("仓库地址格式不正确");
        }
    }

    public static Result check(String repository, boolean includePrerelease, String currentVersion)
            throws IOException, JSONException {
        String repo = normalizeRepository(repository).substring("https://github.com/".length());
        URL url;
        try {
            url = new URI("https", "api.github.com", "/repos/" + repo + "/releases",
                    "per_page=30", null).toURL();
        } catch (URISyntaxException e) {
            throw new IOException("无法构造 GitHub API 地址", e);
        }
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setConnectTimeout(12000);
        connection.setReadTimeout(15000);
        connection.setRequestMethod("GET");
        connection.setRequestProperty("Accept", "application/vnd.github+json");
        connection.setRequestProperty("X-GitHub-Api-Version", "2022-11-28");
        connection.setRequestProperty("User-Agent", "FeiniuNasHook/" + currentVersion);
        try {
            int status = connection.getResponseCode();
            if (status == 404) throw new IOException("仓库不存在、不可公开访问，或地址填写错误");
            if (status == 403 && "0".equals(connection.getHeaderField("X-RateLimit-Remaining"))) {
                throw new IOException("GitHub 检查次数已暂时用尽，请稍后再试");
            }
            if (status != 200) throw new IOException("GitHub 返回错误：" + status);
            JSONArray releases = new JSONArray(readLimited(connection.getInputStream()));
            for (int i = 0; i < releases.length(); i++) {
                JSONObject item = releases.getJSONObject(i);
                if (item.optBoolean("draft", false)) continue;
                if (!includePrerelease && item.optBoolean("prerelease", false)) continue;
                Release release = readRelease(item);
                int comparison = VersionComparator.compare(release.version, currentVersion);
                return new Result(release, comparison);
            }
            return new Result(null, 0);
        } finally {
            connection.disconnect();
        }
    }

    private static Release readRelease(JSONObject item) {
        String version = item.optString("tag_name", "").trim();
        String title = item.optString("name", "").trim();
        if (title.isEmpty()) title = version;
        String pageUrl = safeHttps(item.optString("html_url"));
        String downloadUrl = null;
        String fallbackApk = null;
        JSONArray assets = item.optJSONArray("assets");
        if (assets != null) {
            for (int i = 0; i < assets.length(); i++) {
                JSONObject asset = assets.optJSONObject(i);
                if (asset == null) continue;
                String name = asset.optString("name", "");
                String candidate = safeHttps(asset.optString("browser_download_url"));
                if (candidate == null || !name.toLowerCase().endsWith(".apk")) continue;
                if ("feiniunashook.apk".equalsIgnoreCase(name)) {
                    downloadUrl = candidate;
                    break;
                }
                if (fallbackApk == null) fallbackApk = candidate;
            }
        }
        if (downloadUrl == null) downloadUrl = fallbackApk;
        String published = item.optString("published_at", "");
        if (published.length() >= 10) published = published.substring(0, 10);
        return new Release(version, title, item.optString("body", ""), pageUrl,
                downloadUrl, published, item.optBoolean("prerelease", false));
    }

    private static String safeHttps(String value) {
        try {
            URI uri = new URI(value);
            return "https".equalsIgnoreCase(uri.getScheme()) ? value : null;
        } catch (URISyntaxException e) {
            return null;
        }
    }

    private static String readLimited(InputStream input) throws IOException {
        try (InputStream stream = input; ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int total = 0;
            int count;
            while ((count = stream.read(buffer)) != -1) {
                total += count;
                if (total > MAX_RESPONSE_BYTES) throw new IOException("GitHub 响应过大");
                output.write(buffer, 0, count);
            }
            return new String(output.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    public static final class Release {
        public final String version;
        public final String title;
        public final String notes;
        public final String pageUrl;
        public final String downloadUrl;
        public final String publishedAt;
        public final boolean prerelease;

        Release(String version, String title, String notes, String pageUrl,
                String downloadUrl, String publishedAt, boolean prerelease) {
            this.version = version;
            this.title = title;
            this.notes = notes;
            this.pageUrl = pageUrl;
            this.downloadUrl = downloadUrl;
            this.publishedAt = publishedAt;
            this.prerelease = prerelease;
        }
    }

    public static final class Result {
        public final Release release;
        public final int comparison;

        Result(Release release, int comparison) {
            this.release = release;
            this.comparison = comparison;
        }

        public boolean hasUpdate() {
            return release != null && comparison > 0;
        }
    }
}
