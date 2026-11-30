/* =========================================================================
   PORTAL-RECORD-LIST.JS — TÌM KIẾM, LỌC VAI TRÒ, CHUYỂN ĐỔI THẺ/BẢNG & TÙY BIẾN CỘT
   Đồng bộ 100% chuẩn Lễ tân & Bác sĩ (CV-DCMS Enterprise)
   ========================================================================= */

window.setPortalRecordsView = function (mode) {
    const isTable = mode === 'TABLE';
    const cardsWrapper = document.getElementById('portalRecordsCardsWrapper');
    const tableCard = document.getElementById('portalRecordsTableView');
    const btnCards = document.getElementById('btnViewCards');
    const btnTable = document.getElementById('btnViewTable');

    if (cardsWrapper) cardsWrapper.classList.toggle('d-none', isTable);
    if (tableCard) tableCard.classList.toggle('d-none', !isTable);
    if (btnCards) btnCards.classList.toggle('active', !isTable);
    if (btnTable) btnTable.classList.toggle('active', isTable);

    try {
        localStorage.setItem('portal_records_view_mode', mode);
    } catch (_) {}
};

document.addEventListener('DOMContentLoaded', () => {
    // Khôi phục chế độ xem đã lưu
    try {
        const savedView = localStorage.getItem('portal_records_view_mode');
        if (savedView === 'TABLE') window.setPortalRecordsView('TABLE');
    } catch (_) {}

    const searchInput = document.getElementById('portalRecordsSearch');
    const clearBtn = document.getElementById('btnClearRecordsSearch');
    const roleGroup = document.getElementById('recordsRoleFilterGroup');
    const emptyBox = document.getElementById('portalRecordsEmptyFilter');
    const countBadge = document.getElementById('recordsVisibleCountBadge');

    let currentRole = 'ALL';

    function applyFilter() {
        const q = (searchInput?.value || '').trim().toLowerCase();
        if (clearBtn) clearBtn.style.display = q ? 'inline-flex' : 'none';

        const cards = document.querySelectorAll('.js-portal-record-item');
        const rows = document.querySelectorAll('.js-portal-record-row');
        let visibleCount = 0;

        cards.forEach(card => {
            const role = card.getAttribute('data-role') || 'DEPENDENT';
            const text = (card.getAttribute('data-search') || '').toLowerCase();
            const okRole = currentRole === 'ALL' || role === currentRole;
            const okText = !q || text.includes(q);
            const show = okRole && okText;
            card.classList.toggle('d-none', !show);
            if (show) visibleCount++;
        });

        rows.forEach(row => {
            const role = row.getAttribute('data-role') || 'DEPENDENT';
            const text = (row.getAttribute('data-search') || '').toLowerCase();
            const okRole = currentRole === 'ALL' || role === currentRole;
            const okText = !q || text.includes(q);
            row.classList.toggle('d-none', !(okRole && okText));
        });

        if (countBadge) countBadge.textContent = `${visibleCount} hồ sơ`;
        if (emptyBox) emptyBox.classList.toggle('d-none', visibleCount > 0);
    }

    if (searchInput) {
        searchInput.addEventListener('input', applyFilter);
    }
    if (clearBtn) {
        clearBtn.addEventListener('click', () => {
            if (searchInput) searchInput.value = '';
            applyFilter();
        });
    }
    if (roleGroup) {
        roleGroup.querySelectorAll('[data-role-filter]').forEach(btn => {
            btn.addEventListener('click', () => {
                roleGroup.querySelectorAll('[data-role-filter]').forEach(b => b.classList.remove('active'));
                btn.classList.add('active');
                currentRole = btn.getAttribute('data-role-filter') || 'ALL';
                applyFilter();
            });
        });
    }

    // Khởi tạo Tùy biến cột & Ghim cột cho bảng Hồ sơ gia đình
    initPortalColCustomizer({
        tableId: 'portalRecordsDataTable',
        btnId: 'btnPortalRecordsCols',
        popoverId: 'popPortalRecordsCols',
        listId: 'listPortalRecordsCols',
        badgeId: 'badgePortalRecordsCols',
        storageKey: 'portal_records_cols_v1'
    });
});

// Chọn hồ sơ mặc định
document.addEventListener('click', async (event) => {
    const button = event.target.closest('[data-default-id]');
    if (!button) return;
    button.disabled = true;
    try {
        const response = await fetch(`/portal/patients/${encodeURIComponent(button.dataset.defaultId)}/default`, {
            method: 'POST', credentials: 'same-origin'
        });
        if (!response.ok) throw new Error('Không thể chọn hồ sơ mặc định.');
        window.location.reload();
    } catch (error) {
        window.alert(error.message);
        button.disabled = false;
    }
});

// Bộ tùy biến cột & ghim cột dùng chung chuẩn Lễ tân
function initPortalColCustomizer(cfg) {
    const table = document.getElementById(cfg.tableId);
    const btn = document.getElementById(cfg.btnId);
    const pop = document.getElementById(cfg.popoverId);
    const list = document.getElementById(cfg.listId);
    const badge = document.getElementById(cfg.badgeId);
    if (!table || !btn || !pop || !list) return;

    const ths = Array.from(table.querySelectorAll('thead th[data-col]'));
    let state = {};
    try {
        state = JSON.parse(localStorage.getItem(cfg.storageKey) || '{}');
    } catch (_) {}

    function applyState() {
        let pinnedCount = 0;
        let leftOffset = 0;
        ths.forEach(th => {
            const key = th.getAttribute('data-col');
            const conf = state[key] || { visible: true, pinned: false };
            const visible = conf.visible !== false;
            const pinned = Boolean(conf.pinned) && visible;

            th.classList.toggle('d-none', !visible);
            th.classList.toggle('is-pinned-col', pinned);
            th.style.left = pinned ? `${leftOffset}px` : '';

            table.querySelectorAll(`tbody td[data-col="${key}"]`).forEach(td => {
                td.classList.toggle('d-none', !visible);
                td.classList.toggle('is-pinned-col', pinned);
                td.style.left = pinned ? `${leftOffset}px` : '';
            });

            if (pinned) {
                pinnedCount++;
                leftOffset += th.offsetWidth || 120;
            }
        });

        if (badge) {
            badge.style.display = pinnedCount > 0 ? 'inline-block' : 'none';
            badge.textContent = `${pinnedCount} ghim`;
        }
        try {
            localStorage.setItem(cfg.storageKey, JSON.stringify(state));
        } catch (_) {}
    }

    function renderPopover() {
        list.replaceChildren();
        ths.forEach(th => {
            const key = th.getAttribute('data-col');
            const label = th.getAttribute('data-col-label') || th.textContent.trim();
            const noHide = th.getAttribute('data-no-hide') === 'true';
            const conf = state[key] || { visible: true, pinned: false };

            const item = document.createElement('div');
            item.className = 'dv-col-item';
            item.innerHTML = `
                <label class="d-flex align-items-center gap-2 mb-0 cursor-pointer" style="font-size: 13px; font-weight: 600; color: #1e293b;">
                    <input type="checkbox" class="form-check-input mt-0" ${conf.visible !== false ? 'checked' : ''} ${noHide ? 'disabled' : ''}>
                    <span>${label}</span>
                </label>
                <button type="button" class="dv-pin-btn ${conf.pinned ? 'is-pinned' : ''}" title="Ghim cột sang trái">
                    <i class="bi bi-pin-angle-fill"></i>
                </button>
            `;
            const cb = item.querySelector('input[type="checkbox"]');
            const pinBtn = item.querySelector('.dv-pin-btn');

            cb.addEventListener('change', () => {
                state[key] = { ...(state[key] || {}), visible: cb.checked };
                applyState();
            });
            pinBtn.addEventListener('click', () => {
                const cur = state[key] || { visible: true, pinned: false };
                state[key] = { ...cur, pinned: !cur.pinned };
                renderPopover();
                applyState();
            });
            list.appendChild(item);
        });
    }

    btn.addEventListener('click', (e) => {
        e.stopPropagation();
        const open = !pop.classList.contains('show');
        document.querySelectorAll('.dv-col-popover.show').forEach(p => p.classList.remove('show'));
        if (open) {
            renderPopover();
            pop.classList.add('show');
        }
    });

    pop.querySelector('[data-action="reset"]')?.addEventListener('click', () => {
        state = {};
        renderPopover();
        applyState();
    });
    pop.querySelector('[data-action="close"]')?.addEventListener('click', () => {
        pop.classList.remove('show');
    });
    document.addEventListener('click', () => pop.classList.remove('show'));
    applyState();
}
