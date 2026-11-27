"""Public, bilingual Collapse of Worlds documents with one styles and navigation system."""

from html import escape

CONTACT = "kuro.street.inc@gmail.com"
LINKS = (
    ("terms", "Условия использования", "Terms of use"),
    ("privacy", "Конфиденциальность", "Privacy"),
    ("rules", "Правила сообщества", "Community rules"),
    ("delete-account", "Удаление аккаунта", "Delete account"),
)
CONTACT_LINK = f'<a href="mailto:{CONTACT}">{CONTACT}</a>'


def card(title, *paragraphs, important=False):
    cls = "legal-card important" if important else "legal-card"
    return f'<section class="{cls}"><h2>{title}</h2>' + ''.join(f"<p>{p}</p>" for p in paragraphs) + "</section>"


COPY = {
    "terms": (
        (
            "Условия использования Collapse of Worlds: The Gordon Brothers.",
            card("Лицензия и доступ к игре", "Разрешается установить и использовать приложение для личной игры на неисключительной основе. Сторонние компоненты регулируются собственными лицензиями. Для сетевых функций понадобится аккаунт с подтверждённой почтой. Доступность сетевых функций зависит от соединения и состояния серверов.")
            + card("Сообщество и ваш профиль", 'При публикации сообщений, сведений профиля и других материалов соблюдайте <a href="/support/rules/">правила сообщества</a>. Публикуйте только сведения и материалы, которыми имеете право делиться.')
            + card("Модерация и связь", "Нарушения могут повлечь ограничение чата или сетевого доступа. Для обжалования укажите игровой ID и обстоятельства решения.", CONTACT_LINK)
            + card("Данные и удаление", '<a href="/support/privacy/">Политика конфиденциальности</a> описывает хранение данных. <a href="/support/delete-account/">Удаление аккаунта</a> доступно в игре и на сайте.'),
        ),
        (
            "Terms of use for Collapse of Worlds: The Gordon Brothers.",
            card("Licence and access", "You may install and use the app for personal play on a non-exclusive basis. Third-party components are subject to their own licences. Online features require an account with a verified email. Availability depends on your connection and the game services.")
            + card("Community and your profile", 'Follow the <a href="/support/rules/">community rules</a> when sharing messages, profile information and other content. Share only information and material that you are entitled to use.')
            + card("Moderation and contact", "Violations may result in chat or online access restrictions. To appeal, provide your player ID and the circumstances of the decision.", CONTACT_LINK)
            + card("Your data", 'See the <a href="/support/privacy/">privacy policy</a> for our data practices. You can start <a href="/support/delete-account/">account deletion</a> in the game or on the website.'),
        ),
    ),
    "privacy": (
        (
            "Что используется для работы аккаунта, кооператива, общения и кабинета поддержки.",
            card("Аккаунт и прогресс", "Мы храним почту для входа по одноразовому коду, игровой ID, имя, настройки оформления, аватар, прогресс кампании и сведения об активности. Сессии входа и технические идентификаторы помогают связать профиль с игрой и защитить доступ.")
            + card("Общение и модерация", "Сервер обрабатывает общий чат, личные сообщения, заявки, список друзей и блокировки. Для кооператива обрабатываются состав лобби и состояние сетевой сессии. Жалобы, решения и связанные записи нужны для модерации.")
            + card("Голосовой чат", "При включении голосового чата игра запрашивает доступ к микрофону для передачи аудио участникам. Разрешение можно отозвать в настройках Android.")
            + card("Сайт и сторонние сервисы", "Кабинет использует cookie сессии. Почтовый сервис доставляет коды входа и удаления. При использовании функций Google Play магазин обрабатывает данные по собственным правилам. Оператор сервера обрабатывает сетевые запросы и служебные журналы для эксплуатации сервиса.")
            + card("Платежи и хранение", "Кабинет поддержки хранит сведения о заявках и подтверждениях платежей. Профиль и связанный игровой прогресс хранятся до удаления аккаунта. Записи подтверждённых операций могут храниться отдельно для учёта и предотвращения повторного зачёта платежей.")
            + card("Удаление и связь", 'Начните <a href="/support/delete-account/">удаление аккаунта</a> на сайте или в настройках игры. После проверки кода удаляются профиль, доступ, игровой прогресс и связанные записи общения. Записи о подтверждённых операциях отделяются от профиля.', "Вопросы о данных направляйте на " + CONTACT_LINK + "."),
        ),
        (
            "How we use data for accounts, co-op, social features and the support cabinet.",
            card("Account and progress", "We store your email for one-time codes, player ID, name, appearance settings, avatar, campaign progress and activity. Session credentials and technical identifiers link your game account and help protect access.")
            + card("Communication and moderation", "The server processes public chat, direct messages, requests, friends and blocks. Co-op processes lobby membership and session state. Reports, decisions and related records are used for moderation.")
            + card("Voice chat", "When you enable voice chat, the app requests microphone access to transmit audio to participants. You can revoke access in Android settings.")
            + card("Website and other services", "The support cabinet uses a session cookie. A mail provider delivers sign-in and deletion codes. When you use Google Play features, Google processes data under its own rules. The hosting operator processes network requests and service logs to run the service.")
            + card("Payments and retention", "The support cabinet keeps payment requests and confirmation records. Account and game progress data stay until deletion. Confirmed transaction records can be kept separately for accounting and to prevent duplicate credits.")
            + card("Deletion and contact", 'Start <a href="/support/delete-account/">account deletion</a> on the site or in the game settings. After code verification, the profile, access, campaign progress and associated communication records are removed. Confirmed transaction records are detached from the profile.', "For data enquiries contact " + CONTACT_LINK + "."),
        ),
    ),
    "rules": (
        (
            "Основные правила для чата, профилей и совместной игры.",
            card("Запрещено", "Угрозы, травля, преследование и дискриминация. Сексуальный и иной неприемлемый контент, публикация чужих личных данных, мошенничество, спам и вредоносные ссылки. Читы и действия, мешающие нормальной игре.")
            + card("Как защититься", "В карточке игрока выберите «Пожаловаться» или «Заблокировать». В общем чате и личных сообщениях можно пожаловаться через меню рядом с сообщением.")
            + card("За нарушения", "Модератор может ограничить чат или доступ к сетевой игре. Жалобы рассматриваются с учётом обстоятельств. Для обжалования укажите игровой ID и решение, которое хотите оспорить.", CONTACT_LINK),
        ),
        (
            "Rules for chat, profiles and co-op play.",
            card("Prohibited conduct", "Threats, bullying, harassment and discrimination. Sexual and other objectionable content, posting other people's private information, fraud, spam and harmful links. Cheats and conduct that disrupt normal play.")
            + card("Report or block", "Open a player's profile and select Report or Block. To report a public or private message, use the menu next to it.")
            + card("Enforcement", "Moderators may restrict chat or online play. Reports are considered in context. To appeal, include your player ID and the decision you would like us to review.", CONTACT_LINK),
        ),
    ),
    "delete-account": (
        (
            "Войдите по почте, привязанной к аккаунту, затем подтвердите удаление отдельным кодом.",
            card("Что удаляется", "Профиль, прогресс кампании, настройки аккаунта, связанные сообщения и отношения с другими игроками. Доступ к профилю и его преимуществам прекращается. Действие необратимо.", important=True)
            + card("Что может храниться дальше", "Сведения о подтверждённых операциях могут храниться без привязки к профилю для учёта и предотвращения повторного зачёта.", 'Подробнее в <a href="/support/privacy/">политике конфиденциальности</a>.'),
        ),
        (
            "Sign in with your account email, then confirm deletion with a separate code.",
            card("What is deleted", "Your profile, campaign progress, account settings, associated messages and player relationships. The deletion also ends access to the profile and its benefits. It cannot be undone.", important=True)
            + card("What may be retained", "Records of confirmed transactions may be kept without a link to your profile for accounting and to prevent duplicate credits.", 'See the <a href="/support/privacy/">privacy policy</a>.'),
        ),
    ),
}


def label(ru, en):
    return f'<span data-ru="{escape(ru)}" data-en="{escape(en)}">{escape(ru)}</span>'


def delete_form():
    email = label("Почта аккаунта", "Account email")
    code = label("Код входа", "Sign-in code")
    remove = label("Код удаления", "Deletion code")
    confirm = label("Понимаю, что удаление необратимо", "I understand that deletion cannot be undone")
    return f"""<section class="legal-card"><form class="legal-form" id="delete-flow">
<fieldset><label>{email}<input name="email" type="email" autocomplete="email" required maxlength="254"></label>
<button type="submit">{label("Получить код входа", "Get sign-in code")}</button></fieldset>
<fieldset hidden disabled><label>{code}<input name="loginCode" inputmode="numeric" autocomplete="one-time-code" pattern="[0-9]{{6}}" maxlength="6" required></label>
<button type="submit">{label("Войти", "Sign in")}</button></fieldset>
<fieldset hidden disabled><button type="submit">{label("Запросить код удаления", "Request deletion code")}</button></fieldset>
<fieldset hidden disabled><label>{remove}<input name="deleteCode" inputmode="numeric" autocomplete="one-time-code" pattern="[0-9]{{6}}" maxlength="6" required></label>
<label class="check"><input type="checkbox" required>{confirm}</label>
<button type="submit" class="destructive">{label("Удалить аккаунт", "Delete account")}</button></fieldset>
<button type="button" id="delete-restart">{label("Начать заново", "Start again")}</button>
</form><p id="delete-status" role="status" aria-live="polite"></p>
<noscript><p>Для подтверждения удаления включите JavaScript или обратитесь на {CONTACT_LINK}.</p></noscript></section>"""


def page(key):
    _, ru, en = next(link for link in LINKS if link[0] == key)
    nav = "".join(
        f'<a href="/support/{slug}/"{" aria-current=page" if slug == key else ""}>{label(r, e)}</a>'
        for slug, r, e in LINKS
    )
    localized = "".join(
        f'<div data-lang="{lang}"{" hidden" if lang == "en" else ""}><p class="legal-lead">{lead}</p>{body}</div>'
        for lang, (lead, body) in zip(("ru", "en"), COPY[key])
    )
    form = delete_form() if key == "delete-account" else ""
    return f"""<!doctype html>
<html lang="ru">
<head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>{escape(ru)} · Collapse of Worlds</title><link rel="stylesheet" href="/support/legal.css">
<script src="/support/legal.js" defer></script></head>
<body><div class="legal-frame">
<header class="legal-head"><a href="/support/">Collapse of Worlds</a>
<div class="legal-nav"><button type="button" data-language="ru" aria-pressed="true">RU</button>
<button type="button" data-language="en" aria-pressed="false">EN</button></div></header>
<nav class="legal-nav" aria-label="Документы / Documents">{nav}</nav>
<main><h1>{label(ru, en)}</h1>{localized}{form}</main>
<footer class="legal-footer">{CONTACT_LINK}</footer>
</div></body></html>
"""
