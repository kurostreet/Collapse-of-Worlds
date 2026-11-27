package me.nillerusr;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.DateFormat;
import java.util.Date;
import java.util.Locale;

/** Metrics and diagnostic details inside the administrator's existing scroll surface. */
final class CoopAdminMaintenance {
    private static final int TEXT = 0xFFE6ECF4, MUTED = 0xFFACB8C8, BORDER = 0xFF3B4A5D;
    private static final int CARD = 0xFF151E29, GREEN = 0xFF83D68A, AMBER = 0xFFF4BF5B;
    private static final int RED = 0xFFFF697F;
    private static final long GIB = 1L << 30, MIB = 1L << 20;

    private final Context context;
    private final boolean russian;
    private final Locale locale;

    private CoopAdminMaintenance(Context context, boolean russian) {
        this.context = context;
        this.russian = russian;
        locale = russian ? new Locale("ru") : Locale.ENGLISH;
    }

    static View overview(Context context, boolean russian, JSONObject data, Runnable openDiskDetails) {
        return new CoopAdminMaintenance(context, russian).overview(data, openDiskDetails);
    }

    static View diskDetails(Context context, boolean russian, JSONObject data, Runnable goBack) {
        return new CoopAdminMaintenance(context, russian).diskDetails(data, goBack);
    }

    private View overview(JSONObject data, Runnable openDiskDetails) {
        LinearLayout result = column();
        LinearLayout heading = row();
        heading.setGravity(Gravity.CENTER_VERTICAL);
        String state = data.optString("status", "no_data");
        heading.addView(text(tr("Обслуживание", "Maintenance"), 20, TEXT, true),
                new LinearLayout.LayoutParams(0, -2, 1f));
        TextView pill = text(stateLabel(state), 11, stateColor(state), true);
        pill.setPadding(dp(8), dp(4), dp(8), dp(4));
        pill.setBackground(background(CARD, stateColor(state)));
        heading.addView(pill, new LinearLayout.LayoutParams(-2, -2));
        append(result, heading, 0);
        append(result, text(tr("Общие ресурсы ВДС", "Shared server resources"), 11, MUTED, false), 4);
        String reason = data.optString("reason", "initializing");
        JSONObject disk = data.optJSONObject("disk");
        JSONObject usage = disk == null ? null : disk.optJSONObject("game");
        JSONObject history = data.optJSONObject("cpu");
        JSONObject memory = data.optJSONObject("memory");
        LinearLayout metrics = group();
        LinearLayout cpu = metric(tr("Процессор", "Processor"), percentLabel(history),
                percent(history), reason.startsWith("cpu_") ? stateColor(state) : GREEN, BORDER);
        if (history != null) {
            JSONArray points = history.optJSONArray("history");
            if (points != null && points.length() > 1) {
                append(cpu, text(tr("За 15 минут", "Last 15 minutes"), 10, MUTED, false), 4);
                append(cpu, new History(context, points, history.optInt("window_seconds", 900)), 2, dp(18));
            }
        }
        groupItem(metrics, cpu);
        LinearLayout ramCard = metric(tr("Оперативная память", "RAM"), memoryLabel(memory), percent(memory),
                reason.startsWith("memory_") ? stateColor(state) : AMBER, BORDER);
        append(ramCard, text(tr("Запас ", "Available ") + bytes(available(memory)), 11, MUTED, false), 4);
        groupItem(metrics, ramCard);
        String diskState = usage == null ? "no_data" : usage.optString("status", "no_data");
        LinearLayout game = metric(tr("Игровой диск", "Game disk"), percentLabel(usage), percent(usage),
                stateColor(diskState), "critical".equals(diskState) ? RED : BORDER);
        append(game, text(tr("Свободно ", "Free ") + bytes(available(usage)), 11, MUTED, false), 4);
        groupItem(metrics, game);
        append(result, metrics, 10);

        LinearLayout bottom = group();
        LinearLayout services = card();
        append(services, text(tr("Службы Collapse of Worlds", "Collapse of Worlds services"), 15, TEXT, true), 0);
        JSONObject checks = data.optJSONObject("services");
        serviceLine(services, tr("Игровой API", "Game API"), checks, "game_api");
        serviceLine(services, tr("Сайт и кабинет", "Website and account panel"), checks, "website");
        detailLine(services, tr("Аптайм ВДС", "Server uptime"), uptime(data.optLong("uptime_seconds", -1)), MUTED);
        groupItem(bottom, services);
        LinearLayout next = card();
        append(next, text(tr("Что сделать", "What to do"), 15, TEXT, true), 0);
        append(next, text(advice(reason), 12, stateColor(state), false), 9);
        append(next, action(tr("Что занимает место  →", "What uses disk space  →"), openDiskDetails), 10);
        groupItem(bottom, next);
        append(result, bottom, 9);
        checkedAt(result, data);
        return result;
    }

    private View diskDetails(JSONObject data, Runnable goBack) {
        LinearLayout result = column();
        append(result, action(tr("‹  Обслуживание", "‹  Maintenance"), goBack), 0);
        LinearLayout details = card();
        append(details, text(tr("Что занимает место", "What uses disk space"), 16, TEXT, true), 0);
        if ("pending".equals(data.optString("status"))) {
            append(details, text(tr("Подсчёт ещё идёт. Обновите страницу.",
                    "Still calculating. Refresh this screen."), 12, MUTED, false), 8);
        } else {
            JSONObject disk = data.optJSONObject("disk");
            JSONObject game = disk == null ? null : disk.optJSONObject("game");
            JSONObject system = disk == null ? null : disk.optJSONObject("system");
            detailLine(details, tr("Свободно на игровом диске", "Game disk free"), bytes(available(game)), TEXT);
            detailLine(details, tr("Свободно на системном диске", "System disk free"), bytes(available(system)), TEXT);
            JSONObject groups = data.optJSONObject("groups");
            append(details, text(tr("Каталоги игры", "Game directories"), 14, TEXT, true), 12);
            detailLine(details, tr("Кэш", "Cache"), groupSize(groups, "cache"), TEXT);
            detailLine(details, tr("Логи", "Logs"), groupSize(groups, "logs"), TEXT);
            detailLine(details, tr("Сборки", "Builds"), groupSize(groups, "builds"), TEXT);
        }
        append(result, details, 9);
        checkedAt(result, data);
        return result;
    }

    private void serviceLine(LinearLayout panel, String title, JSONObject checks, String key) {
        String state = checks == null ? "" : checks.optString(key);
        String label;
        int color;
        switch (state) {
            case "ok": label = tr("Отвечает", "Responding"); color = GREEN; break;
            case "down": label = tr("Не отвечает", "Unresponsive"); color = RED; break;
            default: label = tr("Нет данных", "No data"); color = MUTED;
        }
        detailLine(panel, title, label, color);
    }

    private void detailLine(LinearLayout panel, String label, String value, int color) {
        LinearLayout line = row();
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.addView(text(label, 12, MUTED, false), new LinearLayout.LayoutParams(0, -2, 1f));
        TextView status = text(value, 12, color, true);
        status.setPadding(dp(6), 0, 0, 0);
        line.addView(status, new LinearLayout.LayoutParams(-2, -2));
        append(panel, line, 7);
    }

    private String stateLabel(String state) {
        switch (state) {
            case "critical": return tr("Критично", "Critical");
            case "attention": return tr("Внимание", "Attention");
            case "normal": return tr("Норма", "Normal");
            default: return tr("Нет свежих данных", "No fresh data");
        }
    }

    private static int stateColor(String state) {
        switch (state) {
            case "critical": return RED;
            case "attention": return AMBER;
            case "normal": return GREEN;
            default: return MUTED;
        }
    }

    private String advice(String reason) {
        switch (reason) {
            case "game_disk_critical":
            case "game_disk_attention":
                return tr("На игровом диске мало места. Проверьте кэш, логи и сборки.",
                        "Game disk space is low. Check caches, logs and builds.");
            case "system_disk_critical":
            case "system_disk_attention":
                return tr("На системном диске мало места. Проверьте его состояние на ВДС.",
                        "System disk space is low. Check its usage on the server.");
            case "cpu_critical":
            case "cpu_attention":
                return tr("Высокая нагрузка на процессор держится несколько минут. Проверьте активные матчи.",
                        "CPU load stayed high for several minutes. Check active matches.");
            case "memory_critical":
            case "memory_attention":
                return tr("Заканчивается доступная память. Проверьте нагрузку служб на ВДС.",
                        "Available memory is running low. Check service usage on the server.");
            case "game_api_down":
                return tr("Проверка игрового API не прошла. Проверьте службу на ВДС.",
                        "The game API check failed. Check its service on the server.");
            case "website_down":
                return tr("Сайт или кабинет не отвечает. Проверьте службу сайта на ВДС.",
                        "The website or account panel is unresponsive. Check the web service.");
            case "none":
                return tr("Службы отвечают. Запас ресурсов в норме.",
                        "Services are responding. Resource headroom is normal.");
            default:
                return tr("Нет свежих показаний. Обновите экран через несколько секунд.",
                        "No fresh measurements. Refresh in a few seconds.");
        }
    }

    private void checkedAt(LinearLayout result, JSONObject data) {
        long sampled = data.optLong("sampled_at", 0);
        if (sampled <= 0 || sampled > Long.MAX_VALUE / 1000L) return;
        String value = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, locale)
                .format(new Date(sampled * 1000L));
        append(result, text(tr("Проверено ", "Checked ") + value, 10, MUTED, false), 8);
    }

    private LinearLayout metric(String heading, String value, double percent, int accent, int edge) {
        LinearLayout box = column();
        box.setBackground(background(CARD, edge));
        box.setPadding(dp(9), dp(8), dp(9), dp(8));
        append(box, text(heading, 12, TEXT, true), 0);
        append(box, text(value, 19, TEXT, true), 3);
        if (!Double.isNaN(percent)) {
            ProgressBar bar = new ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal);
            bar.setMax(100);
            bar.setProgress((int) Math.round(percent));
            bar.setProgressTintList(ColorStateList.valueOf(accent));
            bar.setProgressBackgroundTintList(ColorStateList.valueOf(BORDER));
            bar.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            append(box, bar, 4, dp(8));
        }
        return box;
    }

    private String percentLabel(JSONObject data) {
        double value = percent(data);
        return Double.isNaN(value) ? "—" : String.format(locale, "%.0f%%", value);
    }

    private static double percent(JSONObject data) {
        double value = data == null ? Double.NaN : data.optDouble("percent", Double.NaN);
        return value >= 0 && value <= 100 ? value : Double.NaN;
    }

    private static long available(JSONObject data) {
        return data == null ? -1 : data.optLong("available_bytes", -1);
    }

    private String memoryLabel(JSONObject memory) {
        long total = memory == null ? 0 : memory.optLong("total_bytes", 0);
        long free = available(memory);
        if (total <= 0 || free < 0 || free > total) return "—";
        return String.format(locale, "%.1f / %.1f %s", (double) (total - free) / GIB,
                (double) total / GIB, tr("ГБ", "GB"));
    }

    private String bytes(long value) {
        if (value < 0) return "—";
        if (value >= GIB / 10) return String.format(locale, "%.1f %s", (double) value / GIB, tr("ГБ", "GB"));
        return String.format(locale, "%.0f %s", (double) value / MIB, tr("МБ", "MB"));
    }

    private String groupSize(JSONObject groups, String key) {
        return bytes(groups == null ? -1 : groups.optLong(key, -1));
    }

    private String uptime(long seconds) {
        if (seconds < 0) return "—";
        long days = seconds / 86400, hours = seconds % 86400 / 3600;
        if (days > 0) return days + tr(" д ", " d ") + hours + tr(" ч", " h");
        return hours + tr(" ч ", " h ") + seconds % 3600 / 60 + tr(" мин", " min");
    }

    private LinearLayout group() {
        return context.getResources().getConfiguration().screenWidthDp < 560 ? column() : row();
    }

    private void groupItem(LinearLayout group, View item) {
        if (group.getOrientation() == LinearLayout.VERTICAL) {
            append(group, item, group.getChildCount() > 0 ? 7 : 0);
            return;
        }
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, -1, 1f);
        if (group.getChildCount() > 0) params.setMarginStart(dp(7));
        group.addView(item, params);
    }

    private LinearLayout card() {
        LinearLayout box = column();
        box.setBackground(background(CARD, BORDER));
        box.setPadding(dp(10), dp(9), dp(10), dp(9));
        return box;
    }

    private void append(LinearLayout parent, View view, int top) {
        append(parent, view, top, -2);
    }

    private void append(LinearLayout parent, View view, int top, int height) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, height);
        params.topMargin = dp(top);
        parent.addView(view, params);
    }

    private TextView action(String title, Runnable onClick) {
        TextView button = text(title, 12, TEXT, true);
        button.setMinHeight(dp(43));
        button.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        button.setPadding(dp(9), dp(4), dp(9), dp(4));
        button.setBackground(background(0xFF1C2937, BORDER));
        button.setFocusable(true);
        CoopUiClick.bind(button, view -> onClick.run());
        return button;
    }

    private TextView text(String label, int size, int color, boolean bold) {
        TextView view = new TextView(context);
        view.setText(label);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        return view;
    }

    private GradientDrawable background(int fill, int edge) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fill);
        drawable.setCornerRadius(dp(9));
        drawable.setStroke(dp(1), edge);
        return drawable;
    }

    private LinearLayout row() {
        LinearLayout view = new LinearLayout(context);
        view.setOrientation(LinearLayout.HORIZONTAL);
        view.setBaselineAligned(false);
        return view;
    }

    private LinearLayout column() {
        LinearLayout view = new LinearLayout(context);
        view.setOrientation(LinearLayout.VERTICAL);
        return view;
    }

    private String tr(String ru, String en) { return russian ? ru : en; }
    private int dp(int value) { return Math.round(value * context.getResources().getDisplayMetrics().density); }

    private static final class History extends View {
        private final JSONArray points;
        private final int windowSeconds;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        History(Context context, JSONArray points, int seconds) {
            super(context);
            this.points = points;
            windowSeconds = Math.max(1, seconds);
            paint.setStrokeWidth(2 * context.getResources().getDisplayMetrics().density);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setColor(GREEN);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float lastX = -1, lastY = -1;
            for (int i = 0; i < points.length(); i++) {
                JSONObject point = points.optJSONObject(i);
                double usage = percent(point);
                if (Double.isNaN(usage)) {
                    lastX = -1;
                    continue;
                }
                float x = getWidth() * (1 - Math.min(windowSeconds,
                        Math.max(0, point.optInt("seconds_ago"))) / (float) windowSeconds);
                float y = getHeight() * (.9f - .8f * (float) usage / 100);
                if (lastX >= 0) canvas.drawLine(lastX, lastY, x, y, paint);
                lastX = x;
                lastY = y;
            }
        }
    }
}
