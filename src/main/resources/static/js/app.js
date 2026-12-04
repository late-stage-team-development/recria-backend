/*
 * recria 共通スクリプト（外部ライブラリなし）
 *
 * ■ 前に出てくるカード（ボトムシート）
 *   部品は fragments/layout.html の sheet(id, title, body)。<dialog class="sheet"> で作る。
 *
 *   1) ページ内のカードを開く
 *        <button type="button" data-sheet-open="カードのid">…</button>
 *   2) 別ページの一部を読み込んで開く（JSが無効なら href のページへそのまま移動する）
 *        <a href="/register" data-sheet-src="/register" data-sheet-select="#company-form"
 *           data-sheet-title="企業を登録">…</a>
 *      読み込んだ中の form は、送信もカードの中で行う。
 *        - 保存に成功してリダイレクトされたら、その先のページへ移動する。
 *        - 入力エラーや警告で同じ画面が返ってきたら、カードを開いたまま中身を入れ替える。
 *   3) 閉じる：閉じるボタン（data-sheet-close）、Escキー、背景のクリック。
 *      開いている間は Tab キーのフォーカスがカードの中を回る。閉じたら開いたボタンへ戻る。
 *
 *   4) 同じカードの中で表示を切り替える（例：操作メニュー → 削除の確認）
 *        <div class="sheet-view" data-view="menu" data-view-title="その他の操作">…
 *          <button type="button" data-sheet-view="confirm">削除</button></div>
 *        <div class="sheet-view" data-view="confirm" data-view-title="削除の確認" hidden>…</div>
 *      切り替えたら、その中の [data-autofocus]（なければ最初の操作できる要素）にフォーカスする。
 *      カードを開くたびに最初の表示に戻る。
 *
 *   JSが無効なときに隠す要素には data-js-only と hidden を付ける（JSが表示する）。
 *   <dialog> 非対応ブラウザ向けの代わりの要素には data-no-dialog-only と hidden を付ける。
 *
 *   JSから使う場合：window.recria.openSheet('id') / window.recria.closeSheet('id')
 */
(function () {
    'use strict';

    var REMOTE_SHEET_ID = 'remote-sheet';
    var FOCUSABLE = 'a[href], button:not([disabled]), input:not([disabled]):not([type=hidden]), ' +
        'select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex="-1"])';
    var reduceMotion = window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;

    function reveal(selector) {
        document.querySelectorAll(selector).forEach(function (el) { el.hidden = false; });
    }

    if (typeof HTMLDialogElement === 'undefined') {
        reveal('[data-no-dialog-only]'); // 代わりの要素（削除フォームなど）を出す
        return; // リンクはそのままページ移動させる
    }
    reveal('[data-js-only]');

    /** カードを開いたボタン（閉じたときにフォーカスを戻す先） */
    var returnFocusTo = new WeakMap();

    function getSheet(id) {
        var el = document.getElementById(id);
        return el && el.tagName === 'DIALOG' ? el : null;
    }

    /** カードの中の表示を切り替える。name が null なら最初の表示に戻す */
    function showView(sheet, name, focus) {
        var views = sheet.querySelectorAll('.sheet-view');
        if (views.length === 0) return;
        var target = null;
        views.forEach(function (view, i) {
            var match = name ? view.getAttribute('data-view') === name : i === 0;
            view.hidden = !match;
            if (match) target = view;
        });
        if (!target) return;
        var title = target.getAttribute('data-view-title');
        if (title) sheet.querySelector('.sheet-title').textContent = title;
        if (focus) {
            var el = target.querySelector('[data-autofocus]') || target.querySelector(FOCUSABLE);
            if (el) el.focus();
        }
    }

    function openSheet(sheet, opener) {
        if (typeof sheet === 'string') sheet = getSheet(sheet);
        if (!sheet) return false;
        showView(sheet, null, false);
        if (opener) {
            // 別のカードの中から開いた場合は、最初に開いたボタンへ戻す
            var parent = opener.closest('dialog.sheet');
            returnFocusTo.set(sheet, parent && returnFocusTo.get(parent) ? returnFocusTo.get(parent) : opener);
        }
        document.querySelectorAll('dialog.sheet[open]').forEach(function (other) {
            if (other !== sheet) closeSheet(other, { immediate: true, keepFocus: true });
        });
        sheet.classList.remove('is-closing');
        if (!sheet.open) sheet.showModal();
        document.body.classList.add('sheet-open');
        return true;
    }

    function closeSheet(sheet, options) {
        if (typeof sheet === 'string') sheet = getSheet(sheet);
        if (!sheet || !sheet.open) return;
        options = options || {};
        var finish = function () {
            sheet.classList.remove('is-closing');
            if (sheet.open) sheet.close();
            if (!document.querySelector('dialog.sheet[open]')) document.body.classList.remove('sheet-open');
            if (!options.keepFocus) {
                var target = returnFocusTo.get(sheet);
                if (target && document.contains(target) && target.offsetParent !== null) target.focus();
            }
        };
        if (options.immediate || reduceMotion) {
            finish();
            return;
        }
        sheet.classList.add('is-closing');
        setTimeout(finish, 180);
    }

    /* ---------- 別ページの一部を読み込む ---------- */

    function setBody(sheet, nodeOrHtml) {
        var body = sheet.querySelector('.sheet-body');
        body.innerHTML = '';
        if (typeof nodeOrHtml === 'string') body.innerHTML = nodeOrHtml;
        else body.appendChild(nodeOrHtml);
        return body;
    }

    function loadingMessage() {
        return '<p class="sheet-loading" role="status">読み込み中…</p>';
    }

    function pickFragment(html, selector) {
        var doc = new DOMParser().parseFromString(html, 'text/html');
        var found = doc.querySelector(selector);
        return found ? document.importNode(found, true) : null;
    }

    /** 入力エラーや警告があればそこへ、なければ最初の入力欄へフォーカスする */
    function focusInside(body) {
        var target = body.querySelector('.warning') ||
            body.querySelector('[aria-invalid="true"]') ||
            body.querySelector('input:not([type=hidden]):not([type=radio]), textarea, select, a[href]');
        if (target) target.focus();
    }

    function openRemote(link) {
        var sheet = getSheet(link.getAttribute('data-sheet-target') || REMOTE_SHEET_ID);
        if (!sheet) return false;
        var src = link.getAttribute('data-sheet-src');
        var selector = link.getAttribute('data-sheet-select') || 'main';
        var title = link.getAttribute('data-sheet-title') || link.textContent.trim();
        sheet.querySelector('.sheet-title').textContent = title;
        sheet.setAttribute('data-select', selector);
        setBody(sheet, loadingMessage());
        openSheet(sheet, link);

        fetch(src, { credentials: 'same-origin', headers: { 'X-Requested-With': 'fetch' } })
            .then(function (res) {
                if (!res.ok) throw new Error('HTTP ' + res.status);
                return res.text().then(function (html) { return { res: res, html: html }; });
            })
            .then(function (r) {
                var fragment = pickFragment(r.html, selector);
                if (!fragment) throw new Error('fragment not found'); // ログイン切れなど
                focusInside(setBody(sheet, fragment));
            })
            .catch(function () {
                window.location.assign(link.href); // 読み込めなければページ移動に切り替える
            });
        return true;
    }

    /* ---------- カードの中のフォーム送信 ---------- */

    function submitInSheet(form, submitter, sheet) {
        var data;
        try {
            data = new FormData(form, submitter);
        } catch (e) {
            data = new FormData(form);
            if (submitter && submitter.name) data.append(submitter.name, submitter.value);
        }
        var buttons = form.querySelectorAll('button[type=submit]');
        buttons.forEach(function (b) { b.disabled = true; });
        form.setAttribute('aria-busy', 'true');

        fetch(form.action, {
            method: (form.getAttribute('method') || 'post').toUpperCase(),
            body: new URLSearchParams(data),
            credentials: 'same-origin',
            headers: { 'X-Requested-With': 'fetch' }
        })
            .then(function (res) {
                if (res.redirected) {
                    window.location.assign(res.url); // 保存成功（PRG）
                    return;
                }
                return res.text().then(function (html) {
                    var fragment = res.ok ? pickFragment(html, sheet.getAttribute('data-select') || 'form') : null;
                    if (fragment) {
                        focusInside(setBody(sheet, fragment)); // エラー・警告：カードを開いたまま再表示
                    } else {
                        document.open(); // 想定外の応答（エラー画面など）はそのまま表示する
                        document.write(html);
                        document.close();
                    }
                });
            })
            .catch(function () {
                buttons.forEach(function (b) { b.disabled = false; });
                form.removeAttribute('aria-busy');
                form.submit(); // 通信できなければ通常の送信に切り替える
            });
    }

    /* ---------- イベント ---------- */

    document.addEventListener('click', function (e) {
        var el = e.target.closest('[data-sheet-src], [data-sheet-open], [data-sheet-close], [data-sheet-view]');
        if (!el || e.defaultPrevented || e.button !== 0 || e.metaKey || e.ctrlKey || e.shiftKey || e.altKey) return;

        if (el.hasAttribute('data-sheet-close')) {
            e.preventDefault();
            closeSheet(el.closest('dialog'));
        } else if (el.hasAttribute('data-sheet-view')) {
            e.preventDefault();
            showView(el.closest('dialog'), el.getAttribute('data-sheet-view'), true);
        } else if (el.hasAttribute('data-sheet-src')) {
            if (openRemote(el)) e.preventDefault();
        } else if (el.hasAttribute('data-sheet-open')) {
            if (openSheet(el.getAttribute('data-sheet-open'), el)) e.preventDefault();
        }
    });

    document.querySelectorAll('dialog.sheet').forEach(function (sheet) {
        // 背景（dialog の外側）をクリックしたら閉じる
        sheet.addEventListener('click', function (e) {
            if (e.target === sheet) closeSheet(sheet);
        });
        // Esc キー：アニメーション付きで閉じる
        sheet.addEventListener('cancel', function (e) {
            e.preventDefault();
            closeSheet(sheet);
        });
        // Tab キーのフォーカスをカードの中に留める
        sheet.addEventListener('keydown', function (e) {
            if (e.key !== 'Tab') return;
            var items = Array.prototype.filter.call(sheet.querySelectorAll(FOCUSABLE), function (el) {
                return el.offsetParent !== null || el === document.activeElement;
            });
            if (items.length === 0) return;
            var first = items[0];
            var last = items[items.length - 1];
            if (e.shiftKey && (document.activeElement === first || !sheet.contains(document.activeElement))) {
                e.preventDefault();
                last.focus();
            } else if (!e.shiftKey && document.activeElement === last) {
                e.preventDefault();
                first.focus();
            }
        });
        // 読み込んだフォームの送信
        sheet.addEventListener('submit', function (e) {
            var form = e.target;
            if (!(form instanceof HTMLFormElement) || !sheet.hasAttribute('data-select')) return;
            e.preventDefault();
            submitInSheet(form, e.submitter, sheet);
        });
    });

    /* ---------- 絞り込み：選んだ時点で検索する（data-autosubmit を付けた form） ---------- */
    document.addEventListener('change', function (e) {
        var form = e.target.form;
        if (!form || !form.hasAttribute('data-autosubmit') || e.target.type !== 'radio') return;
        if (form.requestSubmit) form.requestSubmit(); else form.submit();
    });

    window.recria = window.recria || {};
    window.recria.openSheet = function (id) { return openSheet(id, document.activeElement); };
    window.recria.closeSheet = function (id) { closeSheet(id); };
})();
