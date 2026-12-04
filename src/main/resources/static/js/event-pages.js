(function () {
    "use strict";

    const $ = (s, root = document) => root.querySelector(s);
    const showMessage = (el, message, isError = false) => {
        if (!el) return;
        el.textContent = message;
        el.hidden = false;
        el.classList.toggle("error-text", isError);
    };
    const toLocalInput = (value) => {
        if (!value) return "";
        const d = new Date(value);
        const pad = n => String(n).padStart(2, "0");
        return `${d.getFullYear()}-${pad(d.getMonth()+1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
    };
    const toOffsetIso = (value) => value ? new Date(value).toISOString() : null;
    const api = async (url, options = {}) => {
        const response = await fetch(url, {
            credentials: "same-origin",
            headers: { "Content-Type": "application/json", ...(options.headers || {}) },
            ...options
        });
        const body = await response.json().catch(() => ({}));
        if (!response.ok) throw new Error(body.message || body.detail || "保存・読み込みに失敗しました。入力内容を確認してください。");
        return body;
    };

    const formRoot = $("[data-event-form]");
    if (formRoot) {
        const companyId = formRoot.dataset.companyId;
        const eventId = formRoot.dataset.eventId;
        const editing = formRoot.dataset.mode === "edit" && eventId;
        const form = $("#event-form");
        const message = $("[data-form-message]", formRoot);
        const endpoint = `/company/${companyId}/event`;
        if (editing) {
            api(`/api/company/${companyId}/${eventId}`).then(event => {
                form.elements.eventName.value = event.eventName || "";
                form.elements.startAt.value = toLocalInput(event.startAt);
                form.elements.endAt.value = toLocalInput(event.endAt);
                form.elements.notifyAt.value = toLocalInput(event.notifyAt);
                form.elements.eventTag.value = event.eventTag || "";
                form.elements.eventMemo.value = event.eventMemo || "";
            }).catch(error => showMessage(message, error.message, true));
        }
        form.addEventListener("submit", async e => {
            e.preventDefault();
            const name = form.elements.eventName.value.trim();
            const start = form.elements.startAt.value;
            const end = form.elements.endAt.value;
            const notify = form.elements.notifyAt.value;
            if (!name || !start) {
                showMessage(message, "予定名と開始日時を入力してください。", true);
                return;
            }
            if (end && new Date(end) < new Date(start)) {
                showMessage(message, "終了日時は開始日時以降に設定してください。", true);
                return;
            }
            if (notify && new Date(notify) >= new Date(start)) {
                showMessage(message, "通知日時は開始日時より前に設定してください。", true);
                return;
            }
            const payload = {
                eventName: name,
                startAt: toOffsetIso(start),
                endAt: toOffsetIso(end),
                notifyAt: toOffsetIso(notify),
                eventTag: form.elements.eventTag.value || null,
                eventMemo: form.elements.eventMemo.value.trim() || null
            };
            const button = $("[data-submit]", form);
            button.disabled = true;
            try {
                const saved = await api(editing ? `/company/${companyId}/${eventId}/edit` : endpoint, {
                    method: "POST", body: JSON.stringify(payload)
                });
                location.href = `/company/${companyId}/${saved.eventId || eventId}`;
            } catch (error) {
                showMessage(message, error.message, true);
            } finally { button.disabled = false; }
        });
    }

    const detailRoot = $("[data-event-detail]");
    if (detailRoot) {
        const { companyId, eventId } = detailRoot.dataset;
        const message = $("[data-detail-message]", detailRoot);
        api(`/api/company/${companyId}/${eventId}`).then(event => {
            $("[data-event-name]", detailRoot).textContent = event.eventName || "";
            $("[data-company-name]", detailRoot).textContent = event.companyName || "";
            const tag = $("[data-event-tag]", detailRoot);
            if (event.eventTag) { tag.textContent = event.eventTag; tag.hidden = false; }
            const start = event.startAt ? new Date(event.startAt).toLocaleString("ja-JP") : "";
            const end = event.endAt ? new Date(event.endAt).toLocaleTimeString("ja-JP", {hour:"2-digit", minute:"2-digit"}) : "";
            $("[data-event-datetime]", detailRoot).textContent = start + (end ? ` – ${end}` : "");
            $("[data-notify-at]", detailRoot).textContent = event.notifyAt ? `通知：${new Date(event.notifyAt).toLocaleString("ja-JP")}` : "通知設定なし";
            $("[data-event-memo]", detailRoot).textContent = event.eventMemo || "メモはありません。";
            $("[data-edit-link]", detailRoot).href = `/company/${companyId}/event/${eventId}/edit`;
        }).catch(error => showMessage(message, error.message, true));

        $("[data-delete-event]", detailRoot).addEventListener("click", async () => {
            if (!confirm("この予定を削除しますか？")) return;
            try {
                await api(`/company/${companyId}/${eventId}/delete`, { method: "POST", body: "{}" });
                location.href = `/company/${companyId}`;
            } catch (error) { showMessage(message, error.message, true); }
        });
    }

    const reflectionRoot = $("[data-reflection-page]");
    if (reflectionRoot) {
        const { companyId, eventId } = reflectionRoot.dataset;
        const form = $("#reflection-form");
        const message = $("[data-reflection-message]", reflectionRoot);
        api(`/api/company/${companyId}/${eventId}/reflection`).then(data => {
            if (data.reflectionText) form.elements.reflectionText.value = data.reflectionText;
            if (data.result) {
                const radio = form.querySelector(`input[name="result"][value="${CSS.escape(data.result)}"]`);
                if (radio) radio.checked = true;
            }
            if (data.updatedAt) $("[data-updated-at]", form).textContent = `最終更新：${new Date(data.updatedAt).toLocaleString("ja-JP")}`;
        }).catch(() => { /* 振り返り未登録の場合は空欄のまま表示 */ });

        api(`/api/company/${companyId}/${eventId}`).then(event => {
            $("[data-reflection-event]", reflectionRoot).textContent = event.eventName || "";
        }).catch(() => {});

        form.addEventListener("submit", async e => {
            e.preventDefault();
            const reflectionText = form.elements.reflectionText.value.trim();
            if (!reflectionText) {
                showMessage(message, "振り返りメモを入力してください。", true);
                return;
            }
            const result = form.querySelector('input[name="result"]:checked')?.value || "未定";
            const button = $("[data-submit]", form);
            button.disabled = true;
            try {
                const saved = await api(`/api/company/${companyId}/${eventId}/reflection/edit`, {
                    method: "POST", body: JSON.stringify({ reflectionText, result })
                });
                showMessage(message, "振り返りを保存しました。");
                if (saved.updatedAt) $("[data-updated-at]", form).textContent = `最終更新：${new Date(saved.updatedAt).toLocaleString("ja-JP")}`;
            } catch (error) { showMessage(message, error.message, true); }
            finally { button.disabled = false; }
        });
    }
})();