/**
 * reception-ui.js
 * Tiện ích dùng chung cho 4 màn Tiếp đón:
 * 1. Modal xác nhận thống nhất (thay thế confirm() / alert() native)
 * 2. Map nhãn tiếng Việt cho mã enum lý do ưu tiên (WAITING_RESULT, ON_TIME_APPOINTMENT...)
 * 3. Cập nhật đồng hồ thời gian chờ SLA trên thẻ hàng chờ
 */
(() => {
    const PRIORITY_REASON_LABELS = {
        WAITING_RESULT: 'Quay lại sau cận lâm sàng',
        ON_TIME_APPOINTMENT: 'Đúng giờ lịch hẹn',
        EMERGENCY: 'Ca cấp cứu ưu tiên',
        ELDERLY: 'Người cao tuổi (≥ 65 tuổi)',
        PREGNANT: 'Phụ nữ có thai',
        CHILD: 'Trẻ nhỏ (≤ 6 tuổi)',
        DISABLED: 'Người cần hỗ trợ di chuyển',
        PRIORITY_PATIENT: 'Đối tượng ưu tiên',
        VIP: 'Khách hàng ưu tiên'
    };

    function formatPriorityReason(raw) {
        if (!raw) return '';
        const text = String(raw).trim();
        const upper = text.toUpperCase();
        if (PRIORITY_REASON_LABELS[upper]) return PRIORITY_REASON_LABELS[upper];
        for (const [code, label] of Object.entries(PRIORITY_REASON_LABELS)) {
            if (upper.includes(code)) {
                return text.replace(new RegExp(code, 'ig'), label);
            }
        }
        return text;
    }

    function ensureConfirmModal() {
        let modalEl = document.getElementById('rcConfirmModal');
        if (modalEl) return modalEl;
        modalEl = document.createElement('div');
        modalEl.id = 'rcConfirmModal';
        modalEl.className = 'modal fade';
        modalEl.tabIndex = -1;
        modalEl.setAttribute('aria-hidden', 'true');
        modalEl.innerHTML = `
            <div class="modal-dialog modal-dialog-centered" style="max-width: 440px;">
                <div class="modal-content border-0 shadow-lg rounded-4">
                    <div class="modal-header border-0 pb-1 px-4 pt-4">
                        <h5 class="modal-title fw-bold text-dark d-flex align-items-center gap-2" id="rcConfirmTitle">
                            <i class="bi bi-question-circle-fill text-primary"></i>
                            <span>Xác nhận thao tác</span>
                        </h5>
                        <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Đóng"></button>
                    </div>
                    <div class="modal-body px-4 py-3">
                        <p class="mb-2 text-secondary" id="rcConfirmMessage" style="font-size: 14px;"></p>
                        <div id="rcConfirmReasonWrap" class="d-none mt-2">
                            <label for="rcConfirmReasonInput" class="form-label small fw-bold text-dark mb-1">Lý do (tùy chọn)</label>
                            <input type="text" id="rcConfirmReasonInput" class="form-control form-control-sm rounded-3" placeholder="Nhập lý do ngắn gọn...">
                        </div>
                    </div>
                    <div class="modal-footer border-0 pt-1 px-4 pb-4 d-flex justify-content-end gap-2">
                        <button type="button" class="btn btn-outline-secondary btn-sm px-3 fw-semibold rounded-3" id="rcConfirmCancelBtn" data-bs-dismiss="modal">Hủy</button>
                        <button type="button" class="btn btn-primary btn-sm px-3 fw-bold rounded-3" id="rcConfirmOkBtn">Xác nhận</button>
                    </div>
                </div>
            </div>`;
        document.body.appendChild(modalEl);
        return modalEl;
    }

    /**
     * Hiển thị modal xác nhận thay cho window.confirm().
     * Trả về Promise<boolean | { confirmed: boolean, reason: string }>.
     */
    function confirmDialog(options) {
        const opts = typeof options === 'string' ? { message: options } : (options || {});
        const modalEl = ensureConfirmModal();
        const titleEl = modalEl.querySelector('#rcConfirmTitle');
        const msgEl = modalEl.querySelector('#rcConfirmMessage');
        const reasonWrap = modalEl.querySelector('#rcConfirmReasonWrap');
        const reasonInput = modalEl.querySelector('#rcConfirmReasonInput');
        const okBtn = modalEl.querySelector('#rcConfirmOkBtn');
        const cancelBtn = modalEl.querySelector('#rcConfirmCancelBtn');

        const isDanger = opts.variant === 'danger';
        const iconCls = isDanger ? 'bi-exclamation-triangle-fill text-danger' : 'bi-question-circle-fill text-primary';
        if (titleEl) {
            titleEl.innerHTML = `<i class="bi ${iconCls}"></i><span></span>`;
            titleEl.querySelector('span').textContent = opts.title || 'Xác nhận thao tác';
        }
        if (msgEl) msgEl.textContent = opts.message || '';
        if (reasonWrap && reasonInput) {
            reasonWrap.classList.toggle('d-none', !opts.withReason);
            reasonInput.value = opts.defaultReason || '';
        }
        if (okBtn) {
            okBtn.textContent = opts.confirmText || 'Xác nhận';
            okBtn.className = `btn btn-sm px-3 fw-bold rounded-3 ${isDanger ? 'btn-danger' : 'btn-primary'}`;
        }
        if (cancelBtn) {
            cancelBtn.textContent = opts.cancelText || 'Đóng';
            cancelBtn.classList.toggle('d-none', opts.alertOnly === true);
        }

        return new Promise((resolve) => {
            let settled = false;
            const modal = window.bootstrap?.Modal ? window.bootstrap.Modal.getOrCreateInstance(modalEl) : null;

            const finish = (confirmed) => {
                if (settled) return;
                settled = true;
                if (opts.withReason) {
                    resolve({ confirmed, reason: reasonInput ? reasonInput.value.trim() : '' });
                } else {
                    resolve(confirmed);
                }
            };

            okBtn.onclick = () => {
                finish(true);
                if (modal) modal.hide();
            };
            modalEl.addEventListener('hidden.bs.modal', () => finish(false), { once: true });

            if (modal) {
                modal.show();
            } else {
                finish(window.confirm(opts.message || 'Xác nhận?'));
            }
        });
    }

    function alertDialog(message, title = 'Thông báo') {
        return confirmDialog({ title, message, confirmText: 'Đã hiểu', alertOnly: true });
    }

    function updateWaitTimers() {
        const now = Date.now();
        document.querySelectorAll('[data-wait-since]').forEach((el) => {
            const raw = el.getAttribute('data-wait-since');
            if (!raw) return;
            const ts = Date.parse(raw);
            if (Number.isNaN(ts)) return;
            const mins = Math.max(0, Math.floor((now - ts) / 60000));
            const labelEl = el.querySelector('.rc-sla-text') || el;
            labelEl.textContent = mins < 60 ? `Chờ ${mins}′` : `Chờ ${Math.floor(mins / 60)}g ${mins % 60}′`;
            el.classList.remove('is-ok', 'is-warn', 'is-overdue');
            if (mins >= 40) el.classList.add('is-overdue');
            else if (mins >= 20) el.classList.add('is-warn');
            else el.classList.add('is-ok');
        });

        document.querySelectorAll('[data-priority-reason-raw]').forEach((el) => {
            const raw = el.getAttribute('data-priority-reason-raw');
            el.textContent = formatPriorityReason(raw);
        });
    }

    function escapeHtml(str) {
        if (str === null || str === undefined) return '';
        return String(str)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#39;');
    }

    /**
     * Quản lý tùy biến cột hiển thị & ghim cột chuẩn MISA AMIS cho các bảng tiếp đón
     */
    function createColCustomizer(options) {
        const {
            tableId,
            popoverId,
            badgeId,
            listId,
            storageKey,
            columns: defaultColumns
        } = options;

        const table = document.getElementById(tableId);
        const popover = document.getElementById(popoverId);
        const listEl = document.getElementById(listId);
        const badgeEl = badgeId ? document.getElementById(badgeId) : null;

        if (!table || !popover || !listEl) {
            return null;
        }

        let currentConfig = [];
        try {
            const saved = localStorage.getItem(storageKey);
            if (saved) {
                const parsed = JSON.parse(saved);
                const map = new Map(parsed.map(c => [c.id, c]));
                currentConfig = defaultColumns.map(def => {
                    const found = map.get(def.id);
                    return found ? { ...def, visible: found.visible, pinned: found.pinned } : { ...def };
                });
            } else {
                currentConfig = JSON.parse(JSON.stringify(defaultColumns));
            }
        } catch (e) {
            currentConfig = JSON.parse(JSON.stringify(defaultColumns));
        }

        function saveConfig() {
            try {
                localStorage.setItem(storageKey, JSON.stringify(currentConfig));
            } catch (e) {}
        }

        function applyToTable() {
            let leftOffset = 0;
            let pinnedCount = 0;

            currentConfig.forEach(col => {
                const isPinned = col.pinned === true;
                const isVisible = col.visible !== false;

                if (isPinned && isVisible) pinnedCount++;

                const thList = table.querySelectorAll(`th[data-col="${col.id}"]`);
                const tdList = table.querySelectorAll(`td[data-col="${col.id}"]`);

                thList.forEach(th => {
                    th.style.display = isVisible ? '' : 'none';
                    if (isPinned && isVisible) {
                        th.classList.add('is-pinned-col');
                        th.style.left = `${leftOffset}px`;
                    } else {
                        th.classList.remove('is-pinned-col');
                        th.style.left = '';
                    }
                });

                tdList.forEach(td => {
                    td.style.display = isVisible ? '' : 'none';
                    if (isPinned && isVisible) {
                        td.classList.add('is-pinned-col');
                        td.style.left = `${leftOffset}px`;
                    } else {
                        td.classList.remove('is-pinned-col');
                        td.style.left = '';
                    }
                });

                if (isPinned && isVisible) {
                    const firstTh = table.querySelector(`th[data-col="${col.id}"]`);
                    const colWidth = firstTh ? firstTh.offsetWidth : 120;
                    leftOffset += colWidth;
                }
            });

            if (badgeEl) {
                badgeEl.textContent = `${pinnedCount} ghim`;
                badgeEl.style.display = pinnedCount > 0 ? 'inline-block' : 'none';
            }
        }

        function renderList() {
            let html = '';
            currentConfig.forEach((col, idx) => {
                const isActions = col.id === 'actions';
                const isPinned = col.pinned === true;
                const isVisible = col.visible !== false;

                html += `
                <div class="dv-col-item" data-idx="${idx}">
                    <div class="d-flex align-items-center gap-2">
                        <i class="bi ${isActions ? 'bi-lock-fill text-primary' : 'bi-grip-vertical text-muted'}"></i>
                        <input type="checkbox" class="form-check-input mt-0"
                               style="width: 17px; height: 17px; cursor: pointer;"
                               ${isVisible ? 'checked' : ''}
                               ${isActions ? 'disabled checked' : ''}
                               data-col-id="${col.id}">
                        <span class="fw-bold text-dark" style="font-size: 13.5px;">
                            ${escapeHtml(col.label)}
                            ${isActions ? '<span class="badge bg-primary-subtle text-primary ms-1" style="font-size: 10px;">Cố định</span>' : ''}
                        </span>
                    </div>
                    <div class="d-flex align-items-center gap-1">
                        ${!isActions ? `
                            <button type="button" class="dv-pin-btn ${isPinned ? 'is-pinned' : ''}"
                                    title="${isPinned ? 'Bỏ ghim cột' : 'Ghim cột sang trái'}"
                                    data-action="pin" data-col-id="${col.id}">
                                <i class="bi ${isPinned ? 'bi-pin-angle-fill' : 'bi-pin-angle'}"></i>
                            </button>
                            <button type="button" class="dv-col-order-btn" title="Lên trên" data-action="up" data-idx="${idx}" ${idx === 0 ? 'disabled' : ''}>
                                <i class="bi bi-arrow-up"></i>
                            </button>
                            <button type="button" class="dv-col-order-btn" title="Xuống dưới" data-action="down" data-idx="${idx}" ${idx === currentConfig.length - 1 ? 'disabled' : ''}>
                                <i class="bi bi-arrow-down"></i>
                            </button>
                        ` : ''}
                    </div>
                </div>`;
            });
            listEl.innerHTML = html;

            listEl.querySelectorAll('input[type="checkbox"]').forEach(input => {
                input.onchange = (e) => {
                    const cId = e.target.getAttribute('data-col-id');
                    const c = currentConfig.find(item => item.id === cId);
                    if (!c) return;
                    const visCount = currentConfig.filter(item => item.visible !== false).length;
                    if (!e.target.checked && visCount <= 2) {
                        alert('Cần giữ lại tối thiểu 2 cột trên bảng!');
                        e.target.checked = true;
                        return;
                    }
                    c.visible = e.target.checked;
                    if (!c.visible) c.pinned = false;
                    saveConfig();
                    renderList();
                    applyToTable();
                };
            });

            listEl.querySelectorAll('button[data-action]').forEach(btn => {
                btn.onclick = (e) => {
                    e.stopPropagation();
                    const action = btn.getAttribute('data-action');
                    if (action === 'pin') {
                        const cId = btn.getAttribute('data-col-id');
                        const c = currentConfig.find(item => item.id === cId);
                        if (c) {
                            c.pinned = !c.pinned;
                            if (c.pinned) c.visible = true;
                            saveConfig();
                            renderList();
                            applyToTable();
                        }
                    } else if (action === 'up' || action === 'down') {
                        const i = parseInt(btn.getAttribute('data-idx'), 10);
                        const targetI = action === 'up' ? i - 1 : i + 1;
                        if (targetI >= 0 && targetI < currentConfig.length) {
                            const tmp = currentConfig[i];
                            currentConfig[i] = currentConfig[targetI];
                            currentConfig[targetI] = tmp;
                            saveConfig();
                            renderList();
                            applyToTable();
                        }
                    }
                };
            });
        }

        function toggle(e) {
            if (e) e.stopPropagation();
            const isShown = popover.classList.toggle('show');
            if (isShown) {
                renderList();
            }
        }

        function close() {
            popover.classList.remove('show');
        }

        function reset() {
            currentConfig = JSON.parse(JSON.stringify(defaultColumns));
            saveConfig();
            renderList();
            applyToTable();
        }

        const resetBtn = popover.querySelector('[data-action="reset"]');
        if (resetBtn) resetBtn.onclick = reset;

        const closeBtn = popover.querySelector('[data-action="close"]');
        if (closeBtn) closeBtn.onclick = close;

        document.addEventListener('click', (e) => {
            if (!popover.contains(e.target) && !e.target.closest(`#${popoverId}`)) {
                close();
            }
        });

        applyToTable();

        return {
            toggle,
            close,
            reset,
            applyToTable
        };
    }

    window.ReceptionUI = {
        confirm: confirmDialog,
        alert: alertDialog,
        formatPriorityReason,
        updateWaitTimers,
        createColCustomizer
    };

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', () => {
            updateWaitTimers();
            window.setInterval(updateWaitTimers, 30000);
        });
    } else {
        updateWaitTimers();
        window.setInterval(updateWaitTimers, 30000);
    }
})();
