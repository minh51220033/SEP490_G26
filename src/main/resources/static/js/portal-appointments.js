(() => {
    const api = '/portal/appointments/api';
    const $ = id => document.getElementById(id);
    const sessionLabel = { MORNING: 'Ca Sáng (08:00 – 12:00)', AFTERNOON: 'Ca Chiều (13:30 – 17:30)', EVENING: 'Ca Tối (18:00 – 21:00)' };
    const statusLabel = {
        PENDING: 'Chờ xác nhận',
        CONFIRMED: 'Đã xác nhận',
        CHECKED_IN: 'Đã đến',
        COMPLETED: 'Hoàn thành',
        CANCELLED: 'Đã hủy',
        NO_SHOW: 'Không đến'
    };
    const statusClass = {
        PENDING: 'st-pending',
        CONFIRMED: 'st-confirmed',
        CHECKED_IN: 'st-active',
        COMPLETED: 'st-done',
        CANCELLED: 'st-muted',
        NO_SHOW: 'st-muted'
    };
    const escapeHtml = value => String(value ?? '').replace(/[&<>"']/g,
        char => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[char]);

    function getCsrfToken() {
        const meta = document.querySelector('meta[name="_csrf"]');
        if (meta && meta.getAttribute('content')) {
            return {
                header: document.querySelector('meta[name="_csrf_header"]')?.getAttribute('content') || 'X-CSRF-TOKEN',
                token: meta.getAttribute('content')
            };
        }
        const match = document.cookie.match(/(?:^|;\s*)XSRF-TOKEN=([^;]*)/);
        if (match) {
            return {
                header: 'X-XSRF-TOKEN',
                token: decodeURIComponent(match[1])
            };
        }
        return null;
    }

    async function request(path, options = {}) {
        const csrf = getCsrfToken();
        const headers = {
            'Content-Type': 'application/json',
            ...(csrf && csrf.token ? { [csrf.header]: csrf.token } : {}),
            ...(options.headers || {})
        };
        const response = await fetch(api + path, {
            credentials: 'same-origin',
            ...options,
            headers
        });
        const body = await response.json().catch(() => ({}));
        if (!response.ok) throw new Error(body.detail || body.message || body.error || `Không thể xử lý yêu cầu (${response.status}).`);
        return body;
    }

    function error(message) {
        const el = $('pageError');
        if (!el) return;
        el.innerHTML = `<i class="bi bi-exclamation-triangle-fill me-2 fs-5"></i><span>${escapeHtml(message)}</span>`;
        el.hidden = false;
        el.scrollIntoView({ behavior: 'smooth', block: 'center' });
    }

    function clearError() { if ($('pageError')) $('pageError').hidden = true; }

    function option(value, label) {
        const el = document.createElement('option');
        el.value = value; el.textContent = label;
        return el;
    }

    function dateLabel(value) {
        if (!value) return '—';
        const [year, month, day] = value.split('-');
        return `${day}/${month}/${year}`;
    }

    function formatDayWithWeekday(isoDate) {
        if (!isoDate) return '—';
        const parts = isoDate.split('-');
        if (parts.length !== 3) return isoDate;
        const d = new Date(Number(parts[0]), Number(parts[1]) - 1, Number(parts[2]));
        const weekdays = ['Chủ nhật', 'Thứ 2', 'Thứ 3', 'Thứ 4', 'Thứ 5', 'Thứ 6', 'Thứ 7'];
        return `${weekdays[d.getDay()]}, ${parts[2]}/${parts[1]}/${parts[0]}`;
    }

    function localDate(offset = 0) {
        const d = new Date();
        d.setDate(d.getDate() + offset);
        return [d.getFullYear(), String(d.getMonth() + 1).padStart(2, '0'), String(d.getDate()).padStart(2, '0')].join('-');
    }

    function setSelect(select, entries, placeholder, label) {
        if (!select) return;
        select.replaceChildren(option('', placeholder));
        entries.forEach(entry => select.appendChild(option(entry.id, label(entry))));
    }

    /* =========================================================================
       TÙY BIẾN CỘT & GHIM CỘT CHUẨN LỄ TÂN (ReceptionColCustomizer)
       ========================================================================= */
    function initApptColCustomizer() {
        const table = $('portalApptDataTable');
        const btn = $('btnPortalApptCols');
        const pop = $('popPortalApptCols');
        const list = $('listPortalApptCols');
        const badge = $('badgePortalApptCols');
        if (!table || !btn || !pop || !list) return null;

        const storageKey = 'portal_appt_cols_v2';
        const ths = Array.from(table.querySelectorAll('thead th[data-col]'));
        let state = {};
        try {
            state = JSON.parse(localStorage.getItem(storageKey) || '{}');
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
                    leftOffset += th.offsetWidth || 140;
                }
            });

            if (badge) {
                badge.style.display = pinnedCount > 0 ? 'inline-block' : 'none';
                badge.textContent = `${pinnedCount} ghim`;
            }
            try {
                localStorage.setItem(storageKey, JSON.stringify(state));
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
        return { applyState };
    }

    /* =========================================================================
       1. MÀN HÌNH DANH SÁCH LỊCH HẸN CHUẨN LỄ TÂN (listPage)
       ========================================================================= */
    async function listPage() {
        const colCustomizer = initApptColCustomizer();
        const options = await request('/options');
        const quickProfileSelect = $('quickProfileSelect');
        const advProfileSelect = $('profileFilter');
        const advBranchSelect = $('advFilterBranch');
        const advSessionSelect = $('advFilterSession');
        const advTypeSelect = $('advFilterType');
        const btnToggleAdv = $('btnTogglePortalAdvFilter');
        const advPanel = $('portalAdvFilterPanel');
        const advCountBadge = $('portalAdvFilterCount');
        const btnResetAdv = $('btnResetPortalAdvFilter');
        const searchInput = $('portalApptSearchInput');
        const clearSearchBtn = $('btnClearApptSearch');

        let currentProfileFilter = new URLSearchParams(location.search).get('profileId') || '';
        let currentStatusFilter = '';
        let currentPeriod = 'ALL';
        let portalApptCurrentPage = 1;
        let portalApptPageSize = 10;
        let allAppointmentsCache = [];
        const profileMap = new Map();

        const pageSizeSelect = $('portalApptPageSizeSelect');
        if (pageSizeSelect) {
            pageSizeSelect.addEventListener('change', (e) => {
                portalApptPageSize = Number(e.target.value) || 10;
                portalApptCurrentPage = 1;
                renderFilteredAppointments(true);
            });
        }

        function renderPortalApptPagination(total) {
            const bar = $('portalApptPaginationBar');
            const totalEl = $('portalApptTotalCountText');
            const fromEl = $('portalApptPageRangeFrom');
            const toEl = $('portalApptPageRangeTo');
            const navEl = $('portalApptPaginationNav');
            if (!bar || !navEl) return;

            if (total === 0) {
                bar.style.display = 'none';
                return;
            }
            bar.style.display = 'flex';
            const totalPages = Math.max(1, Math.ceil(total / portalApptPageSize));
            if (portalApptCurrentPage > totalPages) portalApptCurrentPage = totalPages;
            const from = (portalApptCurrentPage - 1) * portalApptPageSize + 1;
            const to = Math.min(portalApptCurrentPage * portalApptPageSize, total);

            if (totalEl) totalEl.textContent = String(total);
            if (fromEl) fromEl.textContent = String(from);
            if (toEl) toEl.textContent = String(to);

            navEl.innerHTML = `
                <button type="button" class="cv-nav-btn" ${portalApptCurrentPage <= 1 ? 'disabled' : ''} data-p="1" title="Trang đầu"><i class="bi bi-chevron-bar-left"></i></button>
                <button type="button" class="cv-nav-btn" ${portalApptCurrentPage <= 1 ? 'disabled' : ''} data-p="${portalApptCurrentPage - 1}" title="Trang trước"><i class="bi bi-chevron-left"></i></button>
                <button type="button" class="cv-nav-btn" ${portalApptCurrentPage >= totalPages ? 'disabled' : ''} data-p="${portalApptCurrentPage + 1}" title="Trang sau"><i class="bi bi-chevron-right"></i></button>
                <button type="button" class="cv-nav-btn" ${portalApptCurrentPage >= totalPages ? 'disabled' : ''} data-p="${totalPages}" title="Trang cuối"><i class="bi bi-chevron-bar-right"></i></button>
            `;
            navEl.querySelectorAll('button[data-p]').forEach(btn => {
                btn.addEventListener('click', () => {
                    const p = Number(btn.dataset.p);
                    if (p >= 1 && p <= totalPages && p !== portalApptCurrentPage) {
                        portalApptCurrentPage = p;
                        renderFilteredAppointments(true);
                    }
                });
            });
        }

        // Populate Family Member Dropdowns (both quick dropdown and advanced filter select)
        if (options.profiles && options.profiles.length > 0) {
            options.profiles.forEach(p => {
                const tokenVal = p.patientToken || String(p.id);
                profileMap.set(String(p.id), p);
                profileMap.set(tokenVal, p);
                const roleLabel = p.relation || (p.self ? 'Chủ hộ' : 'Người phụ thuộc');
                const text = `${p.name} (${p.code || 'BN'} · ${roleLabel})`;
                if (quickProfileSelect) quickProfileSelect.appendChild(option(tokenVal, text));
                if (advProfileSelect) advProfileSelect.appendChild(option(tokenVal, text));
            });
            if (currentProfileFilter) {
                const matched = profileMap.get(currentProfileFilter);
                if (matched) currentProfileFilter = matched.patientToken || String(matched.id);
                if (quickProfileSelect) quickProfileSelect.value = currentProfileFilter;
                if (advProfileSelect) advProfileSelect.value = currentProfileFilter;
            }
        }

        // Populate Branch Filter in Advanced Panel
        if (advBranchSelect && options.branches) {
            options.branches.forEach(b => {
                advBranchSelect.appendChild(option(String(b.id), b.name));
            });
        }

        function syncAdvBadge() {
            let count = 0;
            if (currentProfileFilter) count++;
            if (advBranchSelect?.value) count++;
            if (advSessionSelect?.value) count++;
            if (advTypeSelect?.value) count++;
            if (advCountBadge) {
                advCountBadge.textContent = String(count);
                advCountBadge.classList.toggle('d-none', count === 0);
            }
        }

        if (quickProfileSelect) {
            quickProfileSelect.addEventListener('change', () => {
                currentProfileFilter = quickProfileSelect.value || '';
                if (advProfileSelect) advProfileSelect.value = currentProfileFilter;
                syncAdvBadge();
                renderFilteredAppointments();
            });
        }
        if (advProfileSelect) {
            advProfileSelect.addEventListener('change', () => {
                currentProfileFilter = advProfileSelect.value || '';
                if (quickProfileSelect) quickProfileSelect.value = currentProfileFilter;
                syncAdvBadge();
                renderFilteredAppointments();
            });
        }
        [advBranchSelect, advSessionSelect, advTypeSelect].forEach(sel => {
            if (sel) {
                sel.addEventListener('change', () => {
                    syncAdvBadge();
                    renderFilteredAppointments();
                });
            }
        });

        if (btnToggleAdv && advPanel) {
            btnToggleAdv.addEventListener('click', () => {
                const isOpen = advPanel.style.display !== 'none';
                advPanel.style.display = isOpen ? 'none' : 'block';
                btnToggleAdv.classList.toggle('active', !isOpen);
            });
        }

        if (btnResetAdv) {
            btnResetAdv.addEventListener('click', () => {
                currentProfileFilter = '';
                if (quickProfileSelect) quickProfileSelect.value = '';
                if (advProfileSelect) advProfileSelect.value = '';
                if (advBranchSelect) advBranchSelect.value = '';
                if (advSessionSelect) advSessionSelect.value = '';
                if (advTypeSelect) advTypeSelect.value = '';
                syncAdvBadge();
                renderFilteredAppointments();
            });
        }

        // Period Filter Buttons (Tất cả / Hôm nay / Tuần này / Tháng này)
        const periodGroup = $('portalPeriodGroup');
        if (periodGroup) {
            periodGroup.querySelectorAll('[data-period]').forEach(btn => {
                btn.addEventListener('click', () => {
                    periodGroup.querySelectorAll('[data-period]').forEach(b => b.classList.remove('active'));
                    btn.classList.add('active');
                    currentPeriod = btn.getAttribute('data-period') || 'ALL';
                    renderFilteredAppointments();
                });
            });
        }

        // Status Filter Buttons
        const statusRow = $('statusFilterRow');
        if (statusRow) {
            statusRow.querySelectorAll('.status-pill-btn').forEach(btn => {
                btn.addEventListener('click', () => {
                    statusRow.querySelectorAll('.status-pill-btn').forEach(b => b.classList.remove('active'));
                    btn.classList.add('active');
                    currentStatusFilter = btn.dataset.status || '';
                    renderFilteredAppointments();
                });
            });
        }

        if (searchInput) {
            searchInput.addEventListener('input', () => {
                const q = searchInput.value.trim();
                if (clearSearchBtn) clearSearchBtn.style.display = q ? 'inline-flex' : 'none';
                renderFilteredAppointments();
            });
        }
        if (clearSearchBtn) {
            clearSearchBtn.addEventListener('click', () => {
                if (searchInput) searchInput.value = '';
                clearSearchBtn.style.display = 'none';
                renderFilteredAppointments();
            });
        }

        function matchPeriod(isoDate) {
            if (!isoDate || currentPeriod === 'ALL') return true;
            const todayStr = localDate(0);
            if (currentPeriod === 'TODAY') return isoDate === todayStr;
            const [y, m, d] = isoDate.split('-').map(Number);
            const target = new Date(y, m - 1, d);
            const now = new Date();
            if (currentPeriod === 'MONTH') {
                return target.getFullYear() === now.getFullYear() && target.getMonth() === now.getMonth();
            }
            if (currentPeriod === 'WEEK') {
                const dayOfWeek = (now.getDay() + 6) % 7; // Monday = 0
                const startOfWeek = new Date(now.getFullYear(), now.getMonth(), now.getDate() - dayOfWeek);
                const endOfWeek = new Date(startOfWeek.getFullYear(), startOfWeek.getMonth(), startOfWeek.getDate() + 6, 23, 59, 59);
                return target >= startOfWeek && target <= endOfWeek;
            }
            return true;
        }

        async function fetchAppointments() {
            const rows = $('appointmentRows');
            rows.innerHTML = `<tr><td colspan="6" class="text-muted text-center py-5">
                <div class="spinner-border spinner-border-sm text-primary me-2" role="status"></div>
                Đang tải dữ liệu lịch hẹn…
            </td></tr>`;
            try {
                allAppointmentsCache = await request('');
                if ($('allCountBadge')) $('allCountBadge').textContent = String(allAppointmentsCache.length);
                syncAdvBadge();
                renderFilteredAppointments();
            } catch (e) {
                error(e.message);
                rows.innerHTML = `<tr><td colspan="6" class="text-danger text-center py-4">
                    <i class="bi bi-exclamation-circle me-2"></i>Không thể tải danh sách lịch hẹn.
                </td></tr>`;
            }
        }

        function renderFilteredAppointments(preservePage = false) {
            if (!preservePage) portalApptCurrentPage = 1;
            const rows = $('appointmentRows');
            rows.replaceChildren();

            let scoped = allAppointmentsCache.filter(a => matchPeriod(a.date));

            if (currentProfileFilter) {
                scoped = scoped.filter(a => a.patientToken === currentProfileFilter || String(a.profileId) === currentProfileFilter);
            }
            if (advBranchSelect?.value) {
                scoped = scoped.filter(a => String(a.branchId) === advBranchSelect.value);
            }
            if (advSessionSelect?.value) {
                scoped = scoped.filter(a => a.session === advSessionSelect.value);
            }
            if (advTypeSelect?.value === 'RE_EXAM') {
                scoped = scoped.filter(a => a.code && a.code.startsWith('TK'));
            } else if (advTypeSelect?.value === 'NEW') {
                scoped = scoped.filter(a => !a.code || !a.code.startsWith('TK'));
            }

            const q = (searchInput?.value || '').trim().toLowerCase();
            if (q) {
                scoped = scoped.filter(a => {
                    const hay = `${a.code || ''} ${a.patientName || ''} ${a.branchName || ''} ${a.serviceName || ''} ${a.symptoms || ''} ${a.requestedDoctorName || ''} ${a.date || ''}`.toLowerCase();
                    return hay.includes(q);
                });
            }

            const statusCounts = {
                '': scoped.length,
                PENDING: scoped.filter(a => a.status === 'PENDING').length,
                CONFIRMED: scoped.filter(a => a.status === 'CONFIRMED').length,
                CHECKED_IN: scoped.filter(a => a.status === 'CHECKED_IN').length,
                COMPLETED: scoped.filter(a => a.status === 'COMPLETED').length,
                CANCELLED: scoped.filter(a => a.status === 'CANCELLED' || a.status === 'NO_SHOW').length
            };
            document.querySelectorAll('[data-count-for]').forEach(el => {
                const key = el.getAttribute('data-count-for') ?? '';
                el.textContent = String(statusCounts[key] ?? 0);
            });

            let filtered = scoped;
            if (currentStatusFilter === 'CANCELLED') {
                filtered = filtered.filter(a => a.status === 'CANCELLED' || a.status === 'NO_SHOW');
            } else if (currentStatusFilter) {
                filtered = filtered.filter(a => a.status === currentStatusFilter);
            }

            if ($('showingCount')) $('showingCount').textContent = `${filtered.length} lịch hẹn`;

            if (!filtered || filtered.length === 0) {
                renderPortalApptPagination(0);
                const emptyRow = document.createElement('tr');
                emptyRow.innerHTML = `
                    <td colspan="6" class="p-0">
                        <div class="rc-empty-state">
                            <svg viewBox="0 0 220 170" fill="none" xmlns="http://www.w3.org/2000/svg" aria-hidden="true">
                                <ellipse cx="110" cy="148" rx="76" ry="12" fill="#E2E8F0" opacity="0.7" />
                                <rect x="48" y="24" width="96" height="118" rx="14" fill="#FFFFFF" stroke="#94A3B8" stroke-width="3" />
                                <rect x="76" y="14" width="40" height="18" rx="6" fill="#0284C7" />
                                <rect x="64" y="50" width="44" height="8" rx="4" fill="#BAE6FD" />
                                <rect x="64" y="68" width="64" height="7" rx="3.5" fill="#E2E8F0" />
                                <rect x="64" y="84" width="52" height="7" rx="3.5" fill="#E2E8F0" />
                                <circle cx="148" cy="102" r="30" fill="#EFF6FF" stroke="#0284C7" stroke-width="3" />
                                <line x1="170" y1="124" x2="188" y2="142" stroke="#0284C7" stroke-width="6" stroke-linecap="round" />
                            </svg>
                            <h5>Không có lịch hẹn phù hợp</h5>
                            <p>Chưa có lịch hẹn nào trong khoảng thời gian hoặc bộ lọc đang chọn. Nếu bạn là khách vãng lai đã hoàn tất khám tại phòng khám, vui lòng xem lịch sử khám và bệnh án tại mục Hồ sơ của tôi.</p>
                            <div class="d-flex align-items-center justify-content-center gap-2 flex-wrap mt-2">
                                <a href="/portal/appointments/new" class="rc-btn-tonal">
                                    <i class="bi bi-calendar-plus"></i>
                                    <span>Đặt lịch khám mới</span>
                                </a>
                                <a href="/portal/records" class="btn btn-sm btn-outline-primary d-inline-flex align-items-center gap-1 rounded-3 px-3 py-1">
                                    <i class="bi bi-journal-medical"></i>
                                    <span>Xem kết quả khám &amp; Hồ sơ bệnh án</span>
                                </a>
                            </div>
                        </div>
                    </td>
                `;
                rows.appendChild(emptyRow);
                return;
            }

            renderPortalApptPagination(filtered.length);
            const startIdx = (portalApptCurrentPage - 1) * portalApptPageSize;
            const pageSlice = filtered.slice(startIdx, startIdx + portalApptPageSize);

            // Dòng nhóm theo ngày (rc-group-row) chuẩn bảng Quản lý lịch hẹn Lễ tân
            const showDateGroupHeaders = new Set(pageSlice.map(a => a.date)).size > 1;
            let lastDate = null;

            pageSlice.forEach(a => {
                if (showDateGroupHeaders && a.date !== lastDate) {
                    lastDate = a.date;
                    const dayCount = filtered.filter(item => item.date === lastDate).length;
                    const groupTr = document.createElement('tr');
                    groupTr.className = 'rc-group-row';
                    groupTr.innerHTML = `
                        <td colspan="6">
                            <div class="rc-group-row-inner">
                                <span><i class="bi bi-calendar3 text-primary me-2"></i>${escapeHtml(formatDayWithWeekday(lastDate))}</span>
                                <span class="badge bg-white text-secondary border fw-semibold">${dayCount} ca hẹn</span>
                            </div>
                        </td>
                    `;
                    rows.appendChild(groupTr);
                }

                const tr = document.createElement('tr');
                tr.className = 'dv-data-row';

                // 1. GIỜ HẸN (Chuẩn Lễ tân: Giờ font-monospace + Badge Ca + Ngày)
                const tdTime = document.createElement('td');
                tdTime.setAttribute('data-col', 'sessionTime');
                const resolveSessionShort = (sess, timeStr) => {
                    if (sess === 'MORNING') return 'Sáng';
                    if (sess === 'AFTERNOON') return 'Chiều';
                    if (sess === 'EVENING') return 'Tối';
                    if (timeStr && /^\d{2}:\d{2}/.test(timeStr)) {
                        const h = parseInt(timeStr.slice(0, 2), 10);
                        if (h < 12) return 'Sáng';
                        if (h < 18) return 'Chiều';
                        return 'Tối';
                    }
                    return 'Linh động';
                };
                const timeStr = a.expectedTime ? a.expectedTime.slice(0, 5) : 'Linh động';
                const sessLabel = resolveSessionShort(a.session, a.expectedTime);
                const parts = (a.date || '').split('-');
                const dateFormatted = parts.length === 3 ? `${parts[2]}/${parts[1]}/${parts[0]}` : a.date;
                tdTime.innerHTML = `
                    <div class="d-flex align-items-center gap-2">
                        <span class="fw-bold text-dark font-monospace" style="font-size: 13.5px;">${escapeHtml(timeStr)}</span>
                        <span class="badge bg-light text-secondary border fw-semibold" style="font-size: 12px;">${sessLabel}</span>
                    </div>
                    <div class="text-muted" style="font-size: 12px; margin-top: 2px;">${escapeHtml(dateFormatted)}</div>
                `;
                tr.appendChild(tdTime);

                // 2. KHÁCH HÀNG (Chuẩn Lễ tân: .rc-patient-cell Tên đậm + Mã lịch .dv-code-pill · Quan hệ gia đình)
                const tdPatient = document.createElement('td');
                tdPatient.setAttribute('data-col', 'patientName');
                const prof = profileMap.get(String(a.profileId));
                const relationText = prof ? (prof.relation || (prof.self ? 'Bản thân' : 'Người phụ thuộc')) : 'Gia đình';
                const isReExam = a.code && a.code.startsWith('TK');
                const apptRef = a.appointmentToken || a.id;
                tdPatient.innerHTML = `
                    <div class="rc-patient-cell">
                        <a href="/portal/appointments/${apptRef}" class="rc-patient-name" title="${escapeHtml(a.patientName || '')}">
                            ${escapeHtml(a.patientName || 'Thành viên')}
                        </a>
                        <div class="rc-patient-meta">
                            <a href="/portal/appointments/${apptRef}" class="dv-code-pill">${escapeHtml(a.code)}</a>
                            <span>·</span>
                            <span>${escapeHtml(relationText)}</span>
                            ${isReExam ? `<span class="badge bg-primary-subtle text-primary border border-primary-subtle" style="font-size: 10.5px;">Tái khám</span>` : ''}
                        </div>
                    </div>
                `;
                tr.appendChild(tdPatient);

                // 3. NỘI DUNG & DỊCH VỤ (Chuẩn Lễ tân: Dịch vụ đậm + Ghi chú/Triệu chứng & Cơ sở bên dưới)
                const tdService = document.createElement('td');
                tdService.setAttribute('data-col', 'symptoms');
                const serviceTitle = escapeHtml(a.serviceName || 'Khám & tư vấn tổng quát');
                const noteContent = a.symptoms || '';
                tdService.innerHTML = `
                    <div class="fw-medium text-dark">${serviceTitle}</div>
                    <div class="text-muted mt-1 d-flex align-items-center gap-2 flex-wrap" style="font-size: 12px;">
                        <span><i class="bi bi-hospital text-primary me-1"></i>${escapeHtml(a.branchName || 'Phòng khám')}</span>
                        ${noteContent ? `<span>· <i class="bi bi-journal-text text-secondary me-1"></i><span class="text-truncate d-inline-block align-bottom" style="max-width: 220px;" title="${escapeHtml(noteContent)}">${escapeHtml(noteContent)}</span></span>` : ''}
                    </div>
                `;
                tr.appendChild(tdService);

                // 4. BÁC SĨ PHỤ TRÁCH (Chuẩn Lễ tân)
                const tdDoctor = document.createElement('td');
                tdDoctor.setAttribute('data-col', 'doctor');
                if (a.requestedDoctorName) {
                    tdDoctor.className = 'text-dark fw-medium';
                    tdDoctor.textContent = /^\s*BS\.?\s*/i.test(a.requestedDoctorName) ? a.requestedDoctorName : `BS. ${a.requestedDoctorName}`;
                } else {
                    tdDoctor.className = 'text-muted';
                    tdDoctor.textContent = 'Chưa chỉ định';
                }
                tr.appendChild(tdDoctor);

                // 5. TRẠNG THÁI (Hệ màu thống nhất .rc-status-pill)
                const tdStatus = document.createElement('td');
                tdStatus.setAttribute('data-col', 'status');
                tdStatus.className = 'text-center';
                tdStatus.innerHTML = `
                    <span class="rc-status-pill ${statusClass[a.status] || 'st-muted'}">
                        ${escapeHtml(statusLabel[a.status] || a.status)}
                    </span>
                `;
                tr.appendChild(tdStatus);

                // 6. THAO TÁC (Chuẩn Lễ tân: 1 nút Chi tiết + Menu ⋯ cho Đổi lịch / Hủy lịch)
                const tdAction = document.createElement('td');
                tdAction.setAttribute('data-col', 'actions');
                tdAction.className = 'text-end';
                const isMutable = a.status === 'PENDING' || a.status === 'CONFIRMED';
                if (!isMutable) {
                    tdAction.innerHTML = `
                        <div class="rc-row-actions">
                            <a href="/portal/appointments/${apptRef}" class="rc-action-btn" title="Xem chi tiết lịch hẹn">
                                <i class="bi bi-eye text-primary"></i><span>Chi tiết</span>
                            </a>
                        </div>
                    `;
                } else {
                    tdAction.innerHTML = `
                        <div class="rc-row-actions">
                            <a href="/portal/appointments/${apptRef}" class="rc-action-btn is-tonal" title="Xem chi tiết lịch hẹn">
                                <i class="bi bi-eye"></i><span>Chi tiết</span>
                            </a>
                            <div class="dropdown">
                                <button type="button" class="rc-action-btn is-icon-only" data-bs-toggle="dropdown" aria-expanded="false" title="Thao tác khác">
                                    <i class="bi bi-three-dots"></i>
                                </button>
                                <ul class="dropdown-menu dropdown-menu-end shadow-sm border rounded-3 py-1" style="min-width: 155px;">
                                    <li>
                                        <a class="dropdown-item small fw-semibold d-flex align-items-center gap-2" href="/portal/appointments/${apptRef}/change">
                                            <i class="bi bi-pencil text-primary"></i><span>Sửa / Đổi lịch</span>
                                        </a>
                                    </li>
                                    <li><hr class="dropdown-divider my-1"></li>
                                    <li>
                                        <a class="dropdown-item small fw-semibold text-danger d-flex align-items-center gap-2" href="/portal/appointments/${apptRef}">
                                            <i class="bi bi-trash"></i><span>Hủy lịch hẹn</span>
                                        </a>
                                    </li>
                                </ul>
                            </div>
                        </div>
                    `;
                }
                tr.appendChild(tdAction);

                rows.appendChild(tr);
            });

            if (colCustomizer) colCustomizer.applyState();
        }

        await fetchAppointments();
    }

    /* =========================================================================
       2. MÀN HÌNH ĐẶT / ĐỔI LỊCH HẸN (formPage)
       ========================================================================= */
    async function formPage() {
        const form = $('appointmentForm');
        const id = form.dataset.appointmentId || '';
        const editing = Boolean(id);
        const queryParams = new URLSearchParams(location.search);
        const preSelectedProfileId = form.dataset.selectedProfileId || queryParams.get('profileId') || '';
        const preSelectedBranchId = queryParams.get('branchId') || form.dataset.defaultBranchId || '';
        const preSelectedServiceId = queryParams.get('serviceId') || '';
        const preSelectedDoctorId = queryParams.get('doctorId') || '';
        const preSelectedDate = queryParams.get('date') || '';
        const preSelectedSession = queryParams.get('session') || '';
        const preSelectedSlotTime = queryParams.get('slotTime') || '';
        const options = await request('/options');
        const serviceDurations = new Map((options.services || []).map(s => [String(s.id), Number(s.durationMinutes || 30)]));

        setSelect($('branchId'), options.branches, 'Chọn chi nhánh khám', b => b.name);
        setSelect($('serviceId'), options.services, 'Khám & tư vấn tổng quát (30 phút)', s => `${s.name} · ${s.durationMinutes} phút`);
        $('appointmentDate').min = localDate();
        $('appointmentDate').max = localDate(90);

        let current = null;
        let available = false;
        let hasSessionConflict = false;
        let appliedInitialDoctorPreselect = false;
        let sequence = 0;

        function updateStickySummary() {
            const pSel = $('profileId');
            const pName = editing
                ? (current?.patientName || 'Thành viên gia đình')
                : (pSel?.selectedOptions?.[0]?.textContent || 'Đang chọn...');
            if ($('sumPatientName')) $('sumPatientName').textContent = pName;

            const bSel = $('branchId');
            const bName = bSel?.value ? (bSel.selectedOptions?.[0]?.textContent || 'Đã chọn') : 'Chưa chọn';
            if ($('sumBranchName')) $('sumBranchName').textContent = bName;

            const sSel = $('serviceId');
            const sName = editing
                ? (current?.serviceName
                    ? `${current.serviceName}${current.durationMinutes ? ' (' + current.durationMinutes + ' phút)' : ''}`
                    : 'Khám tổng quát')
                : (sSel?.value ? (sSel.selectedOptions?.[0]?.textContent || 'Khám tổng quát') : 'Khám tổng quát (30 phút)');
            if ($('sumServiceName')) $('sumServiceName').textContent = sName;

            const dVal = $('appointmentDate')?.value;
            const sessSel = $('preferredSession');
            const sessName = sessSel?.value ? (sessSel.selectedOptions?.[0]?.textContent || sessSel.value) : '';
            if ($('sumDateSession')) {
                $('sumDateSession').textContent = dVal ? `${dateLabel(dVal)}${sessName ? ' · ' + sessName : ''}` : 'Chưa chọn';
            }

            const slotVal = $('slotTime')?.value;
            const docSel = $('doctorId');
            const docName = docSel?.value ? (docSel.selectedOptions?.[0]?.textContent || '') : 'Lễ tân điều phối';
            if ($('sumSlotDoctor')) {
                $('sumSlotDoctor').textContent = slotVal ? `${slotVal} · ${docName}` : docName;
            }
        }

        // Render Profile Selection Cards (FT35)
        const cardsGrid = $('profileCardsGrid');
        const profileSelect = $('profileId');
        if (cardsGrid && !editing) {
            cardsGrid.replaceChildren();
            if (profileSelect) profileSelect.replaceChildren();
            if (!options.profiles || options.profiles.length === 0) {
                cardsGrid.innerHTML = `
                    <div class="alert alert-warning p-3 w-100 rounded-3">
                        <i class="bi bi-exclamation-triangle-fill me-2 fs-5 text-warning"></i>
                        <strong>Chưa có hồ sơ bệnh nhân:</strong> Vui lòng tạo hồ sơ bệnh nhân trước khi đặt lịch.
                        <a href="/portal/records/new" class="btn btn-sm btn-primary ms-3 text-nowrap"><i class="bi bi-person-plus me-1"></i>Tạo hồ sơ ngay</a>
                    </div>
                `;
                $('submitAppointment').disabled = true;
            } else {
                const matchedPreselect = preSelectedProfileId
                    ? options.profiles.find(p => p.patientToken === preSelectedProfileId || String(p.id) === String(preSelectedProfileId))
                    : null;
                let targetId = matchedPreselect ? String(matchedPreselect.id) : '';
                if (!targetId) {
                    const selfOrFirst = options.profiles.find(p => p.self) || options.profiles[0];
                    targetId = String(selfOrFirst.id);
                }

                options.profiles.forEach(p => {
                    if (profileSelect) {
                        const opt = document.createElement('option');
                        opt.value = String(p.id);
                        opt.textContent = p.name || String(p.id);
                        profileSelect.appendChild(opt);
                    }
                    const card = document.createElement('div');
                    const isSelected = String(p.id) === String(targetId);
                    card.className = `profile-card-option ${isSelected ? 'selected' : ''}`;
                    card.dataset.profileId = String(p.id);

                    const firstChar = (p.name || 'A').charAt(0);
                    card.innerHTML = `
                        <div class="radio-indicator"></div>
                        <div class="patient-avatar-mini">
                            ${p.avatarUrl ? `<img src="${escapeHtml(p.avatarUrl)}" alt="${escapeHtml(p.name)}">` : `<span>${escapeHtml(firstChar)}</span>`}
                        </div>
                        <div class="profile-card-info">
                            <h4>${escapeHtml(p.name)}</h4>
                            <div class="d-flex align-items-center gap-1 flex-wrap">
                                <span class="role-badge ${p.self ? 'self' : 'dependent'}" style="font-size: 10.5px; padding: 1px 7px;">
                                    ${escapeHtml(p.relation || (p.self ? 'Chủ hộ' : 'Phụ thuộc'))}
                                </span>
                                <span class="dv-code-pill" style="font-size: 11px; padding: 1px 6px;">${escapeHtml(p.code)}</span>
                            </div>
                        </div>
                    `;

                    card.addEventListener('click', () => {
                        cardsGrid.querySelectorAll('.profile-card-option').forEach(c => c.classList.remove('selected'));
                        card.classList.add('selected');
                        $('profileId').value = String(p.id);
                        clearError();
                        updateStickySummary();
                        availability().catch(e => error(e.message));
                    });

                    cardsGrid.appendChild(card);
                });

                $('profileId').value = String(targetId);
            }
        }

        if (editing) {
            const detail = await request(`/${id}`);
            current = detail.appointment;
            if ($('step1Container')) $('step1Container').hidden = true;
            if ($('profileId')) $('profileId').disabled = true;
            $('branchId').value = current.branchId;
            $('appointmentDate').value = current.date;
            $('preferredSession').value = current.session;
            $('branchId').disabled = true;
            $('serviceField').hidden = true;
            $('symptomsSection').hidden = true;
            $('submitAppointment').innerHTML = '<i class="bi bi-check2-circle"></i><span>Lưu thay đổi lịch hẹn</span>';
        } else {
            if (preSelectedBranchId && options.branches?.some(b => String(b.id) === String(preSelectedBranchId))) {
                $('branchId').value = String(preSelectedBranchId);
            } else if (options.branches && options.branches.length > 0 && !$('branchId').value) {
                $('branchId').value = String(options.branches[0].id);
            }
            if (preSelectedServiceId && options.services?.some(s => String(s.id) === String(preSelectedServiceId))) {
                $('serviceId').value = String(preSelectedServiceId);
            }
            if (preSelectedDate && preSelectedDate >= localDate()) {
                $('appointmentDate').value = preSelectedDate;
            } else if (!$('appointmentDate').value) {
                const now = new Date();
                const offset = now.getHours() >= 17 ? 1 : 0;
                $('appointmentDate').value = localDate(offset);
            }
            if (preSelectedSession) {
                $('preferredSession').value = preSelectedSession;
            } else if (!$('preferredSession').value) {
                const hour = new Date().getHours();
                if (hour < 11) $('preferredSession').value = 'MORNING';
                else if (hour < 16) $('preferredSession').value = 'AFTERNOON';
                else $('preferredSession').value = 'EVENING';
            }
        }

        updateStickySummary();

        async function loadSlots(token) {
            const select = $('slotTime');
            const previous = select.value || preSelectedSlotTime.slice(0, 5) || (current?.expectedTime || '').slice(0, 5);
            const duration = (!editing && $('serviceId')?.value)
                ? (serviceDurations.get(String($('serviceId').value)) || 30)
                : (current?.durationMinutes || 30);
            if ($('slotDurationNote')) {
                $('slotDurationNote').textContent = `Thời lượng dự kiến: ${duration} phút`;
            }
            select.disabled = true;
            if ($('submitAppointment')) $('submitAppointment').disabled = true;
            select.replaceChildren(option('', 'Đang kiểm tra giờ khám…'));
            const params = new URLSearchParams({
                branchId: $('branchId').value,
                date: $('appointmentDate').value,
                sessionPeriod: $('preferredSession').value,
                includeOverlap: 'true'
            });
            const chosenDoctorId = $('doctorId').value;
            if (chosenDoctorId) params.set('doctorId', chosenDoctorId);
            if (!editing && $('serviceId').value) params.set('serviceId', $('serviceId').value);
            if (editing) params.set('excludeAppointmentId', id);

            let list = [];
            try {
                list = await request(`/slots?${params}`);
            } catch (err) {
                console.warn('Cannot load granular slots:', err);
            }
            if (token !== sequence) return;
            select.replaceChildren();

            if (list && list.length > 0 && !hasSessionConflict) {
                list.forEach(slot => {
                    const start = slot.time.slice(0, 5);
                    const label = slot.remaining > 0 ? start : `${start} (Có thể đông/trùng)`;
                    select.appendChild(option(start, label));
                });
                if (previous && list.some(slot => slot.time.slice(0, 5) === previous)) {
                    select.value = previous;
                } else {
                    const firstFree = list.find(slot => slot.remaining > 0);
                    select.value = (firstFree || list[0]).time.slice(0, 5);
                }
                select.disabled = false;
                $('submitAppointment').disabled = false;
                if (chosenDoctorId) {
                    const selectedDocName = $('doctorId').selectedOptions[0]?.textContent || 'bác sĩ đã chọn';
                    $('availabilityMessage').innerHTML = `<i class="bi bi-person-check-fill fs-5 me-2 text-success"></i><span>Đang hiển thị <strong>${list.length} mốc giờ</strong> của ${escapeHtml(selectedDocName)}.</span>`;
                    $('availabilityMessage').className = 'appointment-availability is-success d-flex align-items-center';
                }
                updateStickySummary();
                await checkOverlapForSelectedSlot(token);
            } else if (hasSessionConflict) {
                select.appendChild(option('', 'Hồ sơ đã có lịch hẹn trong buổi này'));
                select.disabled = true;
                $('submitAppointment').disabled = true;
                updateStickySummary();
            } else if (chosenDoctorId) {
                select.appendChild(option('', `Bác sĩ không còn giờ trống ${duration} phút trong buổi này`));
                select.disabled = true;
                $('submitAppointment').disabled = true;
                $('availabilityMessage').innerHTML = `<i class="bi bi-calendar-x-fill fs-5 me-2 text-warning"></i><span>Bác sĩ đã chọn không còn sức chứa cho <strong>${duration} phút</strong> trong buổi này. Vui lòng chọn bác sĩ khác hoặc bỏ chọn bác sĩ.</span>`;
                $('availabilityMessage').className = 'appointment-availability is-error d-flex align-items-center';
                updateStickySummary();
            } else {
                select.appendChild(option('', 'Không còn giờ phù hợp'));
                select.disabled = true;
                $('submitAppointment').disabled = true;
                $('availabilityMessage').innerHTML = '<i class="bi bi-x-circle-fill fs-5 me-2 text-danger"></i><span>Không còn giờ phù hợp trong buổi này. Vui lòng chọn buổi khám hoặc ngày khác.</span>';
                $('availabilityMessage').className = 'appointment-availability is-error d-flex align-items-center';
                updateStickySummary();
            }
        }

        async function availability() {
            const token = ++sequence;
            const branchId = $('branchId').value, date = $('appointmentDate').value, session = $('preferredSession').value;
            const doctor = $('doctorId'), message = $('availabilityMessage'), button = $('submitAppointment');
            available = false; hasSessionConflict = false; button.disabled = true; doctor.disabled = true;
            $('slotTime').disabled = true; $('slotTime').replaceChildren(option('', 'Chọn ngày và buổi trước'));
            doctor.replaceChildren(option('', 'Không yêu cầu cụ thể · Lễ tân phân bổ'));
            message.className = 'appointment-availability d-flex align-items-center gap-2';
            updateStickySummary();

            if (!branchId || !date || !session) {
                message.innerHTML = '<i class="bi bi-info-circle-fill fs-5 me-2 text-primary"></i><span>Vui lòng chọn cơ sở, ngày và buổi khám để kiểm tra khả năng tiếp nhận.</span>';
                return;
            }
            message.innerHTML = '<div class="spinner-border spinner-border-sm text-primary me-2"></div><span>Đang kiểm tra khả năng tiếp nhận…</span>';
            const exclude = editing ? `&excludeAppointmentId=${encodeURIComponent(id)}` : '';
            const activeProfileId = editing ? (current?.profileId || $('profileId').value) : $('profileId').value;
            const activeProf = (options.profiles || []).find(p => String(p.id) === String(activeProfileId));
            const activeProfileRef = editing ? (current?.patientToken || activeProf?.patientToken || '') : (activeProf?.patientToken || '');
            const profParam = activeProfileRef ? `&profileId=${encodeURIComponent(activeProfileRef)}` : '';
            const result = await request(`/availability?branchId=${encodeURIComponent(branchId)}&date=${encodeURIComponent(date)}&sessionPeriod=${encodeURIComponent(session)}${exclude}${profParam}`);
            if (token !== sequence) return;

            if (result.patientHasSameSessionConflict) {
                hasSessionConflict = true;
                message.innerHTML = `<i class="bi bi-exclamation-octagon-fill fs-5 me-2 text-danger"></i><span>${escapeHtml(result.conflictMessage || 'Hồ sơ này đã có lịch hẹn chưa hoàn thành trong cùng ngày.')} <a href="/portal/appointments" class="btn btn-sm btn-outline-danger ms-2 fw-semibold">Xem lịch hiện tại</a></span>`;
                message.className = 'appointment-availability is-error d-flex align-items-center';
                $('slotTime').replaceChildren(option('', 'Không thể đặt thêm lịch trong cùng ngày'));
                $('slotTime').disabled = true;
                return;
            }

            if (!result.available) {
                const isSoftFullSession = result.reason && result.reason.includes('đầy');
                if (!isSoftFullSession) {
                    message.innerHTML = `<i class="bi bi-exclamation-octagon-fill fs-5 me-2 text-danger"></i><span>${escapeHtml(result.reason || 'Buổi khám hiện không khả dụng.')}</span>`;
                    message.className = 'appointment-availability is-error d-flex align-items-center';
                    return;
                }
                if (Array.isArray(result.doctors)) {
                    result.doctors.forEach(d => doctor.appendChild(option(d.id, `${d.name}${d.specialty ? ' · ' + d.specialty : ''}`)));
                }
                doctor.disabled = false;
                available = true;
                button.disabled = false;
                message.innerHTML = `<i class="bi bi-exclamation-triangle-fill fs-5 me-2 text-warning"></i><span>Buổi khám này hiện có thể đông khách. Bạn vẫn có thể chọn giờ mong muốn hoặc đổi sang ca khám khác trống hơn.</span>`;
                message.className = 'appointment-availability is-warning d-flex align-items-center';
                await loadSlots(token);
                return;
            }

            result.doctors.forEach(d => doctor.appendChild(option(d.id, `${d.name}${d.specialty ? ' · ' + d.specialty : ''}`)));
            const desiredDoc = current?.requestedDoctorId || (!appliedInitialDoctorPreselect ? preSelectedDoctorId : '');
            if (desiredDoc && result.doctors.some(d => String(d.id) === String(desiredDoc))) {
                doctor.value = String(desiredDoc);
            }
            appliedInitialDoctorPreselect = true;

            doctor.disabled = false;
            available = true; button.disabled = false;
            message.innerHTML = '';
            message.className = 'appointment-availability d-none';
            await loadSlots(token);
        }

        let currentOverlapState = { hasWarning: false, confirmOverlap: false };
        let originalOverlapSlot = null;

        if ($('slotTime')) {
            $('slotTime').addEventListener('change', () => {
                originalOverlapSlot = null;
                updateStickySummary();
                checkOverlapForSelectedSlot(sequence).catch(() => {});
            });
        }

        function collectFriendlySuggestions(res) {
            const seen = new Set();
            const merged = [];
            [res.combinedSuggestions, res.clinicSuggestions, res.doctorSuggestions].forEach(list => {
                if (!Array.isArray(list)) return;
                list.forEach(s => {
                    const start = String(s.startTime || '').slice(0, 5);
                    if (start && !seen.has(start)) {
                        seen.add(start);
                        merged.push(start);
                    }
                });
            });
            return merged;
        }

        async function checkOverlapForSelectedSlot(token) {
            const panel = $('overlapWarningPanel');
            if (!panel) return;
            const slotVal = $('slotTime')?.value?.trim();
            if (!slotVal || !$('branchId')?.value || !$('appointmentDate')?.value || !$('preferredSession')?.value) {
                panel.hidden = true;
                panel.replaceChildren();
                currentOverlapState = { hasWarning: false, confirmOverlap: false };
                return;
            }
            const params = new URLSearchParams({
                branchId: $('branchId').value,
                date: $('appointmentDate').value,
                sessionPeriod: $('preferredSession').value,
                expectedTime: slotVal
            });
            if ($('doctorId')?.value) params.set('doctorId', $('doctorId').value);
            if (!editing && $('serviceId')?.value) params.set('serviceId', $('serviceId').value);
            if (editing) params.set('excludeAppointmentId', id);

            let res;
            try {
                res = await request(`/overlap-check?${params}`);
            } catch (err) {
                panel.hidden = true;
                return;
            }
            if (token !== sequence) return;

            if (!res.validOperatingWindow && res.operatingError) {
                panel.hidden = false;
                panel.innerHTML = `<div class="alert alert-danger mb-0"><i class="bi bi-exclamation-octagon-fill me-2"></i>${escapeHtml(res.operatingError)}</div>`;
                $('submitAppointment').disabled = true;
                currentOverlapState = { hasWarning: false, confirmOverlap: false };
                return;
            }
            $('submitAppointment').disabled = false;

            if (!res.clinicOverlap && !res.doctorOverlap) {
                currentOverlapState = { hasWarning: false, confirmOverlap: false };
                if (originalOverlapSlot && originalOverlapSlot !== slotVal) {
                    panel.hidden = false;
                    panel.innerHTML = `
                        <div class="p-3 rounded-3 border bg-success-subtle d-flex align-items-center justify-content-between flex-wrap gap-2">
                            <span class="small fw-semibold text-success-emphasis">
                                <i class="bi bi-check-circle-fill me-1"></i>Đã chọn khung giờ ${escapeHtml(slotVal)}.
                            </span>
                            <button type="button" id="btnRestoreOriginalSlot" class="btn btn-sm btn-outline-secondary">
                                Quay lại giờ ban đầu (${escapeHtml(originalOverlapSlot)})
                            </button>
                        </div>
                    `;
                    const restoreBtn = $('btnRestoreOriginalSlot');
                    if (restoreBtn) {
                        restoreBtn.addEventListener('click', () => {
                            const back = originalOverlapSlot;
                            originalOverlapSlot = null;
                            if ($('slotTime') && back) {
                                $('slotTime').value = back;
                                updateStickySummary();
                                checkOverlapForSelectedSlot(sequence).catch(() => {});
                            }
                        });
                    }
                } else {
                    panel.hidden = true;
                    panel.replaceChildren();
                }
                return;
            }

            currentOverlapState = { hasWarning: true, confirmOverlap: false };
            const suggestions = collectFriendlySuggestions(res);
            const altSessions = Array.isArray(res.alternativeSessionSuggestions) ? res.alternativeSessionSuggestions : [];
            const isFullSessionBusy = suggestions.length === 0;
            const warningBodyText = isFullSessionBusy
                ? 'Buổi khám này có thể đông. Bạn có thể chọn ca khám khác để tránh chờ đợi hoặc giữ nguyên giờ đã chọn.'
                : 'Thời gian bạn chọn có thể đông khách. Bạn vẫn muốn đặt lịch vào khung giờ này chứ?';

            let chipsHtml = '';
            if (suggestions.length) {
                chipsHtml = suggestions.map((start, idx) => {
                    const hiddenCls = idx >= 3 ? ' d-none js-extra-suggest-chip' : '';
                    return `<button type="button" class="btn btn-outline-primary fw-semibold px-3 py-2 js-overlap-suggest-btn${hiddenCls}" data-slot="${escapeHtml(start)}">${escapeHtml(start)}</button>`;
                }).join('');
            } else if (altSessions.length) {
                chipsHtml = altSessions.map(alt => {
                    const startShort = String(alt.startTime || '').slice(0, 5);
                    const dParts = String(alt.date || '').split('-');
                    const dateFmt = dParts.length === 3 ? `${dParts[2]}/${dParts[1]}` : String(alt.date || '');
                    const chipLabel = `${alt.sessionLabel || alt.session} (${dateFmt}) · ${startShort}`;
                    return `<button type="button" class="btn btn-outline-primary fw-semibold px-3 py-2 js-alt-session-btn" data-date="${escapeHtml(alt.date)}" data-session="${escapeHtml(alt.session)}" data-slot="${escapeHtml(startShort)}">${escapeHtml(chipLabel)}</button>`;
                }).join('');
            } else {
                chipsHtml = '<span class="small text-muted">Hiện chưa có khung giờ trống khác phù hợp trong buổi này.</span>';
            }
            const moreBtnHtml = suggestions.length > 3
                ? `<button type="button" class="btn btn-sm btn-link text-decoration-none px-1 js-show-more-slots">Xem thêm</button>`
                : '';

            panel.innerHTML = `
                <div class="p-3 rounded-3 border mb-3" style="background:#fffbeb;border-color:#fcd34d !important;">
                    <div class="fw-bold text-dark mb-1"><i class="bi bi-exclamation-circle-fill text-warning me-2"></i>Lưu ý về thời gian đặt lịch</div>
                    <p class="small text-dark mb-3">${escapeHtml(warningBodyText)}</p>
                    <div class="d-flex flex-wrap align-items-center gap-2">
                        <button type="button" id="btnKeepOverlapSlot" class="btn btn-sm btn-outline-warning text-dark fw-semibold px-3">
                            Vẫn chọn giờ này
                        </button>
                        <button type="button" id="btnPickOtherSlot" class="btn btn-sm btn-primary fw-semibold px-3">
                            ${isFullSessionBusy && altSessions.length ? 'Đổi ca tốt hơn' : 'Chọn giờ khác'}
                        </button>
                        <span id="keepOverlapStatus" class="small text-success fw-semibold ms-1" hidden>
                            <i class="bi bi-check-circle-fill me-1"></i>Đã xác nhận giữ giờ ${escapeHtml(slotVal)}
                        </span>
                    </div>
                </div>
                <div id="overlapSuggestSection" class="p-3 rounded-3 border bg-light">
                    <div class="fw-bold text-dark mb-1">${isFullSessionBusy && altSessions.length ? 'Gợi ý ca khám ít đông hơn' : 'Gợi ý thời gian hợp lý'}</div>
                    <p class="small text-muted mb-2">${isFullSessionBusy && altSessions.length ? 'Bạn có thể chuyển nhanh sang một trong các ca khám trống dưới đây.' : 'Bạn có thể cân nhắc những giờ sau để hạn chế phải chờ.'}</p>
                    <div class="d-flex flex-wrap align-items-center gap-2 js-suggest-group">
                        ${chipsHtml}
                        ${moreBtnHtml}
                    </div>
                </div>
            `;
            panel.hidden = false;

            const keepBtn = $('btnKeepOverlapSlot');
            const pickBtn = $('btnPickOtherSlot');
            const keepStatus = $('keepOverlapStatus');
            const suggestBox = $('overlapSuggestSection');

            if (keepBtn) {
                keepBtn.addEventListener('click', () => {
                    currentOverlapState.confirmOverlap = true;
                    clearError();
                    keepBtn.classList.remove('btn-outline-warning');
                    keepBtn.classList.add('btn-warning');
                    if (keepStatus) keepStatus.hidden = false;
                });
            }
            if (pickBtn) {
                pickBtn.addEventListener('click', () => {
                    currentOverlapState.confirmOverlap = false;
                    if (keepBtn) {
                        keepBtn.classList.add('btn-outline-warning');
                        keepBtn.classList.remove('btn-warning');
                    }
                    if (keepStatus) keepStatus.hidden = true;
                    if (suggestBox) {
                        suggestBox.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
                        const firstChip = suggestBox.querySelector('.js-overlap-suggest-btn, .js-alt-session-btn');
                        if (firstChip) firstChip.focus();
                    }
                });
            }

            const showMoreBtn = panel.querySelector('.js-show-more-slots');
            if (showMoreBtn) {
                showMoreBtn.addEventListener('click', () => {
                    panel.querySelectorAll('.js-extra-suggest-chip').forEach(el => el.classList.remove('d-none'));
                    showMoreBtn.remove();
                });
            }

            panel.querySelectorAll('.js-overlap-suggest-btn').forEach(btn => {
                btn.addEventListener('click', () => {
                    const targetSlot = btn.dataset.slot;
                    const select = $('slotTime');
                    if (!select || !targetSlot) return;
                    if (!originalOverlapSlot) {
                        originalOverlapSlot = select.value;
                    }
                    if (!Array.from(select.options).some(o => o.value === targetSlot)) {
                        select.appendChild(option(targetSlot, targetSlot));
                    }
                    select.value = targetSlot;
                    clearError();
                    updateStickySummary();
                    checkOverlapForSelectedSlot(sequence).catch(() => {});
                });
            });

            panel.querySelectorAll('.js-alt-session-btn').forEach(btn => {
                btn.addEventListener('click', async () => {
                    const altDate = btn.dataset.date;
                    const altSess = btn.dataset.session;
                    const altSlot = btn.dataset.slot;
                    if (altDate && $('appointmentDate')) $('appointmentDate').value = altDate;
                    if (altSess && $('preferredSession')) $('preferredSession').value = altSess;
                    clearError();
                    await availability().catch(e => error(e.message));
                    const select = $('slotTime');
                    if (select && altSlot) {
                        if (!Array.from(select.options).some(o => o.value === altSlot)) {
                            select.appendChild(option(altSlot, altSlot));
                        }
                        select.value = altSlot;
                        updateStickySummary();
                        await checkOverlapForSelectedSlot(sequence).catch(() => {});
                    }
                });
            });
        }

        async function loadPortalSessions(branchId) {
            const select = $('preferredSession');
            if (!select || !branchId) return;
            const prev = select.value || preSelectedSession;
            try {
                const res = await fetch(`/api/public/booking/sessions?branchId=${encodeURIComponent(branchId)}`);
                const list = await res.json().catch(() => []);
                if (Array.isArray(list) && list.length > 0) {
                    const activeList = list.filter(s => s.active !== false);
                    select.replaceChildren();
                    if (activeList.length === 0) {
                        const emptyOpt = option('', 'Cơ sở tạm ngừng nhận lịch');
                        emptyOpt.disabled = true;
                        select.appendChild(emptyOpt);
                        select.value = '';
                    } else {
                        activeList.forEach(s => {
                            const opt = document.createElement('option');
                            opt.value = s.session;
                            opt.textContent = s.label || s.name;
                            select.appendChild(opt);
                        });
                        if (prev && activeList.some(s => s.session === prev)) {
                            select.value = prev;
                        } else {
                            select.value = activeList[0].session;
                        }
                    }
                }
            } catch (err) {
                console.warn(err);
            }
        }

        $('branchId').addEventListener('change', async () => {
            await loadPortalSessions($('branchId').value);
            updateStickySummary();
            availability().catch(e => error(e.message));
        });
        ['appointmentDate', 'preferredSession'].forEach(field =>
            $(field).addEventListener('change', () => {
                if (field === 'appointmentDate' && $('appointmentDate').value && $('appointmentDate').value < localDate()) {
                    alert('Không thể chọn ngày trong quá khứ. Hệ thống đã tự động chuyển về ngày hôm nay.');
                    $('appointmentDate').value = localDate();
                }
                updateStickySummary();
                availability().catch(e => error(e.message));
            }));
        ['doctorId', 'serviceId'].forEach(field => $(field).addEventListener('change', () => {
            updateStickySummary();
            if (available) loadSlots(sequence).catch(e => error(e.message));
        }));

        if ($('branchId').value) {
            await loadPortalSessions($('branchId').value);
        }

        if (editing) {
            await availability();
        } else if ($('branchId').value && $('appointmentDate').value && $('preferredSession').value) {
            await availability().catch(e => error(e.message));
        }

        let key = sessionStorage.getItem('ft06-booking-key');
        if (!key) {
            if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
                key = crypto.randomUUID();
            } else {
                key = 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, c => {
                    const r = Math.random() * 16 | 0;
                    return (c === 'x' ? r : (r & 0x3 | 0x8)).toString(16);
                });
            }
            sessionStorage.setItem('ft06-booking-key', key);
        }

        form.addEventListener('submit', async event => {
            event.preventDefault(); clearError();
            if (!form.reportValidity() || !available) return;
            if (currentOverlapState.hasWarning && !currentOverlapState.confirmOverlap) {
                error('Thời gian bạn chọn có thể đông khách. Vui lòng bấm "Vẫn chọn giờ này" hoặc chọn một giờ gợi ý bên dưới.');
                return;
            }
            const button = $('submitAppointment'); button.disabled = true;
            try {
                const rawTime = $('slotTime')?.value?.trim();
                const payload = {
                    date: $('appointmentDate').value,
                    session: $('preferredSession').value,
                    expectedTime: rawTime && rawTime.length >= 4 ? rawTime : null,
                    doctorId: $('doctorId').value ? Number($('doctorId').value) : null,
                    confirmOverlap: currentOverlapState.confirmOverlap
                };
                let saved;
                if (editing) {
                    saved = await request(`/${id}/reschedule`, { method: 'PUT', body: JSON.stringify({ ...payload, reason: 'Bệnh nhân đổi lịch trực tuyến' }) });
                } else {
                    saved = await request('', {
                        method: 'POST',
                        body: JSON.stringify({
                            ...payload,
                            profileId: Number($('profileId').value),
                            branchId: Number($('branchId').value),
                            serviceId: $('serviceId').value ? Number($('serviceId').value) : null,
                            symptoms: $('symptoms').value.trim() || null,
                            requestKey: key
                        })
                    });
                    sessionStorage.removeItem('ft06-booking-key');
                }
                location.href = `/portal/appointments/${saved.appointmentToken || saved.id}?saved=${editing ? 'changed' : 'created'}`;
            } catch (e) {
                error(e.message);
                button.disabled = !available;
                if (available && /khung giờ|trùng|khe trống|đã được đặt|bác sĩ/i.test(e.message || '')) {
                    availability().catch(() => {});
                }
            }
        });
    }

    /* =========================================================================
       3. MÀN HÌNH CHI TIẾT LỊCH HẸN (detailPage)
       ========================================================================= */
    async function detailPage() {
        const id = $('appointmentDetail').dataset.appointmentId;
        const detail = await request(`/${id}`), a = detail.appointment;
        $('appointmentCode').textContent = a.code;
        const statusBadge = $('appointmentStatusBadge');
        if (statusBadge) {
            statusBadge.className = `rc-status-pill ${statusClass[a.status] || 'st-muted'}`;
            statusBadge.textContent = statusLabel[a.status] || a.status;
        }

        const saved = new URLSearchParams(location.search).get('saved');
        if (saved) {
            $('successMessage').innerHTML = `<i class="bi bi-check-circle-fill me-2 fs-5 text-success"></i><span>${saved === 'cancelled' ? 'Đã hủy phiếu lịch hẹn thành công.'
                : saved === 'changed' ? 'Đã gửi yêu cầu thay đổi lịch hẹn. Lễ tân sẽ xác nhận lại.'
                    : 'Đã gửi yêu cầu đặt lịch khám thành công. Lễ tân phòng khám sẽ sớm xác nhận.'}</span>`;
            $('successMessage').hidden = false;
        }

        let dynamicSessionLabel = sessionLabel[a.session] || a.session;
        if (a.branchId) {
            try {
                const res = await fetch(`/api/public/booking/sessions?branchId=${encodeURIComponent(a.branchId)}`, {
                    headers: { Accept: 'application/json' }
                });
                if (res.ok) {
                    const wins = await res.json();
                    const matched = Array.isArray(wins) ? wins.find(w => w.session === a.session) : null;
                    if (matched) {
                        if (matched.label && matched.startTime && matched.endTime && !matched.label.includes('(')) {
                            dynamicSessionLabel = `${matched.label} (${matched.startTime.slice(0, 5)} – ${matched.endTime.slice(0, 5)})`;
                        } else if (matched.label) {
                            dynamicSessionLabel = matched.label;
                        }
                    }
                }
            } catch (_) {}
        }

        const facts = $('appointmentFacts');
        const items = [
            ['bi-upc-scan', 'Mã lịch hẹn', a.code + (a.code.startsWith('TK') ? ' (Lịch tái khám)' : '')],
            ['bi-person-vcard', 'Người đi khám', a.patientName],
            ['bi-hospital', 'Cơ sở phòng khám', a.branchName],
            ['bi-calendar-event', 'Ngày hẹn khám', dateLabel(a.date)],
            ['bi-sun', 'Buổi / Ca khám', dynamicSessionLabel],
            ['bi-clock', 'Giờ hẹn dự kiến', a.expectedTime ? a.expectedTime.slice(0, 5) : 'Linh hoạt trong buổi'],
            ['bi-person-badge', 'Bác sĩ phụ trách', a.requestedDoctorName || (a.code.startsWith('TK') ? 'Bác sĩ điều trị' : 'Lễ tân điều phối bác sĩ')],
            ['bi-stars', 'Dịch vụ quan tâm', a.serviceName || 'Khám & tư vấn tổng quát'],
            ['bi-arrow-repeat', 'Số lần đổi lịch', `${a.rescheduleCount} / 3 lần tối đa`],
            ['bi-chat-left-text', 'Triệu chứng / Lời dặn', a.symptoms || 'Chưa ghi chú'],
            ...(a.cancelReason ? [['bi-x-octagon', 'Lý do hủy lịch', a.cancelReason]] : [])
        ];
        facts.replaceChildren();
        items.forEach(([icon, label, value]) => {
            const box = document.createElement('div');
            box.className = 'portal-info-box';
            if (label.includes('Triệu chứng') || label.includes('Lý do hủy')) {
                box.style.gridColumn = '1 / -1';
            }
            box.innerHTML = `
                <span class="info-label"><i class="bi ${icon} text-primary"></i>${escapeHtml(label)}</span>
                <span class="info-val">${escapeHtml(value)}</span>
            `;
            facts.appendChild(box);
        });

        const history = $('appointmentHistory');
        if (history) {
            history.replaceChildren();
            if (!detail.history || !detail.history.length) {
                const empty = document.createElement('li');
                empty.className = 'portal-micro-empty';
                empty.textContent = 'Chưa có lịch sử thay đổi.';
                history.appendChild(empty);
            } else {
                const actionLabels = {
                    CREATE: 'Tạo lịch hẹn',
                    RESCHEDULE: 'Đổi lịch hẹn',
                    CANCEL: 'Hủy lịch hẹn',
                    CHECK_IN: 'Check-in tiếp đón',
                    CONFIRM: 'Xác nhận lịch hẹn',
                    NO_SHOW: 'Vắng mặt',
                    COMPLETE: 'Hoàn tất'
                };
                detail.history.forEach((h, idx) => {
                    const actionKey = String(h.action || '').trim().toUpperCase();
                    const actionText = actionLabels[actionKey] || h.action;
                    const item = document.createElement('li');
                    item.className = 'timeline-entry';
                    item.innerHTML = `
                        <div class="d-flex align-items-center justify-content-between gap-2">
                            <span class="badge bg-info-subtle text-primary border border-info-subtle py-1 px-2 fw-bold">
                                <i class="bi bi-check2-circle me-1"></i>${escapeHtml(actionText)}
                            </span>
                            <span class="text-muted small fw-semibold">${h.createdAt ? escapeHtml(h.createdAt.replace('T', ' ').slice(0, 16)) : `#${idx + 1}`}</span>
                        </div>
                        ${h.reason ? `<div class="small text-secondary mt-1.5 ps-2 border-start border-2 border-info">${escapeHtml(h.reason)}</div>` : ''}
                    `;
                    history.appendChild(item);
                });
            }
        }

        if (a.status === 'PENDING' || a.status === 'CONFIRMED') {
            $('appointmentActions').hidden = false;
            $('changeLink').href = `/portal/appointments/${id}/change`;
        }
        $('cancelButton').addEventListener('click', () => { $('cancelForm').hidden = !$('cancelForm').hidden; });
        $('cancelForm').addEventListener('submit', async event => {
            event.preventDefault(); clearError();
            const reason = $('cancelReason').value;
            const note = $('cancelNote').value.trim();
            if (!reason || reason === 'Khác' && !note) { error('Vui lòng chọn hoặc ghi rõ lý do hủy lịch.'); return; }
            try {
                await request(`/${id}/cancel`, { method: 'POST', body: JSON.stringify({ reason: note ? `${reason}: ${note}` : reason }) });
                location.href = `/portal/appointments/${id}?saved=cancelled`;
            } catch (e) { error(e.message); }
        });
    }

    const task = $('appointmentRows') ? listPage() : $('appointmentForm') ? formPage()
        : $('appointmentDetail') ? detailPage() : Promise.resolve();
    task.catch(e => error(e.message));
})();
