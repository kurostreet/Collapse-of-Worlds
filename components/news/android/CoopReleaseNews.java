package me.nillerusr;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.SystemClock;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.text.DateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Release notes from the game API, with a separately verified Play update action. */
final class CoopReleaseNews {
    private static final ExecutorService NETWORK = Executors.newFixedThreadPool(2);
    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;
    private static final int PANEL = 0xFF101824;
    private static final int CARD = 0xFF182230;
    private static final int BORDER = 0xFF38495D;
    private static final int TEXT = 0xFFF0F4FA;
    private static final int MUTED = 0xFFB3C1D0;
    private static final int GOLD = 0xFFFFCB76;
    private static final int RED = 0xFFC33350;
    private static final int PINK = 0xFFFFABB9;
    private static final long CHECK_INTERVAL_MS = 60000;

    interface UpdateResult { void complete(int versionCode); }

    private final Activity activity;
    private final CoopSocialApi api;
    private final SharedPreferences preferences;
    private Bell bell;
    private JSONObject feed;
    private long lastCheck = -CHECK_INTERVAL_MS;
    private boolean checking;
    private boolean unavailable;
    private int updateCode;
    private Dialog inbox;
    private LinearLayout articles;
    private boolean inboxRussian;

    CoopReleaseNews(Activity activity, String apiBase) {
        this.activity = activity;
        api = new CoopSocialApi(apiBase, null);
        preferences = activity.getSharedPreferences("coop_release_news", Context.MODE_PRIVATE);
    }

    View bell(boolean russian) { return new Bell(activity, russian); }

    private void refresh(boolean force) {
        long now = SystemClock.elapsedRealtime();
        if (checking || (!force && now - lastCheck < CHECK_INTERVAL_MS)) return;
        lastCheck = now;
        checking = true;
        CoopPlayUpdates.check(activity, versionCode -> activity.runOnUiThread(() -> {
            if (activity.isDestroyed()) return;
            updateCode = versionCode;
            refreshBadge();
            renderInbox();
        }));
        NETWORK.execute(() -> {
            JSONObject result = null;
            try {
                result = api.releaseNews(false);
            } catch (IOException | JSONException ignored) {
                // Keep notes from the last successful refresh available.
            }
            final JSONObject received = result;
            activity.runOnUiThread(() -> {
                checking = false;
                if (activity.isDestroyed()) return;
                unavailable = received == null;
                if (received != null) feed = received;
                refreshBadge();
                renderInbox();
            });
        });
    }

    private boolean unread() {
        return feed != null && feed.optLong("revision") > preferences.getLong("seen", 0);
    }

    private void refreshBadge() {
        if (bell != null) bell.updateBadge();
    }

    private void showInbox(boolean russian) {
        if (activity.isFinishing() || activity.isDestroyed()
                || (inbox != null && inbox.isShowing())) return;
        inboxRussian = russian;
        Dialog dialog = new Dialog(activity, android.R.style.Theme_DeviceDefault_Dialog);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout panel = column(activity);
        panel.setPadding(dp(activity, 15), dp(activity, 11), dp(activity, 15), dp(activity, 13));
        panel.setBackground(surface(activity, PANEL));
        LinearLayout header = new LinearLayout(activity);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(label(activity, word(russian, "Новости", "News"), 20, TEXT, true),
                new LinearLayout.LayoutParams(0, WRAP, 1));
        Button close = button(activity, "×", false, dialog::dismiss);
        close.setContentDescription(word(russian, "Закрыть", "Close"));
        header.addView(close, new LinearLayout.LayoutParams(dp(activity, 43), dp(activity, 40)));
        panel.addView(header);
        ScrollView scroll = new ScrollView(activity);
        scroll.setFillViewport(true);
        articles = column(activity);
        scroll.addView(articles, new ScrollView.LayoutParams(MATCH, WRAP));
        panel.addView(scroll, new LinearLayout.LayoutParams(MATCH, 0, 1));
        inbox = dialog;
        dialog.setContentView(panel);
        dialog.setOnDismissListener(ignored -> {
            if (inbox == dialog) {
                inbox = null;
                articles = null;
            }
        });
        dialog.show();
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(android.graphics.Color.TRANSPARENT));
            android.util.DisplayMetrics display = activity.getResources().getDisplayMetrics();
            window.setLayout(Math.min(dp(activity, 650), display.widthPixels * 9 / 10),
                    Math.min(dp(activity, 470), display.heightPixels * 9 / 10));
        }
        renderInbox();
        refresh(true);
    }

    private void renderInbox() {
        if (inbox == null || !inbox.isShowing()) return;
        articles.removeAllViews();
        if (updateCode > 0) {
            add(articles, button(activity, word(inboxRussian,
                    "Обновить в Google Play", "Update in Google Play"), true,
                    () -> CoopPlayUpdates.open(activity)), 8);
        }
        JSONArray entries = feed == null ? null : feed.optJSONArray("items");
        if (entries == null || entries.length() == 0) {
            String message = unavailable
                    ? word(inboxRussian, "Не удалось загрузить новости", "Could not load news")
                    : feed == null ? word(inboxRussian, "Загружаем новости…", "Loading news…")
                    : word(inboxRussian, "Пока нет новостей", "No news yet");
            add(articles, label(activity, message, 14, MUTED, false), 12);
        } else {
            Locale locale = inboxRussian ? Locale.forLanguageTag("ru-RU") : Locale.US;
            DateFormat dates = DateFormat.getDateInstance(DateFormat.MEDIUM, locale);
            for (int i = 0; i < entries.length(); i++) {
                JSONObject item = entries.optJSONObject(i);
                if (item == null) continue;
                LinearLayout card = card(activity);
                String meta = item.optString("version_name") + " · "
                        + dates.format(new Date(item.optLong("published_at") * 1000L));
                card.addView(label(activity, meta, 12, GOLD, true));
                add(card, label(activity, item.optString(inboxRussian ? "title" : "title_en"), 16, TEXT, true), 5);
                add(card, label(activity, item.optString(inboxRussian ? "notes" : "notes_en"), 14, TEXT, false), 4);
                add(articles, card, 8);
            }
            if (unread()) {
                preferences.edit().putLong("seen", feed.optLong("revision")).apply();
                refreshBadge();
            }
        }
        if (unavailable) {
            add(articles, button(activity, word(inboxRussian, "Повторить", "Retry"),
                    false, () -> refresh(true)), 8);
        }
    }

    private final class Bell extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path outline = new Path();
        private final boolean russian;
        private final Runnable poll = new Runnable() {
            @Override public void run() {
                if (!isAttachedToWindow() || !hasWindowFocus()) return;
                refresh(false);
                postDelayed(this, CHECK_INTERVAL_MS);
            }
        };

        Bell(Context context, boolean russian) {
            super(context);
            this.russian = russian;
            setFocusable(true);
            CoopUiClick.bind(this, ignored -> showInbox(russian));
            updateBadge();
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            bell = this;
            resumePolling();
        }

        @Override protected void onDetachedFromWindow() {
            removeCallbacks(poll);
            if (bell == this) bell = null;
            super.onDetachedFromWindow();
        }

        @Override public void onWindowFocusChanged(boolean focused) {
            super.onWindowFocusChanged(focused);
            removeCallbacks(poll);
            if (focused) resumePolling();
        }

        @Override public CharSequence getAccessibilityClassName() {
            return Button.class.getName();
        }

        private void resumePolling() {
            removeCallbacks(poll);
            if (hasWindowFocus()) poll.run();
        }

        void updateBadge() {
            boolean highlighted = unread() || updateCode > 0;
            String title = word(russian, "Новости", "News");
            if (updateCode > 0) title += word(russian, ". Доступно обновление", ". Update available");
            else if (unread()) title += word(russian, ". Есть новые записи", ". Unread news");
            setContentDescription(title);
            setSelected(highlighted);
            invalidate();
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float size = Math.min(getWidth(), getHeight()) * .71f;
            canvas.save();
            canvas.translate((getWidth() - size) / 2, (getHeight() - size) / 2);
            canvas.scale(size / 24, size / 24);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setStrokeWidth(1.8f);
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(isSelected() ? GOLD : TEXT);
            outline.reset();
            outline.moveTo(5, 16.5f);
            outline.cubicTo(7, 14, 7, 12, 7, 9);
            outline.cubicTo(7, 3, 17, 3, 17, 9);
            outline.cubicTo(17, 12, 17, 14, 19, 16.5f);
            outline.close();
            canvas.drawPath(outline, paint);
            canvas.drawArc(10, 17, 14, 21, 5, 170, false, paint);
            if (isSelected()) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(updateCode > 0 ? GOLD : PINK);
                canvas.drawCircle(21, 3, 2.6f, paint);
            }
            canvas.restore();
        }
    }

    static View adminView(Activity activity, CoopSocialApi api, boolean russian) {
        return new Editor(activity, api, russian);
    }

    private static final class Editor extends LinearLayout {
        private final Activity activity;
        private final CoopSocialApi api;
        private final boolean russian;
        private final EditText code;
        private final EditText version;
        private final EditText title;
        private final EditText notes;
        private final EditText titleEn;
        private final EditText notesEn;
        private final Button choose;
        private final Button publish;
        private final TextView status;
        private JSONArray entries;
        private long revision;
        private boolean busy;

        Editor(Activity activity, CoopSocialApi api, boolean russian) {
            super(activity);
            this.activity = activity;
            this.api = api;
            this.russian = russian;
            setOrientation(VERTICAL);

            LinearLayout form = card(activity);
            LinearLayout actions = new LinearLayout(activity);
            choose = button(activity, tr("Записи", "Published news"), false, this::choose);
            actions.addView(choose, new LayoutParams(0, WRAP, 1));
            actions.addView(button(activity, tr("Новая запись", "New entry"), false, () -> fill(null)),
                    new LayoutParams(0, WRAP, 1));
            form.addView(actions);
            LinearLayout versionRow = new LinearLayout(activity);
            code = field(tr("Код сборки", "Version code"), 10, InputType.TYPE_CLASS_NUMBER);
            version = field(tr("Версия", "Version name"), 32, InputType.TYPE_CLASS_TEXT);
            versionRow.addView(code, new LayoutParams(0, WRAP, 1));
            versionRow.addView(version, new LayoutParams(0, WRAP, 1));
            add(form, versionRow, 6);

            LinearLayout languages = new LinearLayout(activity);
            LinearLayout ru = column(activity);
            LinearLayout en = column(activity);
            ru.setPadding(0, 0, dp(activity, 4), 0);
            en.setPadding(dp(activity, 4), 0, 0, 0);
            title = field(tr("Заголовок · RU", "Title · RU"), 100, InputType.TYPE_CLASS_TEXT);
            titleEn = field(tr("Заголовок · EN", "Title · EN"), 100, InputType.TYPE_CLASS_TEXT);
            int multiline = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE;
            notes = field(tr("Что изменилось · RU", "Changes · RU"), 1000, multiline);
            notesEn = field(tr("Что изменилось · EN", "Changes · EN"), 1000, multiline);
            ru.addView(title);
            ru.addView(notes);
            en.addView(titleEn);
            en.addView(notesEn);
            languages.addView(ru, new LayoutParams(0, WRAP, 1));
            languages.addView(en, new LayoutParams(0, WRAP, 1));
            add(form, languages, 6);

            publish = button(activity, tr("Опубликовать", "Publish"), true, this::publish);
            add(form, publish, 8);
            status = label(activity, "", 13, MUTED, false);
            status.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
            add(form, status, 6);
            addView(form);
            load();
        }

        private EditText field(String hint, int limit, int inputType) {
            EditText input = new EditText(activity);
            input.setTextColor(TEXT);
            input.setHintTextColor(MUTED);
            input.setTextSize(13);
            input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(limit)});
            input.setInputType(inputType);
            input.setHint(hint);
            if ((inputType & InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0) {
                input.setMinLines(3);
                input.setGravity(Gravity.TOP | Gravity.START);
            } else input.setSingleLine(true);
            return input;
        }

        private void load() {
            if (busy) return;
            busy(true);
            execute(null);
        }

        private void choose() {
            if (busy) return;
            if (entries == null || entries.length() == 0) {
                load();
                return;
            }
            String[] names = new String[entries.length()];
            for (int i = 0; i < names.length; i++) {
                JSONObject item = entries.optJSONObject(i);
                names[i] = item.optString("version_name") + " · "
                        + item.optString(russian ? "title" : "title_en");
            }
            new CoopUiClick.Builder(activity, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                    .setTitle(tr("Опубликованные записи", "Published entries"))
                    .setItems(names, CoopUiClick.dialog((dialog, which) -> fill(entries.optJSONObject(which))))
                    .setNegativeButton(tr("Закрыть", "Close"), CoopUiClick.dialog(null))
                    .show();
        }

        private void fill(JSONObject item) {
            if (busy) return;
            revision = item == null ? 0 : item.optLong("revision");
            code.setEnabled(item == null);
            code.setText(item == null ? "" : item.optString("version_code"));
            version.setText(item == null ? "" : item.optString("version_name"));
            title.setText(item == null ? "" : item.optString("title"));
            titleEn.setText(item == null ? "" : item.optString("title_en"));
            notes.setText(item == null ? "" : item.optString("notes"));
            notesEn.setText(item == null ? "" : item.optString("notes_en"));
            status.setText("");
        }

        private void publish() {
            if (busy) return;
            JSONObject data = new JSONObject();
            try {
                int number = Integer.parseInt(value(code));
                if (number < 1 || number > 2100000000
                        || !value(version).matches("[0-9][0-9A-Za-z.+-]{0,31}")
                        || value(title).isEmpty() || value(titleEn).isEmpty()
                        || value(notes).isEmpty() || value(notesEn).isEmpty())
                    throw new IllegalArgumentException();
                data.put("version_code", number);
                data.put("version_name", value(version));
                data.put("if_revision", revision);
                data.put("title", value(title));
                data.put("title_en", value(titleEn));
                data.put("notes", value(notes));
                data.put("notes_en", value(notesEn));
            } catch (IllegalArgumentException | JSONException invalid) {
                status.setText(tr("Укажите версию и заполните оба языка.", "Enter the version and both languages."));
                return;
            }
            if (data.toString().getBytes(StandardCharsets.UTF_8).length > 4096) {
                status.setText(tr("Сократите описание обновления.", "Shorten the release notes."));
                return;
            }
            busy(true);
            execute(data);
        }

        private void execute(JSONObject data) {
            NETWORK.execute(() -> {
                JSONObject response = null;
                String error = "";
                try {
                    response = data == null ? api.releaseNews(true) : api.publishReleaseNews(data);
                } catch (CoopSocialApi.Failure failure) {
                    error = failure.code;
                } catch (IOException | JSONException ignored) {
                    // The status stays visible and the same request may be retried safely.
                }
                final JSONObject result = response;
                final String code = error;
                activity.runOnUiThread(() -> {
                    if (activity.isDestroyed()) return;
                    busy(false);
                    if (result == null) {
                        status.setText("news_conflict".equals(code)
                                ? tr("Запись изменилась. Загрузите её заново через «Записи».",
                                     "This entry changed. Reload it from Published news.")
                                : tr("Не удалось связаться с сервером.", "Could not contact the server."));
                        if ("news_conflict".equals(code)) {
                            entries = null;
                        }
                        return;
                    }
                    entries = result.optJSONArray("items");
                    if (data != null) {
                        JSONObject current = null;
                        for (int i = 0; entries != null && i < entries.length(); i++) {
                            JSONObject item = entries.optJSONObject(i);
                            if (item != null && item.optInt("version_code") == data.optInt("version_code")) {
                                current = item;
                                break;
                            }
                        }
                        fill(current);
                        status.setText(tr("Опубликовано.", "Published."));
                    } else {
                        status.setText(entries == null || entries.length() == 0
                                ? tr("Пока нет опубликованных записей.", "No published entries yet.") : "");
                    }
                });
            });
        }

        private void busy(boolean value) {
            busy = value;
            choose.setEnabled(!value);
            publish.setEnabled(!value);
            if (value) status.setText(tr("Загружаем…", "Loading…"));
        }

        private String tr(String ru, String en) { return word(russian, ru, en); }
        private static String value(EditText input) { return input.getText().toString().trim(); }
    }

    private static LinearLayout column(Context context) {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private static LinearLayout card(Context context) {
        LinearLayout card = column(context);
        int padding = dp(context, 10);
        card.setPadding(padding, padding, padding, padding);
        card.setBackground(surface(context, CARD));
        return card;
    }

    private static void add(LinearLayout parent, View child, int margin) {
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(MATCH, WRAP);
        size.topMargin = dp(parent.getContext(), margin);
        parent.addView(child, size);
    }

    private static GradientDrawable surface(Context context, int color) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setStroke(dp(context, 1), BORDER);
        drawable.setCornerRadius(dp(context, 9));
        return drawable;
    }

    private static TextView label(Context context, String value, int size, int color, boolean bold) {
        TextView label = new TextView(context);
        label.setText(value);
        label.setTextSize(size);
        label.setTextColor(color);
        if (bold) label.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return label;
    }

    private static Button button(Context context, String value, boolean primary, Runnable action) {
        Button button = new Button(context);
        button.setText(value);
        button.setTextSize(13);
        button.setTextColor(TEXT);
        button.setAllCaps(false);
        button.setMinHeight(dp(context, 40));
        button.setBackground(surface(context, primary ? RED : CARD));
        CoopUiClick.bind(button, ignored -> action.run());
        return button;
    }

    private static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    private static String word(boolean russian, String ru, String en) { return russian ? ru : en; }
}
