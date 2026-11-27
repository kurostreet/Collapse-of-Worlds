package me.nillerusr;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

final class CoopCommunityPolicy {
    private static final String WEB = "https://hl2mobile.ru/support/";
    private static final int TEXT = 0xFFEEF4FF;
    private static final int MUTED = 0xFFB5C3D8;
    private static final int GOLD = 0xFFE8BC69;

    private CoopCommunityPolicy() {}

    static void open(Activity owner, boolean russian, String page) {
        String url = WEB + page + "/?lang=" + (russian ? "ru" : "en");
        try {
            owner.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException ignored) {
            Toast.makeText(owner, url, Toast.LENGTH_LONG).show();
        }
    }

    static void show(Activity owner, boolean russian, Runnable onAccept) {
        show(owner, russian, onAccept, null);
    }

    static void show(Activity owner, boolean russian, Runnable onAccept, Runnable onDismiss) {
        LinearLayout cards = new LinearLayout(owner);
        cards.setOrientation(LinearLayout.VERTICAL);
        cards.setPadding(dp(owner, 18), dp(owner, 8), dp(owner, 18), dp(owner, 8));
        section(cards, russian ? "Запрещено" : "Prohibited conduct", russian
                ? "Запрещены угрозы, травля, дискриминация, неприемлемый сексуальный контент, публикация чужих личных данных, мошенничество, читы и спам."
                : "Threats, harassment, discrimination, objectionable sexual content, sharing another person's private information, fraud, cheating and spam are prohibited.");
        section(cards, russian ? "Как защититься" : "Report or block", russian
                ? "Откройте карточку игрока, чтобы пожаловаться или заблокировать его. В общем чате и личной переписке можно пожаловаться прямо на сообщение."
                : "Open the player's profile to report or block them. Use a message's menu to report it in public or private chat.");
        section(cards, russian ? "За нарушения" : "Enforcement", russian
                ? "За нарушения возможны ограничения чата и совместной игры. Для обжалования напишите на kuro.street.inc@gmail.com, указав игровой ID."
                : "Violations may restrict chat or co-op access. To appeal, email kuro.street.inc@gmail.com with your player ID.");
        if (onAccept != null) {
            TextView terms = label(owner, russian ? "Открыть условия использования ↗" : "Open terms of use ↗", 14, GOLD);
            terms.setPadding(0, dp(owner, 6), 0, dp(owner, 8));
            CoopUiClick.bind(terms, view -> open(owner, russian, "terms"));
            cards.addView(terms);
        }
        ScrollView scroll = new ScrollView(owner);
        scroll.setFillViewport(false);
        scroll.addView(cards, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        CoopUiClick.Builder dialog = new CoopUiClick.Builder(owner);
        dialog.setTitle(russian ? "Правила сообщества" : "Community rules").setView(scroll);
        if (onAccept == null) {
            dialog.setPositiveButton(russian ? "Закрыть" : "Close", CoopUiClick.dialog(null));
        } else {
            dialog.setNegativeButton(russian ? "Назад" : "Back", CoopUiClick.dialog(null));
            dialog.setPositiveButton(russian ? "Принять правила и условия" : "Accept rules and terms",
                    CoopUiClick.dialog((window, which) -> onAccept.run()));
        }
        AlertDialog window = dialog.create();
        if (onDismiss != null) window.setOnDismissListener(ignored -> onDismiss.run());
        window.show();
    }

    private static void section(LinearLayout parent, String title, String body) {
        Activity owner = (Activity) parent.getContext();
        LinearLayout card = new LinearLayout(owner);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(owner, 12), dp(owner, 9), dp(owner, 12), dp(owner, 9));
        GradientDrawable background = new GradientDrawable();
        background.setColor(0xFF162237);
        background.setCornerRadius(dp(owner, 9));
        background.setStroke(dp(owner, 1), 0xFF40516D);
        card.setBackground(background);
        TextView caption = label(owner, title, 16, TEXT);
        caption.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        card.addView(caption);
        TextView paragraph = label(owner, body, 14, MUTED);
        paragraph.setPadding(0, dp(owner, 4), 0, 0);
        card.addView(paragraph);
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        size.bottomMargin = dp(owner, 8);
        parent.addView(card, size);
    }

    private static TextView label(Activity owner, String value, int size, int color) {
        TextView text = new TextView(owner);
        text.setText(value);
        text.setTextColor(color);
        text.setTextSize(size);
        return text;
    }

    private static int dp(Activity owner, int value) {
        return Math.round(owner.getResources().getDisplayMetrics().density * value);
    }
}
