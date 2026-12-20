/* ============================================================================
   CV-DCMS — Admin / HR UX Feedback Utility (Scoped strictly to Admin/HR views)
   Implements NN/g + IBM Carbon + Shopify Polaris + Atlassian UX standards:
   1. Auto-dismissing floating Toast (3.5s, pause on hover, no blocking alert)
   2. Post-Save Row Highlighting (2.8s smooth fade + scrollIntoView)
   3. Modal Form Auto-Reset on close (data-reset-on-close="true")
   ============================================================================ */
(function () {
    'use strict';

    if (window.__cvAdminUxFeedbackInit) return;
    window.__cvAdminUxFeedbackInit = true;

    function injectStyles() {
        if (document.getElementById('cv-admin-ux-feedback-style')) return;
        const style = document.createElement('style');
        style.id = 'cv-admin-ux-feedback-style';
        style.textContent = `
            .cv-ux-toast-stack {
                position: fixed;
                top: 76px;
                right: 20px;
                z-index: 1095;
                display: flex;
                flex-direction: column;
                gap: 10px;
                max-width: min(440px, calc(100vw - 32px));
                pointer-events: none;
            }
            .cv-ux-toast {
                pointer-events: auto;
                display: flex;
                align-items: flex-start;
                gap: 10px;
                padding: 12px 14px;
                border-radius: 12px;
                background: #ffffff;
                color: #0f172a;
                border: 1px solid #d1fae5;
                border-left: 4px solid #10b981;
                box-shadow: 0 12px 28px rgba(15, 23, 42, 0.14), 0 2px 6px rgba(15, 23, 42, 0.06);
                font-size: 0.875rem;
                line-height: 1.45;
                opacity: 0;
                transform: translateY(-8px) scale(0.98);
                transition: opacity 0.22s ease, transform 0.22s ease;
            }
            .cv-ux-toast.is-visible {
                opacity: 1;
                transform: translateY(0) scale(1);
            }
            .cv-ux-toast.is-hiding {
                opacity: 0;
                transform: translateY(-6px) scale(0.98);
            }
            .cv-ux-toast--error {
                border-color: #fecaca;
                border-left-color: #ef4444;
            }
            .cv-ux-toast__icon {
                flex-shrink: 0;
                font-size: 1.1rem;
                line-height: 1.25;
                color: #059669;
            }
            .cv-ux-toast--error .cv-ux-toast__icon {
                color: #dc2626;
            }
            .cv-ux-toast__body {
                flex: 1 1 auto;
                min-width: 0;
                font-weight: 500;
                word-break: break-word;
            }
            .cv-ux-toast__close {
                flex-shrink: 0;
                border: 0;
                background: transparent;
                color: #64748b;
                padding: 0 2px;
                font-size: 1rem;
                line-height: 1;
                cursor: pointer;
                border-radius: 6px;
            }
            .cv-ux-toast__close:hover {
                color: #0f172a;
                background: #f1f5f9;
            }
            @keyframes cvRowFlashHighlight {
                0%   { background-color: #bbf7d0 !important; }
                35%  { background-color: #dcfce7 !important; }
                100% { background-color: transparent; }
            }
            tr.cv-row-flash-highlight,
            tr.cv-row-flash-highlight > td {
                animation: cvRowFlashHighlight 2.8s ease-out forwards !important;
            }
            tr.cv-row-flash-highlight > td:first-child {
                box-shadow: inset 4px 0 0 #10b981;
            }
        `;
        document.head.appendChild(style);
    }

    function getToastStack() {
        let stack = document.getElementById('cvUxToastStack');
        if (!stack) {
            stack = document.createElement('div');
            stack.id = 'cvUxToastStack';
            stack.className = 'cv-ux-toast-stack';
            stack.setAttribute('aria-live', 'polite');
            stack.setAttribute('aria-atomic', 'true');
            document.body.appendChild(stack);
        }
        return stack;
    }

    function showToast(message, isError, durationMs) {
        const text = (message || '').trim();
        if (!text) return;
        injectStyles();
        const stack = getToastStack();

        const toast = document.createElement('div');
        toast.className = 'cv-ux-toast' + (isError ? ' cv-ux-toast--error' : '');
        toast.setAttribute('role', isError ? 'alert' : 'status');

        const icon = document.createElement('i');
        icon.className = 'cv-ux-toast__icon bi ' + (isError ? 'bi-exclamation-triangle-fill' : 'bi-check-circle-fill');
        icon.setAttribute('aria-hidden', 'true');

        const body = document.createElement('div');
        body.className = 'cv-ux-toast__body';
        body.textContent = text;

        const closeBtn = document.createElement('button');
        closeBtn.type = 'button';
        closeBtn.className = 'cv-ux-toast__close';
        closeBtn.setAttribute('aria-label', 'Đóng thông báo');
        closeBtn.innerHTML = '&times;';

        toast.appendChild(icon);
        toast.appendChild(body);
        toast.appendChild(closeBtn);
        stack.appendChild(toast);

        requestAnimationFrame(() => toast.classList.add('is-visible'));

        const timeout = typeof durationMs === 'number' ? durationMs : (isError ? 5500 : 3500);
        let timer = null;
        let closed = false;

        function dismiss() {
            if (closed) return;
            closed = true;
            if (timer) clearTimeout(timer);
            toast.classList.remove('is-visible');
            toast.classList.add('is-hiding');
            setTimeout(() => {
                if (toast.parentNode) toast.parentNode.removeChild(toast);
            }, 240);
        }

        function startTimer() {
            if (timer) clearTimeout(timer);
            timer = setTimeout(dismiss, timeout);
        }

        closeBtn.addEventListener('click', dismiss);
        toast.addEventListener('mouseenter', () => { if (timer) clearTimeout(timer); });
        toast.addEventListener('mouseleave', startTimer);
        startTimer();
    }

    window.cvShowToast = showToast;

    function upgradeFlashSuccessAlerts() {
        const main = document.querySelector('main.app-content') || document.body;
        const sources = main.querySelectorAll('[data-cv-toast-source], .alert.alert-success');
        let showedAny = false;
        sources.forEach(alertEl => {
            if (!alertEl.hasAttribute('data-cv-toast-source') && alertEl.classList.contains('d-none')) return;
            if (alertEl.hasAttribute('data-keep-inline')) return;
            if (alertEl.closest('.modal')) return;
            if (alertEl.id === 'docResAlert') return;
            const clone = alertEl.cloneNode(true);
            clone.querySelectorAll('button, .btn-close').forEach(el => el.remove());
            const msg = (clone.textContent || '').replace(/\s+/g, ' ').trim();
            alertEl.remove();
            if (!msg) return;
            showToast(msg, false, 3600);
            showedAny = true;
        });

        // Dọn query param ?success=... sau khi đã hiển thị Toast để F5 không hiện lại thông báo cũ
        if (showedAny && window.history && typeof window.history.replaceState === 'function') {
            try {
                const url = new URL(window.location.href);
                if (url.searchParams.has('success')) {
                    url.searchParams.delete('success');
                    const cleanUrl = url.pathname + (url.searchParams.toString() ? '?' + url.searchParams.toString() : '') + url.hash;
                    window.history.replaceState({}, document.title, cleanUrl);
                }
            } catch (e) { /* ignore */ }
        }
    }

    function applyRowHighlight() {
        const marker = document.querySelector('[data-cv-highlight-id]');
        const highlightVal = marker ? (marker.getAttribute('data-cv-highlight-id') || '').trim() : '';
        if (!highlightVal) return;

        // Support tab activation for work-shifts session windows if needed
        if (highlightVal.startsWith('window-')) {
            const tabBtn = document.getElementById('tabBtnSessionWindows');
            if (tabBtn && window.bootstrap && window.bootstrap.Tab) {
                window.bootstrap.Tab.getOrCreateInstance(tabBtn).show();
            }
        }

        const safeVal = window.CSS && CSS.escape ? CSS.escape(highlightVal) : highlightVal.replace(/"/g, '\\"');
        const selectors = [
            `tr[data-row-id="${safeVal}"]`,
            `tr[data-account-id="${safeVal}"]`,
            `tr[data-branch-id="${safeVal}"]`,
            `tr[data-code="${safeVal}"]`,
            `tr[data-staff-id="${safeVal}"]`,
            `tr[data-leave-id="${safeVal}"]`,
            `tr[data-shift-id="${safeVal}"]`,
            `tr[data-window-id="${safeVal}"]`
        ];

        let targetRow = null;
        for (const sel of selectors) {
            targetRow = document.querySelector(sel);
            if (targetRow) break;
        }
        if (!targetRow) return;

        injectStyles();
        // If hidden by client pagination/filter, reveal safely only when naturally visible
        setTimeout(() => {
            try {
                targetRow.scrollIntoView({ behavior: 'smooth', block: 'center' });
            } catch (e) { /* ignore */ }
            targetRow.classList.remove('cv-row-flash-highlight');
            void targetRow.offsetWidth;
            targetRow.classList.add('cv-row-flash-highlight');
            setTimeout(() => targetRow.classList.remove('cv-row-flash-highlight'), 3000);
        }, 120);
    }

    function bindModalAutoReset() {
        document.querySelectorAll('.modal[data-reset-on-close="true"]').forEach(modalEl => {
            modalEl.addEventListener('hidden.bs.modal', function () {
                modalEl.querySelectorAll('form').forEach(form => {
                    form.reset();
                    form.querySelectorAll('.is-invalid').forEach(el => el.classList.remove('is-invalid'));
                    form.querySelectorAll('[data-inline-error]').forEach(el => {
                        el.textContent = '';
                        el.classList.add('d-none');
                    });
                });
            });
        });
    }

    function initIconActionTooltips() {
        if (!document.body || !document.body.classList.contains('cv-icon-actions')) return;

        const BTN_SELECTOR = [
            'td[data-col="actions"] .dv-equal-btn-primary',
            'td[data-col="actions"] .dv-equal-btn-secondary',
            'td[data-col="actions"] .dv-equal-btn-danger',
            '.dv-actions-cell-always .dv-equal-btn-primary',
            '.dv-actions-cell-always .dv-equal-btn-secondary',
            '.dv-actions-cell-always .dv-equal-btn-danger',
            '.dv-floating-actions-bar .dv-equal-btn-primary',
            '.dv-floating-actions-bar .dv-equal-btn-secondary',
            '.dv-floating-actions-bar .dv-equal-btn-danger',
            '.bank-action-row .dv-equal-btn-primary',
            '.bank-action-row .dv-equal-btn-secondary',
            '.bank-action-row .dv-equal-btn-danger'
        ].join(', ');

        // Thu gọn độ rộng cột actions nếu localStorage cũ còn lưu width quá rộng (>180px), vẫn cho phép kéo giãn lại bình thường
        setTimeout(() => {
            const actTh = document.querySelector('thead th[data-col="actions"]');
            const actCol = document.querySelector('colgroup col[data-col="actions"]');
            if (actTh) {
                const curW = parseInt((actCol && actCol.style.width) || actTh.style.width || String(actTh.offsetWidth || 0), 10);
                if (curW > 180) {
                    const targetW = '135px';
                    if (actCol) actCol.style.width = targetW;
                    actTh.style.width = targetW;
                    actTh.style.minWidth = '110px';
                    document.querySelectorAll('tbody td[data-col="actions"]').forEach(td => {
                        td.style.width = targetW;
                        td.style.minWidth = '110px';
                    });
                }
            }
            syncClippedActionContainers();
        }, 80);

        // Tự động phát hiện khi cột Thao tác bị cuộn/kéo khuất sang phải để chỉ bật thanh nổi lúc cần
        function syncClippedActionContainers() {
            document.querySelectorAll('.dv-table-scroll-container, .staff-table-wrapper').forEach(container => {
                const actTh = container.querySelector('thead th[data-col="actions"]');
                if (!actTh || actTh.offsetParent === null) {
                    container.classList.remove('cv-actions-clipped');
                    return;
                }
                const cRect = container.getBoundingClientRect();
                const aRect = actTh.getBoundingClientRect();
                const isClipped = aRect.right > cRect.right + 4;
                container.classList.toggle('cv-actions-clipped', isClipped);
            });
        }

        document.querySelectorAll('.dv-table-scroll-container, .staff-table-wrapper').forEach(container => {
            container.addEventListener('scroll', syncClippedActionContainers, { passive: true });
            if (typeof ResizeObserver === 'function') {
                const ro = new ResizeObserver(syncClippedActionContainers);
                ro.observe(container);
                const tbl = container.querySelector('table');
                if (tbl) ro.observe(tbl);
            }
        });
        window.addEventListener('resize', syncClippedActionContainers);
        document.addEventListener('mouseup', () => setTimeout(syncClippedActionContainers, 20));
        syncClippedActionContainers();

        let tipEl = document.getElementById('cvIconActionTooltip');
        if (!tipEl) {
            tipEl = document.createElement('div');
            tipEl.id = 'cvIconActionTooltip';
            tipEl.className = 'cv-icon-tooltip';
            tipEl.setAttribute('role', 'tooltip');
            document.body.appendChild(tipEl);
        }

        let activeBtn = null;

        function resolveLabel(btn) {
            let label = btn.getAttribute('data-cv-tooltip');
            if (!label) {
                const nativeTitle = btn.getAttribute('title');
                const spanEl = btn.querySelector('span');
                const spanText = spanEl ? spanEl.textContent.replace(/\s+/g, ' ').trim() : '';
                label = (nativeTitle && nativeTitle.trim()) || spanText;
                if (label) {
                    btn.setAttribute('data-cv-tooltip', label);
                    if (!btn.getAttribute('aria-label')) {
                        btn.setAttribute('aria-label', label);
                    }
                    btn.removeAttribute('title');
                }
            }
            return label || '';
        }

        // Chuyển đổi sẵn title -> data-cv-tooltip để tránh tooltip mặc định của trình duyệt đè lên
        document.querySelectorAll(BTN_SELECTOR).forEach(resolveLabel);

        function positionTooltip(btn, text) {
            tipEl.textContent = text;
            tipEl.style.left = '-9999px';
            tipEl.style.top = '-9999px';
            tipEl.classList.remove('is-visible');

            const rect = btn.getBoundingClientRect();
            const tipRect = tipEl.getBoundingClientRect();
            const gap = 8;
            let pos = 'top';
            let top = rect.top - tipRect.height - gap;
            if (top < 8) {
                pos = 'bottom';
                top = rect.bottom + gap;
            }
            let centerX = rect.left + rect.width / 2;
            const halfW = tipRect.width / 2 + 8;
            if (centerX < halfW) centerX = halfW;
            if (centerX > window.innerWidth - halfW) centerX = window.innerWidth - halfW;

            tipEl.setAttribute('data-pos', pos);
            tipEl.style.left = `${Math.round(centerX)}px`;
            tipEl.style.top = `${Math.round(top)}px`;
            requestAnimationFrame(() => tipEl.classList.add('is-visible'));
        }

        function hideTooltip() {
            activeBtn = null;
            tipEl.classList.remove('is-visible');
        }

        document.addEventListener('mouseover', function (e) {
            const btn = e.target && e.target.closest ? e.target.closest(BTN_SELECTOR) : null;
            if (!btn) return;
            if (btn === activeBtn) return;
            const text = resolveLabel(btn);
            if (!text) return;
            activeBtn = btn;
            positionTooltip(btn, text);
        });

        document.addEventListener('mouseout', function (e) {
            if (!activeBtn) return;
            const leaving = e.target && e.target.closest ? e.target.closest(BTN_SELECTOR) : null;
            if (!leaving) return;
            const to = e.relatedTarget && e.relatedTarget.closest ? e.relatedTarget.closest(BTN_SELECTOR) : null;
            if (to !== activeBtn) {
                hideTooltip();
            }
        });

        document.addEventListener('focusin', function (e) {
            const btn = e.target && e.target.closest ? e.target.closest(BTN_SELECTOR) : null;
            if (!btn) return;
            const text = resolveLabel(btn);
            if (!text) return;
            activeBtn = btn;
            positionTooltip(btn, text);
        });

        document.addEventListener('focusout', hideTooltip);
        document.addEventListener('click', hideTooltip, true);
        window.addEventListener('scroll', hideTooltip, true);
    }

    function initAll() {
        upgradeFlashSuccessAlerts();
        applyRowHighlight();
        bindModalAutoReset();
        initIconActionTooltips();
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', initAll);
    } else {
        initAll();
    }
})();
