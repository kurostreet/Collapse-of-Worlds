"use strict";

const langButtons = document.querySelectorAll("[data-language]");
const variants = document.querySelectorAll("[data-lang]");
const textLabels = document.querySelectorAll("[data-en]");
let lang = "ru";
function setLanguage(next) {
    lang = next;
    document.documentElement.lang = next;
    variants.forEach(element => { element.hidden = element.dataset.lang !== next; });
    textLabels.forEach(element => { element.textContent = element.dataset[next]; });
    langButtons.forEach(button => button.setAttribute("aria-pressed", String(button.dataset.language === next)));
    try { localStorage.setItem("hl2-support-lang", next); } catch (_) {}
}
for (const button of langButtons) {
    button.addEventListener("click", () => setLanguage(button.dataset.language));
}
try {
    const requested = new URLSearchParams(location.search).get("lang");
    if (["ru", "en"].includes(requested)) setLanguage(requested);
    else if (localStorage.getItem("hl2-support-lang") === "en") setLanguage("en");
} catch (_) {}

const form = document.getElementById("delete-flow");
if (form) {
    const status = document.getElementById("delete-status");
    const steps = [...form.querySelectorAll("fieldset")];
    const restart = document.getElementById("delete-restart");
    let step = 0;
    let challengeId = "";
    let busy = false;
    const text = (ru, en) => lang === "en" ? en : ru;

    function show(index) {
        step = index;
        steps.forEach((field, i) => {
            field.hidden = i !== index;
            field.disabled = i !== index;
        });
    }
    show(0);

    async function post(route, payload) {
        const response = await fetch("/support/api" + route, {
            method: "POST",
            credentials: "same-origin",
            headers: {"Content-Type": "application/json"},
            body: JSON.stringify(payload),
        });
        const data = await response.json();
        if (!response.ok) throw new Error(data.error || "request_failed");
        return data;
    }

    form.addEventListener("submit", async event => {
        event.preventDefault();
        const submitter = event.submitter;
        if (!submitter || busy) return;
        busy = true;
        submitter.disabled = true;
        restart.disabled = true;
        status.textContent = text("Отправляем запрос…", "Sending request…");
        try {
            if (step === 0) {
                const result = await post("/auth/challenge", {email: form.elements.email.value.trim()});
                challengeId = result.challenge_id;
                show(1);
                status.textContent = text("Код входа отправлен на почту.", "A sign-in code was sent to your email.");
            } else if (step === 1) {
                await post("/auth/verify", {challenge_id: challengeId, code: form.elements.loginCode.value});
                form.elements.loginCode.value = "";
                show(2);
                status.textContent = text("Вход подтверждён. Запросите отдельный код удаления.",
                    "Signed in. Request a separate account deletion code.");
            } else if (step === 2) {
                const result = await post("/account/delete/challenge", {});
                challengeId = result.challenge_id;
                show(3);
                status.textContent = text("Код удаления отправлен на почту.", "A deletion code was sent to your email.");
            } else {
                await post("/account/delete", {challenge_id: challengeId, code: form.elements.deleteCode.value});
                form.reset();
                form.hidden = true;
                show(-1);
                status.textContent = text("Аккаунт удалён.", "The account was deleted.");
            }
        } catch (error) {
            const expired = ["invalid_challenge", "expired_code", "challenge_expired"].includes(error.message);
            if (expired || error.message === "unauthorized") show(step === 3 && expired ? 2 : 0);
            status.textContent = error.message === "invalid_code"
                ? text("Код неверен. Проверьте письмо и попробуйте снова.", "The code is incorrect. Check your email and try again.")
                : text("Запрос не выполнен. Проверьте данные или повторите позже.",
                       "The request failed. Check the details or try again later.");
        } finally {
            busy = false;
            submitter.disabled = false;
            restart.disabled = false;
        }
    });
    restart.addEventListener("click", () => {
        form.reset();
        challengeId = "";
        show(0);
        status.textContent = "";
    });
}
