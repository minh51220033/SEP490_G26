(() => {
    const api = '/reception/appointments/api';
    const $ = id => document.getElementById(id);
    const sessionName = {MORNING: 'Buổi sáng', AFTERNOON: 'Buổi chiều', EVENING: 'Buổi tối', ANY: 'Chưa chốt'};
    const statusName = {PENDING: 'Chờ xác nhận', CONFIRMED: 'Đã xác nhận', CHECKED_IN: 'Đã đến',
        COMPLETED: 'Hoàn thành', CANCELLED: 'Đã hủy', NO_SHOW: 'Không đến'};
    const statusStyle = {PENDING: 'bg-warning text-dark', CONFIRMED: 'bg-primary', CHECKED_IN: 'bg-success',
        COMPLETED: 'bg-success', CANCELLED: 'bg-danger', NO_SHOW: 'bg-warning text-dark'};
    const today = () => new Intl.DateTimeFormat('sv-SE', {timeZone: 'Asia/Bangkok'}).format(new Date());
    const fromDate = value => new Date(`${value}T00:00:00Z`);
    const iso = date => date.toISOString().slice(0, 10);
    const addDays = (date, count) => { const next = new Date(date); next.setUTCDate(next.getUTCDate() + count); return next; };
    const dateLabel = value => value ? value.split('-').reverse().join('/') : '—';
    const escapeHtml = value => String(value ?? '').replace(/[&<>"']/g,
        char => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'})[char]);
    const option = (value, label) => { const el = document.createElement('option'); el.value = value; el.textContent = label; return el; };
    const cell = (row, value) => {
        const el = document.createElement('td');
        if (value !== undefined && value !== null && value !== '') {
            el.textContent = value;
        }
        row.appendChild(el);
        return el;
    };

    function resolveAppointmentSession(a) {
        if (!a) return 'MORNING';
        if (a.session && ['MORNING', 'AFTERNOON', 'EVENING'].includes(a.session)) {
            return a.session;
        }
        if (a.expectedTime) {
            const hour = parseInt(String(a.expectedTime).slice(0, 2), 10);
            if (hour < 12) return 'MORNING';
            if (hour < 17 || (hour === 17 && parseInt(String(a.expectedTime).slice(3, 5), 10) < 30)) return 'AFTERNOON';
            return 'EVENING';
        }
        return 'MORNING';
    }

    function formatSnapshot(raw) {
        if (!raw) return null;
        const parts = raw.split('|');
        if (parts.length < 2) return null;
        const date = dateLabel(parts[0]);
        const session = sessionName[parts[1]] || parts[1];
        let doctorText = 'Không chỉ định bác sĩ';
        let statusText = '';
        let timeText = '';
        for (let i = 2; i < parts.length; i++) {
            const p = parts[i];
            if (p.startsWith('doctor=')) {
                const docVal = p.substring(7);
                if (docVal && docVal !== 'null' && docVal !== 'none') {
                    doctorText = 'Bác sĩ chỉ định';
                }
            } else if (p.startsWith('status=')) {
                const statVal = p.substring(7);
                statusText = statusName[statVal] || statVal;
            } else if (p.startsWith('time=')) {
                timeText = p.substring(5) === 'null' ? '' : p.substring(5).slice(0, 5);
            }
        }
        return { date, session, doctorText, statusText, timeText };
    }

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

    async function request(path, config = {}) {
        const headers = {'Content-Type': 'application/json', ...(config.headers || {})};
        const method = (config.method || 'GET').toUpperCase();
        if (method !== 'GET' && method !== 'HEAD' && method !== 'OPTIONS') {
            const csrf = getCsrfToken();
            if (csrf && csrf.token) {
                headers[csrf.header] = csrf.token;
            }
        }
        const response = await fetch(api + path, {
            credentials: 'same-origin',
            headers,
            ...config
        });
        const body = await response.json().catch(() => ({}));
        if (!response.ok) throw new Error(body.message || body.detail || body.error || `Không thể xử lý (${response.status}).`);
        return body;
    }
    function error(message) {
        const el = $('pageError'); if (!el) return;
        el.textContent = message; el.hidden = false; el.scrollIntoView({behavior: 'smooth', block: 'center'});
    }
    function clearError() { if ($('pageError')) $('pageError').hidden = true; }
    function branches(select, options, all = false) {
        select.replaceChildren();
        if (all && options.branches.length > 1) select.appendChild(option('', 'Tất cả chi nhánh'));
        else select.appendChild(option('', 'Chọn chi nhánh'));
        options.branches.forEach(b => select.appendChild(option(b.id, b.name)));
        if (options.branches.length === 1) select.value = String(options.branches[0].id);
    }
    function badge(a, target) {
        const el = document.createElement('span'); el.className = `badge rounded-pill ${statusStyle[a.status] || 'bg-secondary'}`;
        el.style.padding = '6px 12px';
        el.textContent = statusName[a.status] || a.status; target.appendChild(el);
    }
    function detailLink(a, target) {
        const link = document.createElement('a'); link.href = `/reception/appointments/${a.id}`;
        link.className = 'btn btn-sm btn-outline-primary fw-medium';
        link.innerHTML = '<i class="bi bi-eye me-1"></i>Chi tiết'; target.appendChild(link);
    }

    function timeRange(appointment) {
        const start = appointment.expectedTime?.slice(0, 5);
        if (!start) return 'Linh động';
        if (!appointment.durationMinutes) return start;
        const [hours, minutes] = start.split(':').map(Number);
        const end = hours * 60 + minutes + appointment.durationMinutes;
        return `${start} – ${String(Math.floor(end / 60) % 24).padStart(2, '0')}:${String(end % 60).padStart(2, '0')}`;
    }

    function getDayAppointmentsModal() {
        let modalElement = $('calendarDayAppointmentsModal');
        if (modalElement) return modalElement;
        modalElement = document.createElement('div');
        modalElement.id = 'calendarDayAppointmentsModal';
        modalElement.className = 'modal fade';
        modalElement.tabIndex = -1;
        modalElement.setAttribute('aria-labelledby', 'calendarDayAppointmentsTitle');
        modalElement.setAttribute('aria-hidden', 'true');
        modalElement.innerHTML = `
            <div class="modal-dialog modal-dialog-centered modal-dialog-scrollable">
                <div class="modal-content border-0 shadow-lg rounded-4 overflow-hidden">
                    <div class="modal-header cv-modal-header">
                        <div><h6 class="modal-title fw-bold mb-0" id="calendarDayAppointmentsTitle">Lịch hẹn trong ngày</h6>
                            <small class="opacity-75" id="calendarDayAppointmentsSubtitle"></small></div>
                        <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Đóng"></button>
                    </div>
                    <div class="modal-body p-3 bg-light" id="calendarDayAppointmentsList"></div>
                </div>
            </div>`;
        document.body.appendChild(modalElement);
        return modalElement;
    }

    function openDayAppointmentsModal(day, appointments, openDetails) {
        const modalElement = getDayAppointmentsModal();
        const title = $('calendarDayAppointmentsTitle');
        const subtitle = $('calendarDayAppointmentsSubtitle');
        const list = $('calendarDayAppointmentsList');
        title.textContent = 'Lịch hẹn trong ngày';
        subtitle.textContent = `${dateLabel(day)} · ${appointments.length} lịch hẹn`;
        list.replaceChildren();
        const sessNames = { MORNING: 'Ca Sáng', AFTERNOON: 'Ca Chiều', EVENING: 'Ca Tối' };
        appointments
            .slice()
            .sort((left, right) => {
                const sOrder = { MORNING: 1, AFTERNOON: 2, EVENING: 3 };
                const sL = sOrder[resolveAppointmentSession(left)] || 9;
                const sR = sOrder[resolveAppointmentSession(right)] || 9;
                if (sL !== sR) return sL - sR;
                return (left.expectedTime || '99:99').localeCompare(right.expectedTime || '99:99');
            })
            .forEach(appointment => {
                const item = document.createElement('button');
                item.type = 'button';
                item.className = 'calendar-day-appointment btn w-100 text-start mb-2';
                const sessKey = resolveAppointmentSession(appointment);
                const sessLabel = sessNames[sessKey] || 'Ca Sáng';
                item.innerHTML = `<span class="calendar-day-appointment__time"><span class="cal-session-badge ${sessKey.toLowerCase()}">${escapeHtml(sessLabel)}</span></span>
                    <span class="calendar-day-appointment__main"><strong>${escapeHtml(appointment.patientName || appointment.patientCode || 'Khách hàng')}</strong>
                    <small>${escapeHtml(appointment.doctorName || 'Chưa chỉ định bác sĩ')} · ${escapeHtml(appointment.serviceName || 'Chưa chọn dịch vụ')}</small></span>
                    <span class="badge rounded-pill ${statusStyle[appointment.status] || 'bg-secondary'}">${escapeHtml(statusName[appointment.status] || appointment.status)}</span>`;
                item.addEventListener('click', () => {
                    window.bootstrap?.Modal.getOrCreateInstance(modalElement).hide();
                    openDetails(appointment);
                });
                list.appendChild(item);
            });
        window.bootstrap?.Modal.getOrCreateInstance(modalElement).show();
    }

    function openReadOnlyAppointmentDetails(appointment) {
        const detail = document.createElement('div');
        detail.className = 'modal fade';
        detail.tabIndex = -1;
        detail.setAttribute('aria-hidden', 'true');
        detail.innerHTML = `<div class="modal-dialog modal-dialog-centered"><div class="modal-content border-0 shadow-lg rounded-4 overflow-hidden">
            <div class="modal-header cv-modal-header"><h6 class="modal-title fw-bold">Chi tiết lịch hẹn</h6><button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Đóng"></button></div>
            <div class="modal-body p-4"><dl class="row mb-0 g-2"></dl></div></div></div>`;
        const values = [['Khách hàng', appointment.patientName], ['Mã BN', appointment.patientCode], ['Số điện thoại', appointment.patientPhone],
            ['Ngày hẹn', dateLabel(appointment.date)], ['Khung giờ', timeRange(appointment)], ['Bác sĩ', appointment.doctorName],
            ['Dịch vụ', appointment.serviceName], ['Trạng thái', statusName[appointment.status] || appointment.status]];
        const dl = detail.querySelector('dl');
        values.forEach(([label, value]) => {
            const dt = document.createElement('dt'), dd = document.createElement('dd');
            dt.className = 'col-4 text-muted fw-normal'; dd.className = 'col-8'; dt.textContent = label; dd.textContent = value || '—'; dl.append(dt, dd);
        });
        detail.addEventListener('hidden.bs.modal', () => detail.remove(), {once: true});
        document.body.appendChild(detail);
        window.bootstrap?.Modal.getOrCreateInstance(detail).show();
    }

    async function dashboardPage() {
        const options = await request('/options');
        const dateInput = $('filterDate'), branch = $('filterBranch'), doctor = $('filterDoctor');
        const searchInput = $('appointmentSearch');
        const dateDisplay = $('dateDisplayLabel');
        const scopeDropdownLabel = $('currentScopeLabel');
        
        // Initial parameters
        const urlParams = new URLSearchParams(location.search);
        dateInput.value = urlParams.get('date') || today();
        branches(branch, options, true);
        const branchParam = urlParams.get('branchId') ||
            document.getElementById('reception-content-area')?.getAttribute('data-current-branch-id');
        if (branchParam && options.branches.some(b => String(b.id) === String(branchParam))) {
            branch.value = String(branchParam);
        }

        let currentScope = 'ALL'; // ALL | CURRENT | CHECKED_IN | NO_SHOW | CANCELLED
        let currentKpiFilter = null; // null | 'ALL' | 'PENDING' | 'CONFIRMED' | 'CHECKED_IN' | 'COMPLETED' | 'NO_SHOW' | 'CANCELLED'
        let currentAppointments = [];
        let sortDoctorAsc = true;
        let activeAppointmentIdForStatus = null;
        let currentPeriod = 'day'; // 'day' | 'week' | 'month'
        let currentViewMode = 'list'; // 'list' | 'calendar'

        function calculateAge(dobStr) {
            if (!dobStr) return null;
            const parts = dobStr.split('-');
            if (parts.length !== 3) return null;
            const birth = new Date(parseInt(parts[0], 10), parseInt(parts[1], 10) - 1, parseInt(parts[2], 10));
            const now = new Date();
            let age = now.getFullYear() - birth.getFullYear();
            const m = now.getMonth() - birth.getMonth();
            if (m < 0 || (m === 0 && now.getDate() < birth.getDate())) {
                age--;
            }
            return age >= 0 ? age : 0;
        }

        function resolveAppointmentSession(a) {
            if (a.session && ['MORNING', 'AFTERNOON', 'EVENING'].includes(a.session)) {
                return a.session;
            }
            if (a.expectedTime) {
                const hour = parseInt(a.expectedTime.slice(0, 2), 10);
                if (hour < 12) return 'MORNING';
                if (hour < 17 || (hour === 17 && parseInt(a.expectedTime.slice(3, 5), 10) < 30)) return 'AFTERNOON';
                return 'EVENING';
            }
            return 'MORNING';
        }

        function getPeriodBounds(refDateStr, period) {
            const ref = fromDate(refDateStr || today());
            if (period === 'week') {
                const dayOfWeek = (ref.getUTCDay() + 6) % 7;
                const start = addDays(ref, -dayOfWeek);
                const end = addDays(start, 6);
                return { start: iso(start), end: iso(end) };
            }
            if (period === 'month') {
                const start = new Date(Date.UTC(ref.getUTCFullYear(), ref.getUTCMonth(), 1));
                const end = new Date(Date.UTC(ref.getUTCFullYear(), ref.getUTCMonth() + 1, 0));
                return { start: iso(start), end: iso(end) };
            }
            const d = iso(ref);
            return { start: d, end: d };
        }

        // Date Display Formatting (Thứ X dd/MM/yyyy | Tuần dd/MM - dd/MM | Tháng MM/yyyy)
        const dayNames = ['Chủ nhật', 'Thứ 2', 'Thứ 3', 'Thứ 4', 'Thứ 5', 'Thứ 6', 'Thứ 7'];
        function formatDayWithWeekday(isoStr) {
            if (!isoStr) return '—';
            const parts = isoStr.split('-');
            if (parts.length !== 3) return isoStr;
            const d = new Date(parseInt(parts[0], 10), parseInt(parts[1], 10) - 1, parseInt(parts[2], 10));
            return `${dayNames[d.getDay()]}, ${parts[2]}/${parts[1]}/${parts[0]}`;
        }

        function updateDateDisplay() {
            if (!dateInput.value) return;
            const parts = dateInput.value.split('-');
            const d = new Date(parseInt(parts[0], 10), parseInt(parts[1], 10) - 1, parseInt(parts[2], 10));
            const dayName = dayNames[d.getDay()];
            const formatted = `${parts[2]}/${parts[1]}/${parts[0]}`;
            let labelText = `${dayName}, ${formatted}`;
            let periodTitle = `Danh sách lịch hẹn — ${dayName}, ${formatted}`;

            if (currentPeriod === 'week') {
                const bounds = getPeriodBounds(dateInput.value, 'week');
                const sParts = bounds.start.split('-');
                const eParts = bounds.end.split('-');
                labelText = `Tuần ${sParts[2]}/${sParts[1]} – ${eParts[2]}/${eParts[1]}/${eParts[0]}`;
                periodTitle = `Danh sách lịch hẹn — ${labelText}`;
            } else if (currentPeriod === 'month') {
                labelText = `Tháng ${parts[1]}/${parts[0]}`;
                periodTitle = `Danh sách lịch hẹn — ${labelText}`;
            }

            if (dateDisplay) {
                dateDisplay.textContent = labelText;
            }
            if ($('listPeriodTitle')) {
                $('listPeriodTitle').textContent = periodTitle;
            }
        }
        updateDateDisplay();

        const openMainDatePicker = () => {
            try {
                if (dateInput.showPicker) {
                    dateInput.showPicker();
                } else {
                    dateInput.focus();
                }
            } catch (_) {}
        };
        dateDisplay?.addEventListener('click', openMainDatePicker);
        dateInput?.addEventListener('click', openMainDatePicker);

        function setPeriodActive(activeId) {
            ['tabToday', 'tabWeek', 'tabMonth'].forEach(id => {
                const el = $(id);
                if (el) {
                    el.classList.toggle('active', id === activeId);
                }
            });
        }

        function syncPeriodButtons() {
            if (currentPeriod === 'week') {
                setPeriodActive('tabWeek');
            } else if (currentPeriod === 'month') {
                setPeriodActive('tabMonth');
            } else if (dateInput.value === today()) {
                setPeriodActive('tabToday');
            } else {
                setPeriodActive(null);
            }
        }

        // Date navigation buttons (Dịch chuyển thông minh theo Ngày / Tuần / Tháng)
        $('prevDateBtn')?.addEventListener('click', () => {
            const d = fromDate(dateInput.value);
            if (currentPeriod === 'month') {
                d.setUTCDate(1);
                d.setUTCMonth(d.getUTCMonth() - 1);
                dateInput.value = iso(d);
            } else if (currentPeriod === 'week') {
                dateInput.value = iso(addDays(d, -7));
            } else {
                dateInput.value = iso(addDays(d, -1));
            }
            updateDateDisplay();
            syncPeriodButtons();
            load().catch(e => error(e.message));
        });

        $('nextDateBtn')?.addEventListener('click', () => {
            const d = fromDate(dateInput.value);
            if (currentPeriod === 'month') {
                d.setUTCDate(1);
                d.setUTCMonth(d.getUTCMonth() + 1);
                dateInput.value = iso(d);
            } else if (currentPeriod === 'week') {
                dateInput.value = iso(addDays(d, 7));
            } else {
                dateInput.value = iso(addDays(d, 1));
            }
            updateDateDisplay();
            syncPeriodButtons();
            load().catch(e => error(e.message));
        });

        dateInput.addEventListener('change', () => {
            updateDateDisplay();
            syncPeriodButtons();
            load().catch(e => error(e.message));
        });

        // Date View Tabs: Hôm nay / Tuần này / Tháng này (Độc lập với chế độ Danh sách / Ô lịch)
        $('tabToday')?.addEventListener('click', () => {
            currentPeriod = 'day';
            dateInput.value = today();
            if ($('advFilterDateOp')) $('advFilterDateOp').value = 'EXACT';
            updateDateDisplay();
            syncPeriodButtons();
            load().catch(e => error(e.message));
        });

        $('tabWeek')?.addEventListener('click', () => {
            currentPeriod = 'week';
            if ($('advFilterDateOp')) $('advFilterDateOp').value = 'THIS_WEEK';
            updateDateDisplay();
            syncPeriodButtons();
            load().catch(e => error(e.message));
        });

        $('tabMonth')?.addEventListener('click', () => {
            currentPeriod = 'month';
            if ($('advFilterDateOp')) $('advFilterDateOp').value = 'THIS_MONTH';
            updateDateDisplay();
            syncPeriodButtons();
            load().catch(e => error(e.message));
        });

        // Session Quick Filter Buttons on Main Toolbar
        function syncSessionButtons(sessionVal) {
            document.querySelectorAll('#sessionBtnGroup [data-session]').forEach(btn => {
                btn.classList.toggle('active', btn.getAttribute('data-session') === (sessionVal || ''));
            });
        }

        document.querySelectorAll('#sessionBtnGroup [data-session]').forEach(btn => {
            btn.addEventListener('click', () => {
                const sessionVal = btn.getAttribute('data-session') || '';
                syncSessionButtons(sessionVal);
                if ($('advFilterSession')) $('advFilterSession').value = sessionVal;
                applyFiltersAndRender();
            });
        });

        // Scope Dropdown Items
        document.querySelectorAll('[data-scope]').forEach(el => {
            el.addEventListener('click', (e) => {
                e.preventDefault();
                document.querySelectorAll('[data-scope]').forEach(item => item.classList.remove('active'));
                el.classList.add('active');
                currentScope = el.getAttribute('data-scope');
                if (scopeDropdownLabel) scopeDropdownLabel.textContent = el.textContent.trim();
                applyFiltersAndRender();
            });
        });

        // KPI Pills Click -> Filter Table (Đồng bộ 100% với cột Trạng thái)
        const kpiPills = [
            { id: 'kpiTotalPill', filter: 'ALL' },
            { id: 'kpiPendingPill', filter: 'PENDING' },
            { id: 'kpiConfirmedPill', filter: 'CONFIRMED' },
            { id: 'kpiCheckedInPill', filter: 'CHECKED_IN' },
            { id: 'kpiCompletedPill', filter: 'COMPLETED' },
            { id: 'kpiNoShowPill', filter: 'NO_SHOW' },
            { id: 'kpiCancelledPill', filter: 'CANCELLED' }
        ];
        kpiPills.forEach(({ id, filter }) => {
            $(id)?.addEventListener('click', () => {
                if (currentKpiFilter === filter && filter !== 'ALL') {
                    currentKpiFilter = null;
                    document.querySelectorAll('.kpi-pill').forEach(p => p.classList.remove('active'));
                    $('kpiTotalPill')?.classList.add('active');
                    if ($('advFilterStatus')) $('advFilterStatus').value = '';
                } else {
                    currentKpiFilter = filter;
                    document.querySelectorAll('.kpi-pill').forEach(p => p.classList.remove('active'));
                    $(id)?.classList.add('active');
                    if ($('advFilterStatus')) {
                        $('advFilterStatus').value = filter === 'ALL' ? '' : filter;
                    }
                }
                applyFiltersAndRender();
            });
        });

        // Live Search Input with Debounce 350ms + Clear button 'x'
        const btnClearSearch = $('btnClearSearch');
        function updateClearSearchVisibility() {
            if (!btnClearSearch) return;
            if (searchInput && searchInput.value.trim().length > 0) {
                btnClearSearch.classList.remove('d-none');
            } else {
                btnClearSearch.classList.add('d-none');
            }
        }
        let searchTimer;
        searchInput?.addEventListener('input', () => {
            updateClearSearchVisibility();
            clearTimeout(searchTimer);
            searchTimer = setTimeout(() => applyFiltersAndRender(), 350);
        });
        btnClearSearch?.addEventListener('click', () => {
            if (searchInput) {
                searchInput.value = '';
                updateClearSearchVisibility();
                searchInput.focus();
            }
            applyFiltersAndRender();
        });

        // Doctor list (for filter dropdowns — all active doctors of selected branch, independent of date/session cutoff)
        async function loadDoctors() {
            const prevDoc = doctor.value || $('advFilterDoctor')?.value || '';
            doctor.replaceChildren(option('', 'Tất cả bác sĩ'));
            const advDoctor = $('advFilterDoctor');
            if (advDoctor) advDoctor.replaceChildren(option('', '-- Tất cả Bác sĩ --'));
            doctor.disabled = false;
            if (advDoctor) advDoctor.disabled = false;
            try {
                const url = branch.value
                    ? `/doctors?branchId=${encodeURIComponent(branch.value)}`
                    : '/doctors';
                const res = await request(url);
                const list = Array.isArray(res) ? res : (Array.isArray(res?.doctors) ? res.doctors : []);
                list.forEach(d => {
                    doctor.appendChild(option(d.id, d.name));
                    if (advDoctor) advDoctor.appendChild(option(d.id, d.name));
                });
                if (prevDoc && list.some(d => String(d.id) === String(prevDoc))) {
                    doctor.value = prevDoc;
                    if (advDoctor) advDoctor.value = prevDoc;
                }
            } catch (err) {
                console.warn('Không tải được danh sách bác sĩ:', err);
            }
        }

        // Sort BS Button
        $('sortDoctorBtn')?.addEventListener('click', () => {
            sortDoctorAsc = !sortDoctorAsc;
            currentAppointments.sort((a, b) => {
                const docA = a.doctorName || '';
                const docB = b.doctorName || '';
                return sortDoctorAsc ? docA.localeCompare(docB, 'vi') : docB.localeCompare(docA, 'vi');
            });
            applyFiltersAndRender();
        });

        // Print Button
        $('printAppointmentBtn')?.addEventListener('click', () => {
            window.print();
        });

        // Display Mode Switcher (Danh sách vs Ô lịch — hoàn toàn độc lập với Ngày / Tuần / Tháng)
        const radioModeList = $('radioModeList');
        const radioModeCalendar = $('radioModeCalendar');

        function switchView(mode) {
            currentViewMode = mode === 'calendar' ? 'calendar' : 'list';
            if (currentViewMode === 'list') {
                $('listViewContainer').style.display = 'block';
                $('calendarViewContainer').style.display = 'none';
                $('viewListBtn')?.classList.add('active', 'btn-primary');
                $('viewListBtn')?.classList.remove('btn-outline-secondary');
                $('viewCalendarBtn')?.classList.remove('active', 'btn-primary');
                $('viewCalendarBtn')?.classList.add('btn-outline-secondary');
                if (radioModeList) radioModeList.checked = true;
                applyFiltersAndRender();
                return;
            }
            $('listViewContainer').style.display = 'none';
            $('calendarViewContainer').style.display = 'block';
            $('viewCalendarBtn')?.classList.add('active', 'btn-primary');
            $('viewCalendarBtn')?.classList.remove('btn-outline-secondary');
            $('viewListBtn')?.classList.remove('active', 'btn-primary');
            $('viewListBtn')?.classList.add('btn-outline-secondary');
            if (radioModeCalendar) radioModeCalendar.checked = true;
            applyFiltersAndRender();
        }

        $('viewListBtn')?.addEventListener('click', () => switchView('list'));
        $('viewCalendarBtn')?.addEventListener('click', () => switchView('calendar'));
        radioModeList?.addEventListener('change', () => switchView('list'));
        radioModeCalendar?.addEventListener('change', () => switchView('calendar'));

        // =========================================================
        // ACCORDION ADVANCED FILTER PANEL
        // =========================================================
        const btnToggleAdv = $('btnToggleAdvancedFilter');
        const advPanel = $('advancedFilterPanel');
        const advChevron = $('advFilterChevron');
        btnToggleAdv?.addEventListener('click', () => {
            if (!advPanel) return;
            const isHidden = advPanel.style.display === 'none' || getComputedStyle(advPanel).display === 'none';
            if (isHidden) {
                advPanel.style.display = 'block';
                advChevron?.classList.add('rotate-180');
                btnToggleAdv.classList.add('active');
            } else {
                advPanel.style.display = 'none';
                advChevron?.classList.remove('rotate-180');
                btnToggleAdv.classList.remove('active');
            }
        });

        // Populate service dropdown in advanced filter
        const advFilterService = $('advFilterService');
        if (advFilterService && options.services) {
            advFilterService.replaceChildren(option('', '-- Tất cả Nhóm dịch vụ --'));
            options.services.forEach(s => {
                advFilterService.appendChild(option(s.id, s.name));
            });
        }

        // Advanced filter change events
        $('advFilterDoctor')?.addEventListener('change', (e) => {
            doctor.value = e.target.value;
            applyFiltersAndRender();
        });

        doctor.addEventListener('change', () => {
            if ($('advFilterDoctor')) $('advFilterDoctor').value = doctor.value;
            applyFiltersAndRender();
        });

        $('advFilterStatus')?.addEventListener('change', (e) => {
            const val = e.target.value;
            currentKpiFilter = val || 'ALL';
            document.querySelectorAll('.kpi-pill').forEach(p => p.classList.remove('active'));
            const pillMap = {
                ALL: 'kpiTotalPill',
                PENDING: 'kpiPendingPill',
                CONFIRMED: 'kpiConfirmedPill',
                CHECKED_IN: 'kpiCheckedInPill',
                COMPLETED: 'kpiCompletedPill',
                NO_SHOW: 'kpiNoShowPill',
                CANCELLED: 'kpiCancelledPill'
            };
            const targetPillId = pillMap[val || 'ALL'] || 'kpiTotalPill';
            $(targetPillId)?.classList.add('active');
            applyFiltersAndRender();
        });

        $('advFilterSession')?.addEventListener('change', (e) => {
            syncSessionButtons(e.target.value);
            applyFiltersAndRender();
        });
        $('advFilterPriorityGroup')?.addEventListener('change', () => applyFiltersAndRender());

        $('advFilterDateOp')?.addEventListener('change', async (e) => {
            const val = e.target.value;
            if (val === 'TODAY') {
                currentPeriod = 'day';
                dateInput.value = today();
            } else if (val === 'TOMORROW') {
                currentPeriod = 'day';
                dateInput.value = iso(addDays(fromDate(today()), 1));
            } else if (val === 'THIS_WEEK') {
                currentPeriod = 'week';
            } else if (val === 'THIS_MONTH') {
                currentPeriod = 'month';
            } else if (val === 'EXACT') {
                currentPeriod = 'day';
            }
            updateDateDisplay();
            syncPeriodButtons();
            if (val === 'ALL') {
                await loadRangeForOperator('ALL');
            } else {
                await load();
            }
        });

        async function loadRangeForOperator(op) {
            clearError();
            const ref = fromDate(dateInput.value || today());
            let start, end;
            if (op === 'THIS_WEEK') {
                const bounds = getPeriodBounds(dateInput.value, 'week');
                start = bounds.start;
                end = bounds.end;
            } else if (op === 'THIS_MONTH') {
                const bounds = getPeriodBounds(dateInput.value, 'month');
                start = bounds.start;
                end = bounds.end;
            } else if (op === 'ALL') {
                start = iso(addDays(ref, -60));
                end = iso(addDays(ref, 60));
            } else {
                await load();
                return;
            }

            const params = new URLSearchParams({ start, end });
            if (branch.value) params.set('branchId', branch.value);

            try {
                const res = await request(`/calendar?${params}`);
                currentAppointments = Array.isArray(res) ? res : (Array.isArray(res?.appointments) ? res.appointments : []);
            } catch (e) {
                currentAppointments = [];
            }
            updateKpisFromList(currentAppointments);
            applyFiltersAndRender();
        }

        function updateKpisFromList(list) {
            const arr = Array.isArray(list) ? list : [];
            const totalCount = arr.length;
            const pendingCount = arr.filter(a => a.status === 'PENDING').length;
            const confirmedCount = arr.filter(a => a.status === 'CONFIRMED').length;
            const checkedInCount = arr.filter(a => a.status === 'CHECKED_IN').length;
            const completedCount = arr.filter(a => a.status === 'COMPLETED').length;
            const noShowCount = arr.filter(a => a.status === 'NO_SHOW').length;
            const cancelledCount = arr.filter(a => a.status === 'CANCELLED').length;

            if ($('kpiTotal')) $('kpiTotal').textContent = totalCount;
            if ($('kpiPending')) $('kpiPending').textContent = pendingCount;
            if ($('kpiConfirmed')) $('kpiConfirmed').textContent = confirmedCount;
            if ($('kpiCheckedIn')) $('kpiCheckedIn').textContent = checkedInCount;
            if ($('kpiCompleted')) $('kpiCompleted').textContent = completedCount;
            if ($('kpiNoShow')) $('kpiNoShow').textContent = noShowCount;
            if ($('kpiCancelled')) $('kpiCancelled').textContent = cancelledCount;

            // Kiểm tra & hiển thị Banner cảnh báo + Chuông thông báo cho Lễ tân
            checkDoctorLeaveCancelledAlert(list);
        }

        function checkDoctorLeaveCancelledAlert(list) {
            const leaveCancelled = (list || []).filter(a =>
                a.status === 'CANCELLED' && (
                    (a.cancelReason && a.cancelReason.toLowerCase().includes('nghỉ phép')) ||
                    (a.reason && a.reason.toLowerCase().includes('nghỉ phép'))
                )
            );
            const banner = $('doctorLeaveAlertBanner');
            const countEl = $('leaveAlertCount');

            if (leaveCancelled.length > 0) {
                if (banner) {
                    banner.classList.remove('d-none');
                    banner.classList.add('d-flex');
                }
                if (countEl) countEl.textContent = leaveCancelled.length;
            } else {
                if (banner) {
                    banner.classList.remove('d-flex');
                    banner.classList.add('d-none');
                }
            }
        }

        $('btnCloseLeaveAlert')?.addEventListener('click', () => {
            $('doctorLeaveAlertBanner')?.classList.add('d-none');
            $('doctorLeaveAlertBanner')?.classList.remove('d-flex');
        });

        $('btnFilterLeaveCancelled')?.addEventListener('click', () => {
            currentKpiFilter = 'CANCELLED';
            if ($('advFilterStatus')) $('advFilterStatus').value = 'CANCELLED';
            applyFiltersAndRender();
            document.querySelector('#appointmentListTable')?.scrollIntoView({ behavior: 'smooth' });
        });

        // Active Filter Tags management
        function updateActiveFilterTags(activeTags) {
            const listEl = $('activeFilterTagsList');
            const barEl = $('activeFilterTagsBar');
            const countBadge = $('advFilterCount');
            if (!listEl) return;

            listEl.replaceChildren();
            if (activeTags.length === 0) {
                if (barEl) barEl.style.display = 'none';
                if (countBadge) {
                    countBadge.textContent = '0';
                    countBadge.classList.add('d-none');
                }
                return;
            }

            if (barEl) barEl.style.display = 'flex';
            if (countBadge) {
                countBadge.textContent = activeTags.length;
                countBadge.classList.remove('d-none');
            }

            activeTags.forEach(tag => {
                const span = document.createElement('span');
                span.className = 'filter-tag-pill';
                span.innerHTML = `
                    <span>${escapeHtml(tag.label)}: <strong>${escapeHtml(tag.value)}</strong></span>
                    <button type="button" class="btn-remove-tag" title="Xóa điều kiện này">&times;</button>
                `;
                span.querySelector('.btn-remove-tag').addEventListener('click', () => {
                    tag.onRemove();
                    applyFiltersAndRender();
                });
                listEl.appendChild(span);
            });
        }

        function resetAllFilters() {
            currentPeriod = 'day';
            dateInput.value = today();
            if ($('advFilterDateOp')) $('advFilterDateOp').value = 'EXACT';
            if ($('advFilterSession')) $('advFilterSession').value = '';
            syncSessionButtons('');
            if ($('advFilterDoctor')) $('advFilterDoctor').value = '';
            if ($('advFilterStatus')) $('advFilterStatus').value = '';
            if ($('advFilterPriorityGroup')) $('advFilterPriorityGroup').value = '';
            if (doctor) doctor.value = '';
            if (searchInput) searchInput.value = '';
            updateClearSearchVisibility();
            currentKpiFilter = null;
            document.querySelectorAll('.kpi-pill').forEach(p => p.classList.remove('active'));
            $('kpiTotalPill')?.classList.add('active');
            updateDateDisplay();
            syncPeriodButtons();
            load().catch(e => error(e.message));
        }

        $('btnResetAdvFilter')?.addEventListener('click', resetAllFilters);
        $('btnClearAllAdvFilters')?.addEventListener('click', resetAllFilters);

        // Load data according to currentPeriod ('day' | 'week' | 'month')
        async function load() {
            clearError();
            updateDateDisplay();
            if (currentPeriod === 'week') {
                await loadRangeForOperator('THIS_WEEK');
                return;
            }
            if (currentPeriod === 'month') {
                await loadRangeForOperator('THIS_MONTH');
                return;
            }

            const params = new URLSearchParams({ date: dateInput.value });
            if (branch.value) params.set('branchId', branch.value);

            const data = await request(`/dashboard?${params}`);
            currentAppointments = data.appointments || [];
            updateKpisFromList(currentAppointments);
            applyFiltersAndRender();
        }

        // Apply search, scope, KPI, session, doctor filter and render active view (List or Calendar)
        function applyFiltersAndRender() {
            let list = Array.isArray(currentAppointments) ? [...currentAppointments] : [];
            const activeTags = [];

            // 1. Doctor filter
            const selectedDoctor = doctor.value || $('advFilterDoctor')?.value;
            if (selectedDoctor) {
                list = list.filter(a => String(a.doctorId) === selectedDoctor);
                const docOption = doctor.querySelector(`option[value="${selectedDoctor}"]`);
                activeTags.push({
                    label: 'Bác sĩ',
                    value: docOption ? docOption.textContent.replace(/^BS\.\s*/, '') : 'Đã chọn',
                    onRemove: () => {
                        doctor.value = '';
                        if ($('advFilterDoctor')) $('advFilterDoctor').value = '';
                    }
                });
            }

            // 2. Text Search (Live Search with 350ms debounce)
            const term = searchInput.value.trim().toLocaleLowerCase('vi');
            if (term) {
                list = list.filter((a, idx) => {
                    const stt = String(idx + 1).padStart(2, '0');
                    return [stt, a.code, a.patientCode, a.patientName, a.patientPhone, a.serviceName, a.symptoms, a.doctorName]
                        .some(v => String(v || '').toLocaleLowerCase('vi').includes(term));
                });
                activeTags.push({
                    label: 'Từ khóa',
                    value: term,
                    onRemove: () => {
                        searchInput.value = '';
                        updateClearSearchVisibility();
                    }
                });
            }

            // 3. Status filter (Synchronized with KPI pills and Advanced Filter)
            const advStatus = $('advFilterStatus')?.value;
            const effectiveStatus = advStatus || (currentKpiFilter && currentKpiFilter !== 'ALL' ? currentKpiFilter : null);
            if (effectiveStatus) {
                list = list.filter(a => a.status === effectiveStatus);
                activeTags.push({
                    label: 'Trạng thái',
                    value: statusName[effectiveStatus] || effectiveStatus,
                    onRemove: () => {
                        currentKpiFilter = null;
                        if ($('advFilterStatus')) $('advFilterStatus').value = '';
                        document.querySelectorAll('.kpi-pill').forEach(p => p.classList.remove('active'));
                        $('kpiTotalPill')?.classList.add('active');
                    }
                });
            }

            // 4. Session Filter (MORNING, AFTERNOON, EVENING)
            const advSession = $('advFilterSession')?.value;
            if (advSession) {
                list = list.filter(a => resolveAppointmentSession(a) === advSession);
                const sessLabels = { MORNING: 'Ca Sáng', AFTERNOON: 'Ca Chiều', EVENING: 'Ca Tối' };
                activeTags.push({
                    label: 'Ca khám',
                    value: sessLabels[advSession] || advSession,
                    onRemove: () => {
                        if ($('advFilterSession')) $('advFilterSession').value = '';
                        syncSessionButtons('');
                    }
                });
            }

            // 5. Service Filter
            const advService = $('advFilterService')?.value;
            if (advService) {
                list = list.filter(a => String(a.serviceId) === advService);
                const svcOption = $('advFilterService')?.querySelector(`option[value="${advService}"]`);
                activeTags.push({
                    label: 'Dịch vụ',
                    value: svcOption ? svcOption.textContent : advService,
                    onRemove: () => {
                        if ($('advFilterService')) $('advFilterService').value = '';
                    }
                });
            }

            // 6. Bộ lọc Đối tượng ưu tiên hàng chờ
            const advPriority = $('advFilterPriorityGroup')?.value;
            if (advPriority) {
                list = list.filter(a => {
                    const age = calculateAge(a.patientDob);
                    const noteStr = `${a.internalNote || ''} ${a.notes || ''} ${a.note || ''} ${a.symptoms || ''}`.toLowerCase();
                    const isElderly = (age !== null && age >= 65) || /cao tuổi|65\+|người già/.test(noteStr);
                    const isChild = (age !== null && age <= 6) || /trẻ nhỏ|trẻ em/.test(noteStr);
                    const isPregnant = /mang thai|có thai|bà bầu|thai phụ/.test(noteStr);
                    const isDisabled = /khuyết tật|tàn tật|đi lại khó khăn/.test(noteStr);
                    const isEmergency = /cấp cứu|đau cấp|khẩn cấp/.test(noteStr);

                    if (advPriority === 'ALL_PRIORITY') return isElderly || isChild || isPregnant || isDisabled || isEmergency || noteStr.includes('ưu tiên');
                    if (advPriority === 'ELDERLY') return isElderly;
                    if (advPriority === 'CHILD') return isChild;
                    if (advPriority === 'PREGNANT') return isPregnant;
                    if (advPriority === 'DISABLED') return isDisabled;
                    if (advPriority === 'EMERGENCY') return isEmergency;
                    return true;
                });
                const labels = {
                    ALL_PRIORITY: 'Tất cả đối tượng ưu tiên',
                    ELDERLY: 'Người cao tuổi (≥ 65 tuổi)',
                    CHILD: 'Trẻ nhỏ (≤ 6 tuổi)',
                    PREGNANT: 'Phụ nữ có thai',
                    DISABLED: 'Người khuyết tật',
                    EMERGENCY: 'Cấp cứu / Đau cấp'
                };
                activeTags.push({
                    label: 'Ưu tiên',
                    value: labels[advPriority] || advPriority,
                    onRemove: () => {
                        if ($('advFilterPriorityGroup')) $('advFilterPriorityGroup').value = '';
                    }
                });
            }

            // 7. Sort by Date -> Session -> Expected Time
            const sessionOrder = { MORNING: 1, AFTERNOON: 2, EVENING: 3 };
            list.sort((a, b) => {
                const dateCmp = String(a.date || '').localeCompare(String(b.date || ''));
                if (dateCmp !== 0) return dateCmp;
                const sA = sessionOrder[resolveAppointmentSession(a)] || 9;
                const sB = sessionOrder[resolveAppointmentSession(b)] || 9;
                if (sA !== sB) return sA - sB;
                return String(a.expectedTime || '99:99').localeCompare(String(b.expectedTime || '99:99'));
            });

            updateActiveFilterTags(activeTags);
            renderTableRows(list);
            if (currentViewMode === 'calendar') {
                renderCalendarView(list);
            }
        }

        // Pagination state for Appointments table
        let aptCurrentPage = 1;
        let aptPageSize = 10;
        let lastRenderedAppointments = [];

        $('aptPageSizeSelect')?.addEventListener('change', (e) => {
            aptPageSize = Number(e.target.value) || 10;
            aptCurrentPage = 1;
            renderTableRows(lastRenderedAppointments, true);
        });

        function renderAptPagination(total) {
            const bar = $('aptPaginationBar');
            const totalEl = $('aptTotalCountText');
            const fromEl = $('aptPageRangeFrom');
            const toEl = $('aptPageRangeTo');
            const navEl = $('aptPaginationNav');
            if (!bar || !navEl) return;

            if (total === 0) {
                bar.style.display = 'none';
                return;
            }
            bar.style.display = 'flex';
            const totalPages = Math.max(1, Math.ceil(total / aptPageSize));
            if (aptCurrentPage > totalPages) aptCurrentPage = totalPages;
            const from = (aptCurrentPage - 1) * aptPageSize + 1;
            const to = Math.min(aptCurrentPage * aptPageSize, total);

            if (totalEl) totalEl.textContent = String(total);
            if (fromEl) fromEl.textContent = String(from);
            if (toEl) toEl.textContent = String(to);

            navEl.innerHTML = `
                <button type="button" class="cv-nav-btn" ${aptCurrentPage <= 1 ? 'disabled' : ''} data-p="1" title="Trang đầu"><i class="bi bi-chevron-bar-left"></i></button>
                <button type="button" class="cv-nav-btn" ${aptCurrentPage <= 1 ? 'disabled' : ''} data-p="${aptCurrentPage - 1}" title="Trang trước"><i class="bi bi-chevron-left"></i></button>
                <button type="button" class="cv-nav-btn" ${aptCurrentPage >= totalPages ? 'disabled' : ''} data-p="${aptCurrentPage + 1}" title="Trang sau"><i class="bi bi-chevron-right"></i></button>
                <button type="button" class="cv-nav-btn" ${aptCurrentPage >= totalPages ? 'disabled' : ''} data-p="${totalPages}" title="Trang cuối"><i class="bi bi-chevron-bar-right"></i></button>
            `;
            navEl.querySelectorAll('button[data-p]').forEach(btn => {
                btn.addEventListener('click', () => {
                    const p = Number(btn.dataset.p);
                    if (p >= 1 && p <= totalPages && p !== aptCurrentPage) {
                        aptCurrentPage = p;
                        renderTableRows(lastRenderedAppointments, true);
                    }
                });
            });
        }

        // Render Table Rows (Compact 6-column Enterprise Table — No Horizontal Scroll)
        function renderTableRows(appointments, preservePage = false) {
            const rows = $('appointmentRows');
            rows.replaceChildren();
            lastRenderedAppointments = Array.isArray(appointments) ? appointments : [];
            if (!preservePage) aptCurrentPage = 1;

            if ($('listSummaryCount')) {
                $('listSummaryCount').textContent = `${lastRenderedAppointments.length} lịch hẹn`;
            }

            if (!lastRenderedAppointments.length) {
                renderAptPagination(0);
                const tr = document.createElement('tr');
                tr.innerHTML = `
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
                            <p>Chưa có lịch hẹn nào trong khoảng thời gian hoặc bộ lọc đang chọn.</p>
                        </div>
                    </td>
                `;
                rows.appendChild(tr);
                return;
            }

            renderAptPagination(lastRenderedAppointments.length);
            const startIdx = (aptCurrentPage - 1) * aptPageSize;
            const pageSlice = lastRenderedAppointments.slice(startIdx, startIdx + aptPageSize);

            const showDateGroupHeaders = currentPeriod !== 'day' || new Set(pageSlice.map(a => a.date)).size > 1;
            let lastDate = null;

            const buildActionButtonsHtml = (a, isMutable) => {
                if (!isMutable) {
                    return `
                        <div class="rc-row-actions">
                            <button type="button" class="rc-action-btn btn-details" data-appointment-id="${a.id}" title="Xem chi tiết lịch hẹn">
                                <i class="bi bi-eye text-primary"></i><span>Chi tiết</span>
                            </button>
                        </div>
                    `;
                }
                return `
                    <div class="rc-row-actions">
                        <button type="button" class="rc-action-btn is-tonal btn-details" data-appointment-id="${a.id}" title="Xem chi tiết lịch hẹn">
                            <i class="bi bi-eye"></i><span>Chi tiết</span>
                        </button>
                        <div class="dropdown">
                            <button type="button" class="rc-action-btn is-icon-only" data-bs-toggle="dropdown" aria-expanded="false" title="Thao tác khác">
                                <i class="bi bi-three-dots"></i>
                            </button>
                            <ul class="dropdown-menu dropdown-menu-end shadow-sm border rounded-3 py-1" style="min-width: 150px;">
                                <li>
                                    <button type="button" class="dropdown-item small fw-semibold d-flex align-items-center gap-2 btn-edit" data-appointment-id="${a.id}">
                                        <i class="bi bi-pencil text-primary"></i><span>Sửa / Đổi lịch</span>
                                    </button>
                                </li>
                                <li><hr class="dropdown-divider my-1"></li>
                                <li>
                                    <button type="button" class="dropdown-item small fw-semibold text-danger d-flex align-items-center gap-2 btn-delete">
                                        <i class="bi bi-trash"></i><span>Hủy lịch hẹn</span>
                                    </button>
                                </li>
                            </ul>
                        </div>
                    </div>
                `;
            };

            const bindActionHandlers = (container, a) => {
                container.querySelector('.btn-details')?.addEventListener('click', () => openQuickStatusModal(a));
                container.querySelector('.btn-edit')?.addEventListener('click', () => openEditAppointmentModal(a));
                container.querySelector('.btn-delete')?.addEventListener('click', async () => {
                    const res = window.ReceptionUI
                        ? await window.ReceptionUI.confirm({
                            title: 'Hủy lịch hẹn',
                            message: `Bạn có chắc chắn muốn hủy lịch hẹn của khách hàng "${a.patientName}"?`,
                            variant: 'danger',
                            confirmText: 'Hủy lịch hẹn',
                            withReason: true,
                            defaultReason: 'Lễ tân hủy lịch hẹn trên danh sách'
                        })
                        : { confirmed: confirm(`Bạn có chắc chắn muốn hủy lịch hẹn của khách hàng "${a.patientName}"?`), reason: 'Lễ tân hủy lịch hẹn trên danh sách' };
                    if (res && res.confirmed) {
                        try {
                            await request(`/${a.id}/quick-status`, {
                                method: 'POST',
                                body: JSON.stringify({ status: 'CANCELLED', note: res.reason || 'Lễ tân hủy lịch hẹn trên danh sách' })
                            });
                            await load();
                        } catch (err) {
                            error(err.message);
                        }
                    }
                });
            };

            pageSlice.forEach((a) => {
                if (showDateGroupHeaders && a.date !== lastDate) {
                    lastDate = a.date;
                    const dayCount = lastRenderedAppointments.filter(item => item.date === lastDate).length;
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
                tr.dataset.status = a.status || '';
                tr.dataset.doctor = a.doctorId || '';
                tr.dataset.doctorName = a.doctorName || '';
                tr.dataset.search = [a.code, a.patientCode, a.patientName, a.patientPhone, a.serviceName, a.symptoms, a.doctorName].filter(Boolean).join(' ');

                // 1. Giờ hẹn (Ca + Giờ + Ngày)
                const tdTime = document.createElement('td');
                tdTime.setAttribute('data-col', 'sessionTime');
                const sessKey = resolveAppointmentSession(a);
                const sessLabel = sessKey === 'MORNING' ? 'Sáng' : (sessKey === 'EVENING' ? 'Tối' : 'Chiều');
                const timeStr = a.expectedTime ? a.expectedTime.slice(0, 5) : 'Linh động';
                const parts = (a.date || '').split('-');
                const dateFormatted = parts.length === 3 ? `${parts[2]}/${parts[1]}` : a.date;
                tdTime.innerHTML = `
                    <div class="d-flex align-items-center gap-2">
                        <span class="fw-bold text-dark font-monospace" style="font-size: 13.5px;">${escapeHtml(timeStr)}</span>
                        <span class="badge bg-light text-secondary border fw-semibold" style="font-size: 12px;">${sessLabel}</span>
                    </div>
                    <div class="text-muted" style="font-size: 12px; margin-top: 2px;">${escapeHtml(dateFormatted)}</div>
                `;
                tr.appendChild(tdTime);

                // 2. Khách hàng (Gộp Tên + Mã KH + SĐT)
                const tdPatient = document.createElement('td');
                tdPatient.setAttribute('data-col', 'patientName');
                const patientRef = a.patientToken || a.profileId;
                const rawPhone = a.patientPhone ? String(a.patientPhone).trim() : '';
                const cleanPhone = rawPhone.replace(/[^\d+]/g, '');
                const nameHtml = a.profileId
                    ? `<a href="/reception/patients/${patientRef}" class="rc-patient-name" title="${escapeHtml(a.patientName || '')}">${escapeHtml(a.patientName || 'Khách hàng')}</a>`
                    : `<span class="rc-patient-name" title="${escapeHtml(a.patientName || '')}">${escapeHtml(a.patientName || 'Khách hàng')}</span>`;
                const codeHtml = a.profileId
                    ? `<a href="/reception/patients/${patientRef}" class="dv-code-pill">${escapeHtml(a.patientCode || `BN#${a.profileId}`)}</a>`
                    : `<span class="dv-code-pill">${escapeHtml(a.patientCode || 'Khách mới')}</span>`;
                const phoneHtml = /^\+?0?\d{9,11}$/.test(cleanPhone)
                    ? `<a href="tel:${cleanPhone}" class="text-decoration-none text-secondary fw-medium"><i class="bi bi-telephone me-1"></i>${escapeHtml(rawPhone)}</a>`
                    : (rawPhone ? `<span>${escapeHtml(rawPhone)}</span>` : '');
                tdPatient.innerHTML = `
                    <div class="rc-patient-cell">
                        ${nameHtml}
                        <div class="rc-patient-meta">${codeHtml}${phoneHtml ? `<span>·</span>${phoneHtml}` : ''}</div>
                    </div>
                `;
                tr.appendChild(tdPatient);

                // 3. Nội dung / Dịch vụ & Ghi chú nội bộ
                const tdService = document.createElement('td');
                tdService.setAttribute('data-col', 'symptoms');
                const serviceTitle = escapeHtml(a.serviceName || a.symptoms || 'Khám tổng quát');
                const noteContent = a.internalNote || a.note || a.notes || '';
                let noteHtml = '';
                if (noteContent && noteContent.trim()) {
                    noteHtml = `<div class="text-muted mt-1 d-flex align-items-center gap-1" style="font-size: 12px;">
                        <i class="bi bi-journal-text text-primary flex-shrink-0"></i>
                        <span class="text-truncate" style="max-width: 260px;" title="${escapeHtml(noteContent)}">${escapeHtml(noteContent)}</span>
                    </div>`;
                }
                tdService.innerHTML = `<div class="fw-medium text-dark">${serviceTitle}</div>${noteHtml}`;
                tr.appendChild(tdService);

                // 4. Bác sĩ phụ trách
                const tdDoctor = document.createElement('td');
                tdDoctor.setAttribute('data-col', 'doctor');
                if (a.doctorName) {
                    tdDoctor.className = 'text-dark fw-medium';
                    tdDoctor.textContent = a.doctorName.startsWith('BS') ? a.doctorName : `BS. ${a.doctorName}`;
                } else {
                    tdDoctor.className = 'text-muted fst-italic';
                    tdDoctor.textContent = 'Tự động phân bổ';
                }
                tr.appendChild(tdDoctor);

                // 5. Trạng thái (Hệ màu thống nhất rc-status-pill)
                const tdStatus = document.createElement('td');
                tdStatus.setAttribute('data-col', 'status');
                tdStatus.className = 'text-center';
                const statusMeta = getStatusMeta(a.status);
                const statusBadge = document.createElement('span');
                statusBadge.className = `rc-status-pill ${statusMeta.rcClass}`;
                statusBadge.textContent = statusMeta.label;
                tdStatus.appendChild(statusBadge);
                tr.appendChild(tdStatus);

                // 6. Thao tác (1 nút ngữ cảnh + overflow "⋯", ẩn nút disabled)
                const tdAction = document.createElement('td');
                tdAction.setAttribute('data-col', 'actions');
                tdAction.className = 'text-end';
                const isMutable = a.status === 'PENDING' || a.status === 'CONFIRMED';
                tdAction.innerHTML = buildActionButtonsHtml(a, isMutable);
                bindActionHandlers(tdAction, a);
                tr.appendChild(tdAction);

                rows.appendChild(tr);
            });

            if (window.refreshApptColCustomizer) {
                window.refreshApptColCustomizer();
            }
        }

        // Status metadata mapping (Khớp 100% hệ màu thống nhất 4 màn)
        function getStatusMeta(status) {
            switch (status) {
                case 'CONFIRMED':
                    return { label: 'Đã xác nhận', cssClass: 'status-confirmed', rcClass: 'st-confirmed' };
                case 'CHECKED_IN':
                    return { label: 'Đã đến', cssClass: 'status-checkedin', rcClass: 'st-active' };
                case 'COMPLETED':
                    return { label: 'Hoàn thành', cssClass: 'status-completed', rcClass: 'st-done' };
                case 'NO_SHOW':
                    return { label: 'Không đến', cssClass: 'status-noshow', rcClass: 'st-muted' };
                case 'CANCELLED':
                    return { label: 'Đã hủy', cssClass: 'status-cancelled', rcClass: 'st-muted' };
                case 'PENDING':
                default:
                    return { label: 'Chờ xác nhận', cssClass: 'status-pending', rcClass: 'st-pending' };
            }
        }

        // =========================================================
        // MODAL 1: CHI TIẾT LỊCH HẸN (READ-ONLY SHEET KHỚP FORM THÊM)
        // =========================================================
        const statusModalEl = $('statusQuickChangeModal');
        const statusModal = statusModalEl ? new bootstrap.Modal(statusModalEl) : null;

        async function openQuickStatusModal(appointment) {
            if (!statusModal) return;
            activeAppointmentIdForStatus = appointment.id;
            const detailBranchId = appointment.branchId || branch.value || options?.branches?.[0]?.id;
            if (detailBranchId) {
                await loadModalSessionWindows(detailBranchId);
            }

            // Header info
            if ($('modalDetailCode')) {
                $('modalDetailCode').textContent = appointment.code || ('LH' + appointment.id);
            }
            const badgeEl = $('modalStatusBadge');
            if (badgeEl) {
                badgeEl.className = `badge rounded-pill ${statusStyle[appointment.status] || 'bg-secondary'}`;
                badgeEl.textContent = statusName[appointment.status] || appointment.status;
            }

            const age = calculateAge(appointment.patientDob);

            // Left Column: Customer Information (Thiết kế đồng nhất tuyệt đối với Modal Thêm lịch hẹn)
            const patientCodeVal = appointment.patientCode || (appointment.profileId ? `BN#${appointment.profileId}` : 'Khách mới');
            if ($('detailPatientCode')) {
                $('detailPatientCode').value = patientCodeVal;
                $('detailPatientCode').textContent = patientCodeVal;
            }
            const patientNameVal = appointment.patientName || 'Khách hàng';
            if ($('modalStatusPatientName')) {
                $('modalStatusPatientName').value = patientNameVal;
                $('modalStatusPatientName').textContent = patientNameVal;
            }
            if ($('detailPatientDobAge')) {
                const dobStr = appointment.patientDob ? dateLabel(appointment.patientDob) : '—';
                const dobAgeVal = age !== null ? `${dobStr} (${age} tuổi)` : dobStr;
                $('detailPatientDobAge').value = dobAgeVal;
                $('detailPatientDobAge').textContent = dobAgeVal;
            }
            if ($('detailPatientGender')) {
                const genderVal = appointment.patientGender || '—';
                $('detailPatientGender').value = genderVal;
                $('detailPatientGender').textContent = genderVal;
            }
            const phone = appointment.patientPhone ? String(appointment.patientPhone).trim() : '';
            if ($('detailPatientPhoneInput')) {
                $('detailPatientPhoneInput').value = phone || '—';
            }
            if ($('detailPatientPhone')) {
                $('detailPatientPhone').href = phone ? `tel:${phone}` : '#';
                $('detailPatientPhone').textContent = phone || '';
            }
            if ($('detailPatientAddress')) {
                const addrVal = appointment.branchName || 'Khám tại phòng khám';
                $('detailPatientAddress').value = addrVal;
                $('detailPatientAddress').textContent = addrVal;
            }
            if ($('detailCustomerSource')) {
                const sourceMap = {
                    RECEPTIONIST: 'Lễ tân đặt hẹn',
                    ONLINE: 'Đặt lịch trực tuyến',
                    PATIENT: 'Đặt lịch trực tuyến'
                };
                const srcVal = sourceMap[appointment.source] || appointment.source || 'Vãng lai (Trực tiếp)';
                $('detailCustomerSource').value = srcVal;
                $('detailCustomerSource').textContent = srcVal;
            }

            // Guardian block if age < 18
            const guardianContainer = $('detailGuardianContainer');
            if (guardianContainer) {
                if (age !== null && age < 18) {
                    guardianContainer.style.display = 'block';
                    if ($('detailGuardianText')) {
                        $('detailGuardianText').textContent = 'Bệnh nhân dưới 18 tuổi — Có người giám hộ đi cùng.';
                    }
                } else {
                    guardianContainer.style.display = 'none';
                }
            }

            // Right Column: Appointment Information (Khớp cấu trúc và giao diện Form Thêm lịch hẹn)
            if ($('detailAppointmentBranch')) {
                const branchVal = appointment.branchName || 'Cơ sở phòng khám';
                $('detailAppointmentBranch').value = branchVal;
                $('detailAppointmentBranch').textContent = branchVal;
            }
            if ($('detailAppointmentDate')) {
                const dateVal = formatDayWithWeekday(appointment.date);
                $('detailAppointmentDate').value = dateVal;
                $('detailAppointmentDate').textContent = dateVal;
            }

            // Highlight Ca khám tương ứng (Ca Sáng, Ca Chiều, Ca Tối)
            const sessKey = resolveAppointmentSession(appointment);
            $('detailSessMorning')?.classList.toggle('active', sessKey === 'MORNING');
            $('detailSessAfternoon')?.classList.toggle('active', sessKey === 'AFTERNOON');
            $('detailSessEvening')?.classList.toggle('active', sessKey === 'EVENING');

            if ($('modalStatusDoctorName')) {
                const docVal = appointment.doctorName
                    ? (appointment.doctorName.startsWith('BS') ? appointment.doctorName : `BS. ${appointment.doctorName}`)
                    : 'Tự động phân bổ (Thác nước)';
                $('modalStatusDoctorName').value = docVal;
                $('modalStatusDoctorName').textContent = docVal;
            }

            const start = appointment.expectedTime?.slice(0, 5);
            const timeStr = start ? `${start} (trong ca)` : 'Linh động trong ca';
            if ($('detailAppointmentTime')) {
                $('detailAppointmentTime').value = timeStr;
                $('detailAppointmentTime').textContent = timeStr;
            }

            if ($('detailAppointmentService')) {
                const servVal = appointment.serviceName || 'Khám tổng quát';
                $('detailAppointmentService').value = servVal;
                $('detailAppointmentService').textContent = servVal;
            }
            const rawNotes = appointment.symptoms || '';
            const noteMatch = rawNotes.match(/(?:\s*-\s*)?\[Ghi chú: ([\s\S]*?)\]$/);
            const content = rawNotes.replace(/(?:\s*-\s*)?\[Ghi chú: [\s\S]*?\]$/, '').trim();
            if ($('modalStatusContent')) {
                const contentVal = content || 'Khám nha khoa';
                $('modalStatusContent').value = contentVal;
                $('modalStatusContent').textContent = contentVal;
            }
            if ($('detailInternalNote')) {
                const noteVal = noteMatch?.[1] || appointment.cancelReason || 'Không có ghi chú thêm';
                $('detailInternalNote').value = noteVal;
                $('detailInternalNote').textContent = noteVal;
            }

            // Nút mở sửa lịch hẹn từ modal chi tiết
            const btnDetailOpenEdit = $('btnDetailOpenEdit');
            if (btnDetailOpenEdit) {
                const isMutable = appointment.status === 'PENDING' || appointment.status === 'CONFIRMED';
                btnDetailOpenEdit.style.display = isMutable ? 'inline-flex' : 'none';
                btnDetailOpenEdit.onclick = () => {
                    statusModal.hide();
                    openEditAppointmentModal(appointment);
                };
            }

            // Chuẩn bị Drawer Lịch sử thay đổi (không làm thay đổi layout 2 cột của modal chính)
            const histDrawerCode = $('detailHistoryDrawerCode');
            const histBadge = $('detailHistoryCountBadge');
            const histLoading = $('detailHistoryLoading');
            const histEmpty = $('detailHistoryEmpty');
            const histTimeline = $('detailHistoryTimeline');
            if (histDrawerCode) histDrawerCode.textContent = `#${appointment.code || appointment.id}`;
            if (histBadge) { histBadge.textContent = '0'; histBadge.classList.add('d-none'); }
            if (histTimeline) { histTimeline.replaceChildren(); histTimeline.classList.add('d-none'); }
            if (histEmpty) histEmpty.classList.add('d-none');
            if (histLoading) histLoading.classList.remove('d-none');

            statusModal.show();

            request(`/${appointment.id}`).then(detail => {
                if (activeAppointmentIdForStatus !== appointment.id) return;
                if (histLoading) histLoading.classList.add('d-none');
                const history = Array.isArray(detail?.history) ? detail.history : [];
                if (histBadge) {
                    histBadge.textContent = String(history.length);
                    histBadge.classList.toggle('d-none', history.length === 0);
                }
                if (!history.length) {
                    histEmpty?.classList.remove('d-none');
                    return;
                }
                const actionMeta = {
                    CREATED: { label: 'Tạo lịch hẹn', cls: 'is-success', badge: 'bg-success-subtle text-success border-success-subtle' },
                    CONFIRMED: { label: 'Xác nhận lịch', cls: 'is-success', badge: 'bg-primary-subtle text-primary border-primary-subtle' },
                    RESCHEDULED: { label: 'Đổi ngày / giờ', cls: 'is-warning', badge: 'bg-warning-subtle text-dark border-warning-subtle' },
                    UPDATED: { label: 'Cập nhật thông tin', cls: 'is-warning', badge: 'bg-info-subtle text-primary border-info-subtle' },
                    CHECKED_IN: { label: 'Tiếp đón Check-in', cls: 'is-success', badge: 'bg-success-subtle text-success border-success-subtle' },
                    REVERTED: { label: 'Hoàn tác tiếp đón', cls: 'is-warning', badge: 'bg-warning-subtle text-dark border-warning-subtle' },
                    CANCELLED: { label: 'Hủy lịch hẹn', cls: 'is-danger', badge: 'bg-danger-subtle text-danger border-danger-subtle' },
                    NO_SHOW: { label: 'Không đến', cls: 'is-danger', badge: 'bg-secondary-subtle text-secondary border-secondary-subtle' }
                };
                if (histTimeline) {
                    histTimeline.innerHTML = history.map(h => {
                        const meta = actionMeta[h.action] || { label: h.action || 'Thay đổi', cls: '', badge: 'bg-light text-dark border' };
                        const timeTxt = h.createdAt ? String(h.createdAt).replace('T', ' ').slice(0, 16) : '—';
                        const diffTxt = (h.oldValue || h.newValue)
                            ? `<div class="mt-1 d-flex flex-wrap align-items-center gap-1 text-secondary">
                                ${h.oldValue ? `<span class="text-decoration-line-through opacity-75">${escapeHtml(h.oldValue)}</span>` : ''}
                                ${(h.oldValue && h.newValue) ? '<i class="bi bi-arrow-right small text-primary"></i>' : ''}
                                ${h.newValue ? `<span class="fw-semibold text-dark">${escapeHtml(h.newValue)}</span>` : ''}
                               </div>`
                            : '';
                        return `<li class="rc-history-item ${meta.cls}">
                            <div class="d-flex align-items-center justify-content-between gap-2">
                                <span class="badge border ${meta.badge} fw-semibold">${escapeHtml(meta.label)}</span>
                                <span class="text-muted font-monospace" style="font-size: 11px;">${escapeHtml(timeTxt)}</span>
                            </div>
                            ${diffTxt}
                            ${h.reason ? `<div class="text-secondary mt-1"><i class="bi bi-chat-left-text me-1 opacity-75"></i>${escapeHtml(h.reason)}</div>` : ''}
                        </li>`;
                    }).join('');
                    histTimeline.classList.remove('d-none');
                }
            }).catch(() => {
                if (histLoading) histLoading.classList.add('d-none');
                histEmpty?.classList.remove('d-none');
            });
        }

        // =========================================================
        // MODAL 2: THÊM LỊCH HẸN (ĐẶT THEO CA SÁNG / CHIỀU / TỐI + GIỜ LINH ĐỘNG)
        // =========================================================
        const createModalEl = $('createAppointmentModal');
        const createModal = createModalEl ? new bootstrap.Modal(createModalEl) : null;

        let dynamicSessionWindows = {};
        const defaultSessionMeta = {
            MORNING: { label: 'Ca Sáng', lower: 'ca sáng', start: '08:00', end: '12:00' },
            AFTERNOON: { label: 'Ca Chiều', lower: 'ca chiều', start: '13:30', end: '17:30' },
            EVENING: { label: 'Ca Tối', lower: 'ca tối', start: '17:30', end: '20:30' }
        };

        function parseTimeToHHMM(raw, fallback) {
            if (!raw) return fallback;
            if (Array.isArray(raw) && raw.length >= 2) {
                return `${String(raw[0]).padStart(2, '0')}:${String(raw[1]).padStart(2, '0')}`;
            }
            const str = String(raw).trim();
            return str.length >= 5 ? str.slice(0, 5) : fallback;
        }

        function getSessionRangeMinutes(sessionKey) {
            const def = defaultSessionMeta[sessionKey] || defaultSessionMeta.MORNING;
            const win = dynamicSessionWindows[sessionKey];
            const startStr = parseTimeToHHMM(win?.startTime || win?.start, def.start);
            const endStr = parseTimeToHHMM(win?.endTime || win?.end, def.end);
            const [sH, sM] = startStr.split(':').map(n => parseInt(n, 10));
            const [eH, eM] = endStr.split(':').map(n => parseInt(n, 10));
            const startMin = sH * 60 + (Number.isNaN(sM) ? 0 : sM);
            const endMin = eH * 60 + (Number.isNaN(eM) ? 0 : eM);
            const maxStartMin = Math.max(startMin, endMin - 30);
            return { startStr, endStr, startMin, endMin, maxStartMin };
        }

        function syncSessionMinutes(hourSelect, minuteSelect, sessionKey) {
            if (!hourSelect || !minuteSelect) return;
            const selectedHour = hourSelect.value;
            if (!selectedHour) {
                minuteSelect.disabled = true;
                return;
            }
            minuteSelect.disabled = false;
            const hourNum = parseInt(selectedHour, 10);
            const { startMin, maxStartMin } = getSessionRangeMinutes(sessionKey);
            let firstAllowed = null;
            [...minuteSelect.options].forEach(opt => {
                const m = parseInt(opt.value, 10);
                const total = hourNum * 60 + m;
                const allowed = total >= startMin && total <= maxStartMin;
                opt.disabled = !allowed;
                opt.hidden = !allowed;
                if (allowed && firstAllowed === null) firstAllowed = opt.value;
            });
            const curTotal = hourNum * 60 + parseInt(minuteSelect.value || '0', 10);
            if ((curTotal < startMin || curTotal > maxStartMin) && firstAllowed !== null) {
                minuteSelect.value = firstAllowed;
            }
        }

        function populateSessionHours(hourSelect, minuteSelect, sessionKey) {
            if (!hourSelect) return;
            const prevHour = hourSelect.value;
            hourSelect.replaceChildren();
            const def = defaultSessionMeta[sessionKey] || defaultSessionMeta.MORNING;
            hourSelect.appendChild(option('', `Linh động cả ${def.lower}`));
            const { startMin, maxStartMin } = getSessionRangeMinutes(sessionKey);
            const minH = Math.floor(startMin / 60);
            const maxH = Math.floor(maxStartMin / 60);
            const validHours = [];
            for (let h = minH; h <= maxH; h++) {
                const hStr = String(h).padStart(2, '0');
                hourSelect.appendChild(option(hStr, `${hStr} giờ`));
                validHours.push(hStr);
            }
            if (prevHour && validHours.includes(prevHour)) {
                hourSelect.value = prevHour;
            } else {
                hourSelect.value = '';
            }
            syncSessionMinutes(hourSelect, minuteSelect, sessionKey);
        }

        async function loadModalSessionWindows(branchId) {
            if (!branchId) return;
            try {
                const list = await request(`/sessions?branchId=${encodeURIComponent(branchId)}`);
                if (Array.isArray(list) && list.length > 0) {
                    dynamicSessionWindows = {};
                    const idSuffixMap = { MORNING: 'Morning', AFTERNOON: 'Afternoon', EVENING: 'Evening' };
                    list.forEach(w => {
                        dynamicSessionWindows[w.session] = w;
                        const suffix = idSuffixMap[w.session];
                        if (!suffix) return;
                        const isActive = w.active !== false;
                        const def = defaultSessionMeta[w.session] || { label: w.session };
                        const rangeText = w.startTime && w.endTime
                            ? `${w.startTime.slice(0, 5)} – ${w.endTime.slice(0, 5)}`
                            : `${def.start} – ${def.end}`;
                        const statusText = isActive ? rangeText : 'Đã tắt nhận lịch';

                        // 1. Modal Thêm mới
                        const modalBtn = document.querySelector(`#modalSessionGroup [data-modal-session="${w.session}"]`);
                        if (modalBtn) {
                            modalBtn.disabled = !isActive;
                            modalBtn.classList.toggle('opacity-50', !isActive);
                        }
                        if ($(`subTime${suffix}`)) $(`subTime${suffix}`).textContent = statusText;

                        // 2. Modal Sửa lịch hẹn
                        const editBtn = document.querySelector(`#editSessionGroup [data-edit-session="${w.session}"]`);
                        if (editBtn) {
                            editBtn.disabled = !isActive;
                            editBtn.classList.toggle('opacity-50', !isActive);
                        }
                        if ($(`editSub${suffix}`)) $(`editSub${suffix}`).textContent = statusText;

                        // 3. Modal Chi tiết
                        const detailCard = $(`detailSess${suffix}`);
                        if (detailCard) {
                            detailCard.classList.toggle('opacity-50', !isActive);
                        }
                        if ($(`detailSub${suffix}`)) $(`detailSub${suffix}`).textContent = statusText;

                        // 4. Filter nâng cao & Legend thanh danh sách
                        const advOpt = $(`advOpt${suffix}`);
                        if (advOpt) {
                            advOpt.textContent = isActive
                                ? `${def.label} (${rangeText.replace('–', '-')})`
                                : `${def.label} (Tạm tắt)`;
                        }
                        const legendEl = $(`legend${suffix}`);
                        if (legendEl) {
                            legendEl.textContent = isActive
                                ? `${def.label}: ${rangeText}`
                                : `${def.label}: Tạm tắt`;
                        }
                    });
                }
            } catch (e) {
                console.warn('Could not load modal session windows:', e);
            }
        }

        function isSessionOpenForDate(sessionKey, dateVal) {
            const win = dynamicSessionWindows[sessionKey];
            if (win && win.active === false) return false;
            if (dateVal === today()) {
                const now = new Date();
                const nowHHMM = `${String(now.getHours()).padStart(2, '0')}:${String(now.getMinutes()).padStart(2, '0')}`;
                const endRaw = (win?.endTime || defaultSessionMeta[sessionKey]?.end || '20:30').slice(0, 5);
                if (nowHHMM >= endRaw) return false;
            }
            return true;
        }

        function pickBestSessionForDate(dateVal, requestedSession) {
            const candidates = ['MORNING', 'AFTERNOON', 'EVENING'];
            if (requestedSession && candidates.includes(requestedSession) && isSessionOpenForDate(requestedSession, dateVal)) {
                return requestedSession;
            }
            const firstOpen = candidates.find(s => isSessionOpenForDate(s, dateVal));
            if (firstOpen) return firstOpen;
            if (requestedSession && candidates.includes(requestedSession)) return requestedSession;
            return 'MORNING';
        }

        function setModalSession(sessionKey) {
            const dateVal = $('modalAppointmentDate')?.value || today();
            const validSession = pickBestSessionForDate(dateVal, sessionKey);
            if ($('modalSession')) {
                $('modalSession').value = validSession;
            }
            document.querySelectorAll('#modalSessionGroup [data-modal-session]').forEach(btn => {
                btn.classList.toggle('active', btn.getAttribute('data-modal-session') === validSession);
            });
            populateSessionHours($('modalHour'), $('modalMinute'), validSession);
            updateCreateModalSubtitle();
        }

        $('modalHour')?.addEventListener('change', () => {
            syncSessionMinutes($('modalHour'), $('modalMinute'), $('modalSession')?.value || 'MORNING');
        });

        function updateCreateModalSubtitle() {
            const dateVal = $('modalAppointmentDate')?.value || dateInput.value || today();
            const sessVal = $('modalSession')?.value || 'MORNING';
            const sessNames = { MORNING: 'Ca Sáng', AFTERNOON: 'Ca Chiều', EVENING: 'Ca Tối' };
            if ($('createModalSubtitle')) {
                $('createModalSubtitle').textContent = `Ngày ${dateLabel(dateVal)} · ${sessNames[sessVal] || 'Ca Sáng'}`;
            }
        }

        document.querySelectorAll('#modalSessionGroup [data-modal-session]').forEach(btn => {
            btn.addEventListener('click', () => {
                if (btn.disabled) return;
                const sess = btn.getAttribute('data-modal-session') || 'MORNING';
                setModalSession(sess);
                loadModalDoctors();
                validateModalServiceTimeWindow();
            });
        });

        // Tự động nhận diện đối tượng ưu tiên dựa trên Ngày sinh (DOB)
        function updatePriorityFromDob(dobString) {
            const prioritySelect = $('modalPriorityType');
            if (!dobString || !prioritySelect) return;
            const birthDate = new Date(dobString);
            const now = new Date();
            let age = now.getFullYear() - birthDate.getFullYear();
            const m = now.getMonth() - birthDate.getMonth();
            if (m < 0 || (m === 0 && now.getDate() < birthDate.getDate())) {
                age--;
            }
            if (age >= 65) {
                prioritySelect.value = 'ELDERLY';
                syncPriorityNote('Người cao tuổi (' + age + ' tuổi)');
            } else if (age <= 6 && age >= 0) {
                prioritySelect.value = 'CHILD';
                syncPriorityNote('Trẻ nhỏ (' + age + ' tuổi)');
            } else {
                if (prioritySelect.value === 'ELDERLY' || prioritySelect.value === 'CHILD') {
                    prioritySelect.value = '';
                }
            }
        }

        function syncPriorityNote(label) {
            const noteInput = $('modalInternalNote');
            if (!noteInput) return;
            let current = noteInput.value.trim();
            // Xóa tag ưu tiên cũ nếu có
            current = current.replace(/\[ƯU TIÊN:.*?\]\s*/gi, '').trim();
            if (label) {
                noteInput.value = `[ƯU TIÊN: ${label}] ${current}`.trim();
            } else {
                noteInput.value = current;
            }
        }

        $('modalPriorityType')?.addEventListener('change', (e) => {
            const val = e.target.value;
            if (val === 'PREGNANT') syncPriorityNote('Phụ nữ có thai');
            else if (val === 'DISABLED') syncPriorityNote('Người khuyết tật');
            else if (val === 'EMERGENCY') syncPriorityNote('Cấp cứu / Đau cấp tính');
            else if (val === 'OTHER') syncPriorityNote('Ưu tiên đặc biệt');
            else if (!val) syncPriorityNote('');
        });

        // Minor guardian toggle & Priority auto-detect based on DOB
        $('modalPatientDob')?.addEventListener('change', (e) => {
            const val = e.target.value;
            const guardianContainer = $('modalGuardianContainer');
            if (!val) return;
            updatePriorityFromDob(val);
            if (!guardianContainer) return;
            const birthDate = new Date(val);
            const now = new Date();
            let age = now.getFullYear() - birthDate.getFullYear();
            const m = now.getMonth() - birthDate.getMonth();
            if (m < 0 || (m === 0 && now.getDate() < birthDate.getDate())) {
                age--;
            }
            if (age < 18) {
                guardianContainer.style.display = 'block';
            } else {
                guardianContainer.style.display = 'none';
            }
        });

        // Load doctors for Modal
        function loadModalBranches() {
            const modalBranch = $('modalBranchId');
            if (!modalBranch) return;
            branches(modalBranch, options);
            const selectedBranch = branch.value || (options.branches.length === 1 ? String(options.branches[0].id) : '');
            if (selectedBranch && [...modalBranch.options].some(item => item.value === selectedBranch)) {
                modalBranch.value = selectedBranch;
            } else if (!modalBranch.value && modalBranch.options.length > 1) {
                modalBranch.selectedIndex = 1;
            }
        }

        async function loadModalDoctors(preferredDoctorId = null) {
            const modalBranch = $('modalBranchId');
            const appointmentDate = $('modalAppointmentDate');
            const select = $('modalDoctorId');
            const help = $('modalDoctorHelp');
            const submitBtn = $('saveAppointmentBtn');
            if (!help) return;
            const prevSelected = preferredDoctorId != null
                ? String(preferredDoctorId)
                : (select?.value || (doctor?.value ? String(doctor.value) : ''));
            help.textContent = 'Đang kiểm tra ca khám và bác sĩ trực...';
            const branchId = modalBranch?.value;
            const date = appointmentDate?.value;
            const session = $('modalSession')?.value || 'MORNING';
            if (!branchId || !date) {
                if (select) select.replaceChildren(option('', 'Tự động điều phối (bất kỳ bác sĩ trực)'));
                help.textContent = 'Chọn chi nhánh và ngày hẹn để kiểm tra ca tiếp nhận.';
                return;
            }
            try {
                const res = await request(`/availability?branchId=${encodeURIComponent(branchId)}&date=${encodeURIComponent(date)}&sessionPeriod=${encodeURIComponent(session)}`);
                const list = Array.isArray(res?.doctors) ? res.doctors : [];
                if (select) {
                    select.replaceChildren(option('', 'Tự động điều phối (bất kỳ bác sĩ trực)'));
                    list.forEach(d => select.appendChild(option(d.id, d.name)));
                    if (prevSelected && [...select.options].some(o => o.value === prevSelected)) {
                        select.value = prevSelected;
                    }
                }
                if (!res || !res.available) {
                    help.innerHTML = `<span class="text-danger fw-semibold"><i class="bi bi-exclamation-triangle-fill me-1"></i>${escapeHtml(res?.reason || 'Ca khám không khả dụng hoặc đã hết giờ làm việc.')}</span>`;
                    validateModalServiceTimeWindow();
                    return;
                }
                validateModalServiceTimeWindow();
                const sessNames = { MORNING: 'Ca Sáng', AFTERNOON: 'Ca Chiều', EVENING: 'Ca Tối' };
                help.innerHTML = list.length
                    ? `<span class="text-success fw-semibold"><i class="bi bi-check-circle-fill me-1"></i>Có ${list.length} bác sĩ trực (${sessNames[session] || 'Ca Sáng'}) ngày ${dateLabel(date)}. Còn ${res.remainingBranch} lượt tiếp nhận.</span>`
                    : `<span class="text-warning fw-semibold">Chưa có bác sĩ phân ca trực ngày ${dateLabel(date)}.</span>`;
            } catch (err) {
                if (select) select.replaceChildren(option('', 'Tự động điều phối (bất kỳ bác sĩ trực)'));
                help.innerHTML = `<span class="text-danger fw-semibold">${escapeHtml(err?.message || 'Chưa có bác sĩ phân ca trực hoặc ca khám không khả dụng.')}</span>`;
                validateModalServiceTimeWindow();
            }
        }

        function validateModalServiceTimeWindow() {
            const warnEl = $('modalTimeOverflowWarning');
            const saveBtn = $('saveAppointmentBtn');
            const hour = $('modalHour')?.value;
            const minute = $('modalMinute')?.value || '00';
            if (!hour) {
                if (warnEl) { warnEl.textContent = ''; warnEl.classList.add('d-none'); }
                if (saveBtn) saveBtn.disabled = false;
                return true;
            }
            const sess = $('modalSession')?.value || 'MORNING';
            const def = defaultSessionMeta[sess] || { label: 'Ca khám', end: '17:30' };
            const win = dynamicSessionWindows[sess];
            const { endStr, endMin } = getSessionRangeMinutes(sess);
            const sessLabel = win?.sessionName || def.label || 'ca';
            const startMin = Number(hour) * 60 + Number(minute);
            const svcId = $('modalServiceId')?.value ? Number($('modalServiceId').value) : null;
            const svc = svcId && Array.isArray(options?.services)
                ? options.services.find(s => Number(s.id) === svcId)
                : null;
            const dur = svc?.durationMinutes || 30;
            if (startMin + dur > endMin) {
                const finishMin = startMin + dur;
                const finH = String(Math.floor(finishMin / 60)).padStart(2, '0');
                const finM = String(finishMin % 60).padStart(2, '0');
                const svcLabel = svc ? `Dịch vụ "${svc.name}"` : 'Lịch khám';
                if (warnEl) {
                    warnEl.innerHTML = `<i class="bi bi-exclamation-triangle-fill me-1"></i>${escapeHtml(svcLabel)} cần ${dur} phút (dự kiến kết thúc ${finH}:${finM}), vượt quá giờ kết thúc ${escapeHtml(sessLabel)} (${endStr}). Vui lòng chọn giờ sớm hơn.`;
                    warnEl.classList.remove('d-none');
                }
                if (saveBtn) saveBtn.disabled = true;
                return false;
            }
            if (warnEl) { warnEl.textContent = ''; warnEl.classList.add('d-none'); }
            if (saveBtn) saveBtn.disabled = false;
            return true;
        }

        $('modalHour')?.addEventListener('change', validateModalServiceTimeWindow);
        $('modalMinute')?.addEventListener('change', validateModalServiceTimeWindow);
        $('modalServiceId')?.addEventListener('change', validateModalServiceTimeWindow);

        function renderSelectedPatientInfoCard(p) {
            const card = $('selectedPatientInfoCard');
            if (!card) return;
            if (!p) {
                card.style.display = 'none';
                return;
            }
            const age = p.dob ? calculateAge(p.dob) : null;
            const dobStr = p.dob ? `${dateLabel(p.dob)}${age !== null ? ` (${age} tuổi)` : ''}` : 'Chưa cập nhật';
            const genderMap = { MALE: 'Nam', FEMALE: 'Nữ', OTHER: 'Khác' };
            const genderStr = p.gender ? (genderMap[String(p.gender).toUpperCase()] || p.gender) : 'Chưa cập nhật';
            if ($('selectedPatientDob')) $('selectedPatientDob').textContent = dobStr;
            if ($('selectedPatientGender')) $('selectedPatientGender').textContent = genderStr;
            if ($('selectedPatientPhone')) $('selectedPatientPhone').textContent = p.phone || 'Chưa có SĐT';
            if ($('selectedPatientAddress')) $('selectedPatientAddress').textContent = p.address || 'Chưa cập nhật địa chỉ';
            const allergyBanner = $('selectedPatientAllergyBanner');
            const allergyText = $('selectedPatientAllergyText');
            if (allergyBanner && allergyText) {
                if (p.allergyDetails && String(p.allergyDetails).trim()) {
                    allergyText.textContent = `Cảnh báo dị ứng: ${p.allergyDetails}`;
                    allergyBanner.classList.remove('d-none');
                } else {
                    allergyText.textContent = '';
                    allergyBanner.classList.add('d-none');
                }
            }
            card.style.display = 'block';
        }

        // Load services for Modal
        function loadModalServices() {
            const select = $('modalServiceId');
            if (!select) return;
            select.replaceChildren(option('', '-- Chọn dịch vụ --'));
            options.services.forEach(s => {
                const durSuffix = s.durationMinutes ? ` (${s.durationMinutes} phút)` : '';
                select.appendChild(option(s.id, `${s.name}${durSuffix}`));
            });
        }

        let patientListVisible = true;
        async function loadModalPatients(queryText = '') {
            const resultsBox = $('modalPatientResults');
            const countBtnLabel = $('modalPatientListCount');
            if (!resultsBox) return;
            const query = (queryText || '').trim();
            let patientBranchId = $('modalBranchId')?.value || $('filterBranch')?.value || '';
            if (!patientBranchId && options?.branches?.length) {
                patientBranchId = String(options.branches[0].id);
                if ($('modalBranchId')) $('modalBranchId').value = patientBranchId;
            }
            const url = patientBranchId
                ? `/patients?branchId=${encodeURIComponent(patientBranchId)}&query=${encodeURIComponent(query)}`
                : `/patients?query=${encodeURIComponent(query)}`;
            try {
                const patients = await request(url);
                resultsBox.replaceChildren();
                const list = Array.isArray(patients) ? patients : [];
                if (countBtnLabel) {
                    countBtnLabel.textContent = patientListVisible ? `Ẩn danh sách (${list.length})` : `Xem danh sách (${list.length})`;
                }
                if (!list.length) {
                    resultsBox.innerHTML = '<div class="p-3 text-center text-muted small">Không tìm thấy khách hàng phù hợp. Bạn có thể nhập thông tin khách mới bên dưới.</div>';
                } else {
                    list.forEach(p => {
                        const item = document.createElement('div');
                        item.className = 'patient-autocomplete-item d-flex align-items-center justify-content-between gap-2';
                        const dobText = p.dob ? ` · NS: ${dateLabel(p.dob)}` : '';
                        const crossBadge = p.crossBranch
                            ? '<span class="badge bg-info-subtle text-info-emphasis border border-info-subtle ms-1">Liên cơ sở</span>'
                            : '';
                        item.innerHTML = `
                            <div class="min-w-0">
                                <div class="text-truncate">
                                    <strong>${escapeHtml(p.name)}</strong>
                                    <span class="badge bg-light text-secondary border font-monospace ms-1">${escapeHtml(p.code)}</span>${crossBadge}
                                </div>
                                <div class="small text-muted">${escapeHtml(p.phone || 'Chưa có SĐT')}${escapeHtml(dobText)}</div>
                            </div>
                            <span class="badge bg-primary-subtle text-primary border border-primary-subtle flex-shrink-0">Chọn</span>
                        `;
                        item.addEventListener('click', () => {
                            $('modalProfileId').value = p.id;
                            $('modalPatientCode').value = p.code || '';
                            $('modalPatientName').value = p.name;
                            $('modalPatientPhone').value = p.phone || '';
                            $('selectedPatientName').textContent = p.name;
                            $('selectedPatientCode').textContent = `(${p.code})`;
                            $('selectedPatientChip').style.display = 'flex';
                            renderSelectedPatientInfoCard(p);
                            if ($('newPatientFieldsContainer')) $('newPatientFieldsContainer').style.display = 'none';
                            patientListVisible = false;
                            resultsBox.style.display = 'none';
                            if (countBtnLabel) countBtnLabel.textContent = 'Đổi từ danh sách';
                            if (p.dob) {
                                updatePriorityFromDob(p.dob);
                            }
                        });
                        resultsBox.appendChild(item);
                    });
                }
                if (patientListVisible && !$('modalProfileId')?.value) {
                    resultsBox.style.display = 'block';
                }
            } catch (err) {
                const msg = err?.message || 'Không thể tải danh sách hồ sơ. Bạn có thể nhập khách mới bên dưới.';
                resultsBox.innerHTML = `<div class="p-2 text-warning-emphasis bg-warning-subtle small rounded-2">${escapeHtml(msg)}</div>`;
                if (patientListVisible) resultsBox.style.display = 'block';
            }
        }

        async function openCreateModalWith(targetDate, targetSession) {
            if (!createModal) return;
            $('createAppointmentForm')?.reset();
            $('modalProfileId').value = '';
            renderSelectedPatientInfoCard(null);
            validateModalServiceTimeWindow();
            $('modalPatientCode').value = '';
            $('selectedPatientChip').style.display = 'none';
            renderSelectedPatientInfoCard(null);
            if ($('newPatientFieldsContainer')) $('newPatientFieldsContainer').style.display = 'block';
            if ($('modalGuardianContainer')) $('modalGuardianContainer').style.display = 'none';
            $('modalPatientSearch').value = '';
            patientListVisible = true;
            const chosenDate = targetDate || dateInput.value || today();
            const chosenSession = targetSession || $('advFilterSession')?.value || 'MORNING';
            $('modalAppointmentDate').value = chosenDate;
            $('modalAppointmentDate').min = today();
            loadModalBranches();
            loadModalServices();
            const bId = $('modalBranchId')?.value || branch.value;
            if (bId) await loadModalSessionWindows(bId);
            setModalSession(chosenSession);
            createModal.show();
            await Promise.all([loadModalDoctors(doctor?.value || ''), loadModalPatients('')]);
        }

        $('openCreateModalBtn')?.addEventListener('click', () => {
            openCreateModalWith(dateInput.value || today(), $('advFilterSession')?.value || '');
        });

        $('modalBranchId')?.addEventListener('change', async () => {
            const bId = $('modalBranchId')?.value;
            if (bId) await loadModalSessionWindows(bId);
            setModalSession($('modalSession')?.value || '');
            validateModalServiceTimeWindow();
            loadModalDoctors(doctor?.value || '');
            loadModalPatients($('modalPatientSearch')?.value || '');
        });
        $('modalAppointmentDate')?.addEventListener('change', (e) => {
            if (e.target.value && e.target.value < today()) {
                (window.ReceptionUI ? window.ReceptionUI.alert : window.alert)('Không thể chọn ngày trong quá khứ. Hệ thống đã tự động chuyển về ngày hôm nay.');
                e.target.value = today();
            }
            setModalSession($('modalSession')?.value || '');
            validateModalServiceTimeWindow();
            loadModalDoctors();
        });

        // Customer Autocomplete Search + Browseable List
        let patientSearchTimer;
        $('modalPatientSearch')?.addEventListener('input', (e) => {
            clearTimeout(patientSearchTimer);
            const query = e.target.value.trim();
            patientListVisible = true;
            patientSearchTimer = setTimeout(() => {
                loadModalPatients(query);
            }, 220);
        });

        $('modalPatientSearch')?.addEventListener('focus', () => {
            if (!$('modalProfileId')?.value) {
                patientListVisible = true;
                const resultsBox = $('modalPatientResults');
                if (resultsBox && resultsBox.children.length > 0) {
                    resultsBox.style.display = 'block';
                    if ($('modalPatientListCount')) $('modalPatientListCount').textContent = `Ẩn danh sách (${resultsBox.querySelectorAll('.patient-autocomplete-item').length})`;
                } else {
                    loadModalPatients($('modalPatientSearch')?.value || '');
                }
            }
        });

        $('btnTogglePatientList')?.addEventListener('click', () => {
            const resultsBox = $('modalPatientResults');
            const countBtnLabel = $('modalPatientListCount');
            if (!resultsBox) return;
            patientListVisible = !patientListVisible || resultsBox.style.display === 'none';
            if (patientListVisible) {
                resultsBox.style.display = 'block';
                if (resultsBox.children.length === 0) {
                    loadModalPatients($('modalPatientSearch')?.value || '');
                } else if (countBtnLabel) {
                    countBtnLabel.textContent = `Ẩn danh sách (${resultsBox.querySelectorAll('.patient-autocomplete-item').length})`;
                }
            } else {
                resultsBox.style.display = 'none';
                if (countBtnLabel) {
                    const cnt = resultsBox.querySelectorAll('.patient-autocomplete-item').length;
                    countBtnLabel.textContent = cnt ? `Xem danh sách (${cnt})` : 'Xem danh sách KH';
                }
            }
        });

        $('clearSelectedPatientBtn')?.addEventListener('click', (event) => {
            event.preventDefault();
            event.stopPropagation();
            clearTimeout(patientSearchTimer);
            $('modalProfileId').value = '';
            $('modalPatientCode').value = '';
            $('selectedPatientChip').style.display = 'none';
            renderSelectedPatientInfoCard(null);
            if ($('newPatientFieldsContainer')) $('newPatientFieldsContainer').style.display = 'block';
            $('modalPatientSearch').value = '';
            $('modalPatientSearch').disabled = false;
            patientListVisible = true;
            $('newPatientFieldsContainer')?.querySelectorAll('input, select, textarea').forEach(field => { field.disabled = false; });
            $('modalPatientName').value = '';
            $('modalPatientPhone').value = '';
            $('modalPatientAddress').value = '';
            if ($('modalPatientDob')) $('modalPatientDob').value = '';
            if ($('modalPatientGender')) $('modalPatientGender').value = '';
            if ($('modalGuardianContainer')) $('modalGuardianContainer').style.display = 'none';
            loadModalPatients('');
        });

        // Save Appointment from Modal 2
        $('saveAppointmentBtn')?.addEventListener('click', async () => {
            const patientName = $('modalPatientName').value.trim();
            const date = $('modalAppointmentDate').value;
            const symptoms = $('modalSymptoms').value.trim();
            const doctorId = $('modalDoctorId')?.value ? Number($('modalDoctorId').value) : null;
            const serviceId = $('modalServiceId').value ? Number($('modalServiceId').value) : null;
            const profileId = $('modalProfileId').value ? Number($('modalProfileId').value) : null;
            const modalBranchId = $('modalBranchId').value ? Number($('modalBranchId').value) : null;
            const isTentative = $('modalIsTentative')?.checked || false;

            if (!modalBranchId) {
                (window.ReceptionUI ? window.ReceptionUI.alert : window.alert)('Vui lòng chọn chi nhánh cho lịch hẹn.');
                $('modalBranchId').focus();
                return;
            }
            if (!date) {
                (window.ReceptionUI ? window.ReceptionUI.alert : window.alert)('Vui lòng chọn ngày hẹn.');
                return;
            }
            if (!symptoms) {
                (window.ReceptionUI ? window.ReceptionUI.alert : window.alert)('Vui lòng nhập nội dung hẹn khám.');
                $('modalSymptoms').focus();
                return;
            }

            let patientDob = null;
            let patientGender = null;
            let guardianName = null;
            let guardianPhone = null;
            let guardianRelationship = null;

            if (!profileId) {
                // Đăng ký bệnh nhân mới: BẮT BUỘC cung cấp thông tin chuẩn (chống tạo dữ liệu giả - CV-01)
                const dobVal = $('modalPatientDob')?.value;
                const genderVal = $('modalPatientGender')?.value;
                const phoneVal = $('modalPatientPhone')?.value.trim();

                if (!patientName) {
                    (window.ReceptionUI ? window.ReceptionUI.alert : window.alert)('Vui lòng nhập họ tên khách hàng.');
                    $('modalPatientName').focus();
                    return;
                }
                if (!dobVal) {
                    (window.ReceptionUI ? window.ReceptionUI.alert : window.alert)('Vui lòng chọn ngày sinh cho bệnh nhân mới.');
                    $('modalPatientDob').focus();
                    return;
                }
                if (!genderVal) {
                    (window.ReceptionUI ? window.ReceptionUI.alert : window.alert)('Vui lòng chọn giới tính cho bệnh nhân mới.');
                    $('modalPatientGender').focus();
                    return;
                }
                if (!phoneVal || !/^0\d{9,10}$/.test(phoneVal)) {
                    (window.ReceptionUI ? window.ReceptionUI.alert : window.alert)('Số điện thoại bệnh nhân phải gồm 10 hoặc 11 chữ số và bắt đầu bằng 0.');
                    $('modalPatientPhone').focus();
                    return;
                }

                patientDob = dobVal;
                patientGender = genderVal;

                // Kiểm tra người giám hộ nếu dưới 18 tuổi (BR-PAT-09)
                const birthDate = new Date(dobVal);
                const now = new Date();
                let age = now.getFullYear() - birthDate.getFullYear();
                const m = now.getMonth() - birthDate.getMonth();
                if (m < 0 || (m === 0 && now.getDate() < birthDate.getDate())) {
                    age--;
                }
                if (age < 18) {
                    guardianName = $('modalGuardianName')?.value.trim();
                    guardianPhone = $('modalGuardianPhone')?.value.trim();
                    guardianRelationship = $('modalGuardianRelationship')?.value.trim();
                    if (!guardianName || !guardianPhone || !guardianRelationship) {
                        (window.ReceptionUI ? window.ReceptionUI.alert : window.alert)('Bệnh nhân dưới 18 tuổi bắt buộc nhập họ tên, số điện thoại và quan hệ của người giám hộ (BR-PAT-09).');
                        $('modalGuardianName')?.focus();
                        return;
                    }
                    if (!/^0\d{9,10}$/.test(guardianPhone)) {
                        (window.ReceptionUI ? window.ReceptionUI.alert : window.alert)('Số điện thoại người giám hộ phải gồm 10 hoặc 11 chữ số và bắt đầu bằng 0.');
                        $('modalGuardianPhone')?.focus();
                        return;
                    }
                }
            }

            // Session & Expected Time
            const selectedSession = $('modalSession')?.value || 'MORNING';
            const hour = $('modalHour')?.value;
            const minute = $('modalMinute')?.value || '00';
            const expectedTime = hour ? `${hour}:${minute}:00` : null;

            const payload = {
                branchId: modalBranchId,
                profileId: profileId,
                patientName: patientName,
                patientPhone: $('modalPatientPhone').value.trim(),
                patientAddress: $('modalPatientAddress').value.trim(),
                customerSource: $('modalCustomerSource').value || 'Vãng lai',
                patientDob: patientDob,
                patientGender: patientGender,
                guardianName: guardianName,
                guardianPhone: guardianPhone,
                guardianRelationship: guardianRelationship,
                doctorId: doctorId,
                date: date,
                session: selectedSession,
                expectedTime: expectedTime,
                durationMinutes: ($('modalDuration') && $('modalDuration').value) ? Number($('modalDuration').value) : null,
                serviceId: serviceId,
                symptoms: symptoms,
                internalNote: $('modalInternalNote').value.trim(),
                isTentative: isTentative
            };

            if (!validateModalServiceTimeWindow()) {
                $('modalHour')?.focus();
                return;
            }
            const saveBtn = $('saveAppointmentBtn');
            const originalText = saveBtn.textContent;
            saveBtn.disabled = true;
            saveBtn.innerHTML = '<span class="spinner-border spinner-border-sm me-1" role="status"></span> Đang lưu...';

            try {
                await request('', {
                    method: 'POST',
                    body: JSON.stringify(payload)
                });
                createModal.hide();
                await load();
            } catch (err) {
                if (err.message && err.message.includes('trùng khớp')) {
                    if (confirm(err.message + '\n\nBạn có muốn xác nhận tiếp tục tạo hồ sơ mới cho bệnh nhân này không?')) {
                        payload.confirmDuplicate = true;
                        try {
                            await request('', {
                                method: 'POST',
                                body: JSON.stringify(payload)
                            });
                            createModal.hide();
                            await load();
                            return;
                        } catch (retryErr) {
                            (window.ReceptionUI ? window.ReceptionUI.alert : window.alert)('Không thể tạo lịch hẹn. ' + retryErr.message);
                            return;
                        }
                    }
                }
                (window.ReceptionUI ? window.ReceptionUI.alert : window.alert)('Không thể tạo lịch hẹn. ' + err.message);
            } finally {
                saveBtn.disabled = false;
                saveBtn.textContent = originalText;
                validateModalServiceTimeWindow();
            }
        });

        // =========================================================
        // MODAL 3: SỬA / ĐỔI LỊCH HẸN (TẠI CHỖ QUA MODAL, THOÁNG ĐÃNG)
        // =========================================================
        const editModalEl = $('editAppointmentModal');
        const editModal = editModalEl ? new bootstrap.Modal(editModalEl) : null;
        let activeAppointmentIdForEdit = null;
        let activeRequestedDoctorIdForEdit = null;
        let activeRequestedDoctorNameForEdit = '';
        let activeEffectiveEditDoctorId = null;

        function setEditModalSession(sessionKey) {
            const validSession = ['MORNING', 'AFTERNOON', 'EVENING'].includes(sessionKey) ? sessionKey : 'MORNING';
            if ($('editSession')) {
                $('editSession').value = validSession;
            }
            document.querySelectorAll('#editSessionGroup [data-edit-session]').forEach(btn => {
                btn.classList.toggle('active', btn.getAttribute('data-edit-session') === validSession);
            });
            populateSessionHours($('editHour'), $('editMinute'), validSession);
        }

        $('editHour')?.addEventListener('change', () => {
            syncSessionMinutes($('editHour'), $('editMinute'), $('editSession')?.value || 'MORNING');
        });

        document.querySelectorAll('#editSessionGroup [data-edit-session]').forEach(btn => {
            btn.addEventListener('click', async () => {
                if (btn.disabled) return;
                const sessionKey = btn.getAttribute('data-edit-session');
                setEditModalSession(sessionKey);
                const branchId = $('editBranchId')?.value || branch.value;
                const date = $('editAppointmentDate')?.value;
                if (branchId && date) {
                    await loadEditModalDoctors(branchId, date, activeRequestedDoctorIdForEdit, sessionKey, activeAppointmentIdForEdit);
                }
            });
        });

        let editSessionHasDoctors = true;
        async function loadEditModalDoctors(branchId, date, requestedDoctorId, sessionPeriod, excludeAppointmentId) {
            const select = $('editDoctorId');
            const help = $('editDoctorHelp');
            const submitBtn = $('saveEditAppointmentBtn');
            const curSess = sessionPeriod || $('editSession')?.value || 'MORNING';
            const targetIdStr = requestedDoctorId != null
                ? String(requestedDoctorId)
                : (select?.value || '');
            if (submitBtn) submitBtn.disabled = false;
            if (!branchId || !date) {
                editSessionHasDoctors = false;
                if (select) {
                    select.replaceChildren(option('', 'Không có bác sĩ trực trong buổi này'));
                    select.disabled = true;
                }
                activeEffectiveEditDoctorId = null;
                if (help) help.textContent = 'Chọn ngày hẹn để kiểm tra ca tiếp nhận.';
                return;
            }
            const setNoDoctorsState = (msg) => {
                editSessionHasDoctors = false;
                activeEffectiveEditDoctorId = null;
                if (select) {
                    select.replaceChildren(option('', 'Không có bác sĩ trực trong buổi này'));
                    select.disabled = true;
                }
                if (help) {
                    help.innerHTML = `<span class="text-danger fw-semibold"><i class="bi bi-exclamation-triangle-fill me-1"></i>${escapeHtml(msg)}</span>`;
                }
            };
            try {
                let url = `/availability?branchId=${encodeURIComponent(branchId)}&date=${encodeURIComponent(date)}&sessionPeriod=${encodeURIComponent(curSess)}`;
                if (excludeAppointmentId) {
                    url += `&excludeAppointmentId=${encodeURIComponent(excludeAppointmentId)}`;
                }
                const res = await request(url);
                const list = Array.isArray(res?.doctors) ? res.doctors : [];
                if (!res || !res.available || list.length === 0) {
                    setNoDoctorsState(res?.reason || 'Không có bác sĩ phân công trực trong buổi này.');
                    return;
                }
                editSessionHasDoctors = true;
                if (select) {
                    select.disabled = false;
                    select.replaceChildren();
                    // Chỉ hiển thị "Tự động điều phối" khi có từ 2 bác sĩ trực trở lên
                    if (list.length > 1) {
                        select.appendChild(option('', 'Tự động điều phối (bất kỳ bác sĩ trực)'));
                    }
                    list.forEach(d => select.appendChild(option(String(d.id), d.name)));
                    if (targetIdStr && [...select.options].some(o => o.value === targetIdStr)) {
                        select.value = targetIdStr;
                    } else if (list.length === 1) {
                        select.value = String(list[0].id);
                    }
                    activeEffectiveEditDoctorId = select.value ? Number(select.value) : null;
                }
                const sessLabel = defaultSessionMeta[curSess]?.label || 'Ca Sáng';
                if (help) {
                    help.innerHTML = `<span class="text-success fw-semibold"><i class="bi bi-check-circle-fill me-1"></i>Có ${list.length} bác sĩ trực (${sessLabel}) ngày ${dateLabel(date)}. Còn ${res.remainingBranch} lượt tiếp nhận.</span>`;
                }
            } catch (err) {
                setNoDoctorsState(err?.message || 'Không có bác sĩ phân công trực trong buổi này.');
            }
        }

        $('editDoctorId')?.addEventListener('change', (e) => {
            activeEffectiveEditDoctorId = e.target.value ? Number(e.target.value) : null;
            activeRequestedDoctorIdForEdit = activeEffectiveEditDoctorId;
        });

        function loadEditModalServices(selectedServiceId) {
            const select = $('editServiceId');
            if (!select || !options.services) return;
            select.replaceChildren(option('', '-- Chọn dịch vụ --'));
            options.services.forEach(s => {
                const durSuffix = s.durationMinutes ? ` (${s.durationMinutes} phút)` : '';
                select.appendChild(option(s.id, `${s.name}${durSuffix}`));
            });
            if (selectedServiceId) {
                select.value = String(selectedServiceId);
            }
        }

        $('editAppointmentDate')?.addEventListener('change', async (e) => {
            if (e.target.value && e.target.value < today()) {
                (window.ReceptionUI ? window.ReceptionUI.alert : window.alert)('Không thể chọn ngày trong quá khứ. Hệ thống đã tự động chuyển về ngày hôm nay.');
                e.target.value = today();
            }
            const branchId = $('editBranchId')?.value || branch.value;
            const date = e.target.value;
            const sessionKey = $('editSession')?.value || 'MORNING';
            if (branchId && date) {
                await loadEditModalDoctors(branchId, date, activeRequestedDoctorIdForEdit, sessionKey, activeAppointmentIdForEdit);
            }
        });

        async function openEditAppointmentModal(appointment) {
            if (!editModal) return;
            activeAppointmentIdForEdit = appointment.id;
            activeRequestedDoctorIdForEdit = appointment.doctorId || null;
            activeRequestedDoctorNameForEdit = appointment.doctorName || '';

            if ($('editModalCode')) {
                $('editModalCode').textContent = appointment.code || ('LH' + appointment.id);
            }
            if ($('editAppointmentId')) $('editAppointmentId').value = appointment.id;
            const branchIdVal = appointment.branchId || branch.value || (options.branches[0]?.id || '');
            if ($('editBranchId')) $('editBranchId').value = branchIdVal;
            if ($('editBranchName')) $('editBranchName').value = appointment.branchName || 'Cơ sở phòng khám';
            if (branchIdVal) {
                await loadModalSessionWindows(branchIdVal);
            }

            const patientCodeVal = appointment.patientCode || (appointment.profileId ? `BN#${appointment.profileId}` : 'Khách mới');
            if ($('editPatientCode')) $('editPatientCode').value = patientCodeVal;
            if ($('editPatientName')) $('editPatientName').value = appointment.patientName || 'Khách hàng';

            const age = calculateAge(appointment.patientDob);
            if ($('editPatientDobAge')) {
                const dobStr = appointment.patientDob ? dateLabel(appointment.patientDob) : '—';
                $('editPatientDobAge').value = age !== null ? `${dobStr} (${age} tuổi)` : dobStr;
            }
            if ($('editPatientGender')) $('editPatientGender').value = appointment.patientGender || '—';
            if ($('editPatientPhone')) $('editPatientPhone').value = appointment.patientPhone || '—';

            const guardianContainer = $('editGuardianContainer');
            if (guardianContainer) {
                guardianContainer.style.display = (age !== null && age < 18) ? 'block' : 'none';
            }
            if ($('editPatientAddress')) $('editPatientAddress').value = appointment.branchName || 'Khám tại phòng khám';
            if ($('editCustomerSource')) $('editCustomerSource').value = appointment.source || 'Vãng lai (Trực tiếp)';

            const aptDate = appointment.date || today();
            if ($('editAppointmentDate')) {
                $('editAppointmentDate').value = aptDate;
                $('editAppointmentDate').min = today();
            }

            const sessKey = resolveAppointmentSession(appointment);
            setEditModalSession(sessKey);

            if (appointment.expectedTime) {
                const timeParts = String(appointment.expectedTime).slice(0, 5).split(':');
                if ($('editHour')) $('editHour').value = timeParts[0] || '';
                syncSessionMinutes($('editHour'), $('editMinute'), sessKey);
                if ($('editMinute') && [...$('editMinute').options].some(o => o.value === timeParts[1] && !o.disabled)) {
                    $('editMinute').value = timeParts[1];
                }
            } else {
                if ($('editHour')) $('editHour').value = '';
                syncSessionMinutes($('editHour'), $('editMinute'), sessKey);
                if ($('editMinute')) $('editMinute').value = '00';
            }

            loadEditModalServices(appointment.serviceId);
            await loadEditModalDoctors(branchIdVal, aptDate, activeRequestedDoctorIdForEdit, sessKey, appointment.id);

            const rawNotes = appointment.symptoms || '';
            const noteMatch = rawNotes.match(/(?:\s*-\s*)?\[Ghi chú: ([\s\S]*?)\]$/);
            const content = rawNotes.replace(/(?:\s*-\s*)?\[Ghi chú: [\s\S]*?\]$/, '').trim();
            if ($('editSymptoms')) $('editSymptoms').value = content || 'Khám tổng quát';
            if ($('editReason')) $('editReason').value = 'Khách hàng yêu cầu đổi lịch khám';

            editModal.show();
        }

        $('saveEditAppointmentBtn')?.addEventListener('click', async () => {
            const id = activeAppointmentIdForEdit || $('editAppointmentId')?.value;
            if (!id) return;
            const date = $('editAppointmentDate')?.value;
            const session = $('editSession')?.value || 'MORNING';
            const doctorId = $('editDoctorId')?.value ? Number($('editDoctorId').value) : activeEffectiveEditDoctorId;
            const serviceId = $('editServiceId')?.value ? Number($('editServiceId').value) : null;
            const symptoms = $('editSymptoms')?.value.trim();
            const reason = $('editReason')?.value.trim();

            if (!editSessionHasDoctors || $('editDoctorId')?.disabled) {
                (window.ReceptionUI ? window.ReceptionUI.alert : window.alert)('Không thể đổi lịch do không có bác sĩ trực.');
                return;
            }
            if (!date) {
                (window.ReceptionUI ? window.ReceptionUI.alert : window.alert)('Vui lòng chọn ngày hẹn.');
                $('editAppointmentDate')?.focus();
                return;
            }
            if (!symptoms) {
                (window.ReceptionUI ? window.ReceptionUI.alert : window.alert)('Vui lòng nhập nội dung hẹn.');
                $('editSymptoms')?.focus();
                return;
            }
            if (!reason) {
                (window.ReceptionUI ? window.ReceptionUI.alert : window.alert)('Vui lòng nhập lý do thay đổi lịch hẹn.');
                $('editReason')?.focus();
                return;
            }

            const hour = $('editHour')?.value;
            const minute = $('editMinute')?.value || '00';
            const expectedTime = hour ? `${hour}:${minute}` : null;

            const payload = {
                date: date,
                session: session,
                doctorId: doctorId,
                serviceId: serviceId,
                symptoms: symptoms,
                reason: reason,
                expectedTime: expectedTime
            };

            const btn = $('saveEditAppointmentBtn');
            const originalText = btn.textContent;
            btn.disabled = true;
            btn.innerHTML = '<span class="spinner-border spinner-border-sm me-1" role="status"></span> Đang lưu...';

            try {
                await request(`/${id}`, {
                    method: 'PUT',
                    body: JSON.stringify(payload)
                });
                editModal.hide();
                await load();
            } catch (err) {
                (window.ReceptionUI ? window.ReceptionUI.alert : window.alert)('Không thể cập nhật lịch hẹn: ' + err.message);
            } finally {
                btn.disabled = false;
                btn.textContent = originalText;
            }
        });

        // =========================================================
        // CALENDAR VIEW RENDERING (THEO NGÀY / TUẦN / THÁNG + CHIA CA SÁNG / CHIỀU / TỐI)
        // =========================================================
        async function renderCalendarView(filteredList) {
            const reference = fromDate(dateInput.value || today());
            const isMonth = currentPeriod === 'month';
            const isDay = currentPeriod === 'day';

            let first, last;
            if (isMonth) {
                const start = new Date(Date.UTC(reference.getUTCFullYear(), reference.getUTCMonth(), 1));
                const dayOfWeek = (start.getUTCDay() + 6) % 7;
                first = addDays(start, -dayOfWeek);
                last = addDays(first, 41);
                if ($('calendarSectionTitle')) {
                    $('calendarSectionTitle').textContent = `Lịch hẹn Tháng ${reference.getUTCMonth() + 1}/${reference.getUTCFullYear()}`;
                }
            } else if (isDay) {
                first = new Date(reference);
                last = new Date(reference);
                if ($('calendarSectionTitle')) {
                    $('calendarSectionTitle').textContent = `Ô lịch theo Ca — ${formatDayWithWeekday(iso(reference))}`;
                }
            } else {
                const dayOfWeek = (reference.getUTCDay() + 6) % 7;
                first = addDays(reference, -dayOfWeek);
                last = addDays(first, 6);
                if ($('calendarSectionTitle')) {
                    $('calendarSectionTitle').textContent = `Lịch hẹn Tuần từ ${dateLabel(iso(first))} đến ${dateLabel(iso(last))}`;
                }
            }

            let list = Array.isArray(filteredList) ? filteredList : (Array.isArray(currentAppointments) ? currentAppointments : []);
            if (isMonth) {
                const params = new URLSearchParams({ start: iso(first), end: iso(last) });
                if (branch.value) params.set('branchId', branch.value);
                if (doctor.value) params.set('doctorId', doctor.value);
                try {
                    const res = await request(`/calendar?${params}`);
                    list = Array.isArray(res) ? res : (Array.isArray(res?.appointments) ? res.appointments : []);
                } catch (e) {
                    list = Array.isArray(currentAppointments) ? currentAppointments : [];
                }
            }
            list = Array.isArray(list) ? list : [];

            const grid = $('calendarGrid');
            if (!grid) return;
            grid.replaceChildren();
            grid.classList.toggle('is-week', !isMonth && !isDay);
            grid.classList.toggle('is-day', isDay);

            const formatSessionHours = (key, defHours) => {
                const w = dynamicSessionWindows[key];
                if (!w) return defHours;
                if (w.active === false) return 'Tạm tắt nhận lịch';
                return (w.startTime && w.endTime) ? `${w.startTime.slice(0, 5)} – ${w.endTime.slice(0, 5)}` : defHours;
            };
            const sessBadgeMap = {
                MORNING: { text: 'Sáng', cls: 'morning', full: 'Ca Sáng', hours: formatSessionHours('MORNING', '08:00 – 12:00'), icon: 'bi-sunrise-fill' },
                AFTERNOON: { text: 'Chiều', cls: 'afternoon', full: 'Ca Chiều', hours: formatSessionHours('AFTERNOON', '13:30 – 17:30'), icon: 'bi-sun-fill' },
                EVENING: { text: 'Tối', cls: 'evening', full: 'Ca Tối', hours: formatSessionHours('EVENING', '17:30 – 20:30'), icon: 'bi-moon-stars-fill' }
            };

            const buildCompactCalendarCard = (a) => {
                const btn = document.createElement('button');
                btn.type = 'button';
                const statusMeta = getStatusMeta(a.status);
                btn.className = `rc-cal-card ${statusMeta.rcClass}`;
                btn.dataset.status = a.status;
                const sessKey = resolveAppointmentSession(a);
                const badgeInfo = sessBadgeMap[sessKey] || sessBadgeMap.MORNING;
                const timeText = a.expectedTime ? a.expectedTime.slice(0, 5) : '--:--';
                const doctorText = a.doctorName ? (a.doctorName.startsWith('BS') ? a.doctorName : `BS. ${a.doctorName}`) : 'Chưa chỉ định BS';
                const serviceText = a.serviceName || a.symptoms || 'Khám tổng quát';

                btn.innerHTML = `
                    <span class="rc-cal-time">${escapeHtml(timeText)}</span>
                    <span class="rc-cal-name">${escapeHtml(a.patientName || a.patientCode)}</span>
                `;
                btn.title = `${a.patientName || a.patientCode} · ${statusMeta.label} · ${badgeInfo.full} (${timeText}) · ${doctorText} · ${serviceText}`;
                btn.addEventListener('click', () => openQuickStatusModal(a));
                return btn;
            };

            const buildRichCalendarCard = (a, showSessionBadge) => {
                if (!isDay) return buildCompactCalendarCard(a);
                const btn = document.createElement('button');
                btn.type = 'button';
                const statusMeta = getStatusMeta(a.status);
                btn.className = `rc-cal-card ${statusMeta.rcClass} is-day-card`;
                btn.dataset.status = a.status;
                const sessKey = resolveAppointmentSession(a);
                const badgeInfo = sessBadgeMap[sessKey] || sessBadgeMap.MORNING;
                const timeText = a.expectedTime ? a.expectedTime.slice(0, 5) : 'Linh động';
                const doctorText = a.doctorName ? (a.doctorName.startsWith('BS') ? a.doctorName : `BS. ${a.doctorName}`) : 'Chưa chỉ định BS';
                const serviceText = a.serviceName || a.symptoms || 'Khám tổng quát';

                btn.innerHTML = `
                    <div class="rc-day-top">
                        <div class="d-flex align-items-center gap-1 min-w-0">
                            ${showSessionBadge ? `<span class="cal-session-badge ${badgeInfo.cls} m-0">${badgeInfo.text}</span>` : ''}
                            <span class="rc-cal-time">${escapeHtml(timeText)}</span>
                        </div>
                        <span class="rc-status-pill ${statusMeta.rcClass}" style="padding: 1px 7px; font-size: 11px;">${escapeHtml(statusMeta.label)}</span>
                    </div>
                    <div class="rc-cal-name text-truncate">${escapeHtml(a.patientName || a.patientCode)}</div>
                    <div class="rc-day-meta">
                        <span class="text-truncate"><i class="bi bi-bandaid me-1 opacity-75"></i>${escapeHtml(serviceText)}</span>
                        <span class="text-truncate"><i class="bi bi-person-badge me-1 opacity-75"></i>${escapeHtml(doctorText)}</span>
                    </div>
                `;
                btn.title = `${a.patientName || a.patientCode} · ${badgeInfo.full} (${timeText}) · ${doctorText} · ${serviceText}`;
                btn.addEventListener('click', () => openQuickStatusModal(a));
                return btn;
            };

            // 1. CHẾ ĐỘ NGÀY: Chia 3 cột Ca Sáng / Ca Chiều / Ca Tối cân đối (kiểu bảng lịch trực)
            if (isDay) {
                const dayIso = iso(first);
                const dayEvents = list.filter(a => a.date === dayIso);
                grid.style.gridTemplateColumns = 'repeat(3, minmax(0, 1fr))';

                ['MORNING', 'AFTERNOON', 'EVENING'].forEach(sessKey => {
                    const info = sessBadgeMap[sessKey];
                    const shiftEvents = dayEvents
                        .filter(a => resolveAppointmentSession(a) === sessKey)
                        .sort((l, r) => (l.expectedTime || '99:99').localeCompare(r.expectedTime || '99:99'));

                    const col = document.createElement('div');
                    col.className = 'cal-shift-column';

                    const head = document.createElement('div');
                    head.className = 'cal-shift-column-head';
                    head.innerHTML = `
                        <div class="d-flex align-items-center gap-2">
                            <span class="cal-shift-icon-wrap ${info.cls}"><i class="bi ${info.icon}"></i></span>
                            <div>
                                <div class="fw-bold text-dark" style="font-size: 13.5px; line-height: 1.15;">${info.full}</div>
                                <div class="text-muted" style="font-size: 11.5px;">${info.hours}</div>
                            </div>
                        </div>
                        <div class="d-flex align-items-center gap-2">
                            <span class="badge rounded-pill ${shiftEvents.length ? 'bg-primary-subtle text-primary border border-primary-subtle' : 'bg-light text-muted border'}">${shiftEvents.length} ca</span>
                        </div>
                    `;
                    const addBtn = document.createElement('button');
                    addBtn.type = 'button';
                    addBtn.className = 'cal-quick-add';
                    addBtn.title = `Đặt lịch nhanh vào ${info.full} ngày ${dateLabel(dayIso)}`;
                    addBtn.innerHTML = '<i class="bi bi-plus"></i>';
                    addBtn.addEventListener('click', (e) => {
                        e.stopPropagation();
                        openCreateModalWith(dayIso, sessKey);
                    });
                    head.lastElementChild.appendChild(addBtn);
                    col.appendChild(head);

                    if (!shiftEvents.length) {
                        const empty = document.createElement('div');
                        empty.className = 'cal-shift-empty';
                        empty.innerHTML = `<i class="bi bi-calendar2 text-secondary opacity-50 fs-5 mb-1"></i><span>Chưa có lịch hẹn ${info.full.toLowerCase()}</span>`;
                        col.appendChild(empty);
                    } else {
                        shiftEvents.forEach(a => col.appendChild(buildRichCalendarCard(a, false)));
                    }

                    grid.appendChild(col);
                });
                return;
            }

            // 2. CHẾ ĐỘ TUẦN & THÁNG: 7 CỘT THẺ BO GÓC KIỂU LỊCH TRỰC
            grid.style.gridTemplateColumns = 'repeat(7, minmax(0, 1fr))';
            const weekDayUpper = ['CHỦ NHẬT', 'THỨ HAI', 'THỨ BA', 'THỨ TƯ', 'THỨ NĂM', 'THỨ SÁU', 'THỨ BẢY'];

            if (isMonth) {
                ['Thứ 2', 'Thứ 3', 'Thứ 4', 'Thứ 5', 'Thứ 6', 'Thứ 7', 'Chủ nhật'].forEach(label => {
                    const header = document.createElement('div');
                    header.className = 'appointment-calendar-header';
                    header.textContent = label;
                    grid.appendChild(header);
                });
            }

            let current = new Date(first);
            const maxVisible = isMonth ? 3 : 5;

            while (current <= last) {
                const dayIso = iso(current);
                const dayCell = document.createElement('div');
                dayCell.className = 'appointment-day';
                if (isMonth && current.getUTCMonth() !== reference.getUTCMonth()) {
                    dayCell.classList.add('is-outside');
                }
                if (dayIso === today()) {
                    dayCell.classList.add('is-today');
                }

                const events = list.filter(a => a.date === dayIso)
                    .sort((l, r) => (l.expectedTime || '99:99').localeCompare(r.expectedTime || '99:99'));
                const dayHeader = document.createElement('div');
                dayHeader.className = 'cal-day-card-head';
                const dd = String(current.getUTCDate()).padStart(2, '0');
                const mm = String(current.getUTCMonth() + 1).padStart(2, '0');
                dayHeader.innerHTML = isMonth
                    ? `<div><span class="cal-day-date-num" style="font-size: 13px;">${dd}/${mm}</span>${events.length ? `<span class="badge bg-primary-subtle text-primary ms-1" style="font-size:10px;">${events.length}</span>` : ''}</div>`
                    : `<div>
                            <div class="cal-day-weekday">${weekDayUpper[current.getUTCDay()]}</div>
                            <div class="cal-day-date-num">${dd}/${mm} ${events.length ? `<span class="badge bg-primary-subtle text-primary border border-primary-subtle ms-1 align-middle" style="font-size:10px;">${events.length} ca</span>` : ''}</div>
                       </div>`;

                const quickAddDayBtn = document.createElement('button');
                quickAddDayBtn.type = 'button';
                quickAddDayBtn.className = 'cal-quick-add';
                quickAddDayBtn.title = `Thêm lịch hẹn ngày ${dateLabel(dayIso)}`;
                quickAddDayBtn.innerHTML = '<i class="bi bi-plus"></i>';
                quickAddDayBtn.addEventListener('click', (e) => {
                    e.stopPropagation();
                    openCreateModalWith(dayIso, $('advFilterSession')?.value || 'MORNING');
                });
                dayHeader.appendChild(quickAddDayBtn);
                dayCell.appendChild(dayHeader);

                if (!isMonth) {
                    // Chế độ Tuần: chia 3 dải ca (Sáng / Chiều / Tối), thẻ chip gọn không lặp nhãn ca
                    if (!events.length) {
                        const empty = document.createElement('div');
                        empty.className = 'text-center text-muted my-auto py-4 small opacity-75';
                        empty.textContent = 'Trống lịch';
                        dayCell.appendChild(empty);
                    } else {
                        ['MORNING', 'AFTERNOON', 'EVENING'].forEach((sessKey) => {
                            const sessEvents = events.filter(a => resolveAppointmentSession(a) === sessKey);
                            if (!sessEvents.length) return;
                            const band = document.createElement('div');
                            band.className = 'rc-cal-session-band';
                            const bandHead = document.createElement('div');
                            bandHead.className = 'rc-cal-session-head';
                            bandHead.innerHTML = `<span>${sessBadgeMap[sessKey].text} (${sessEvents.length})</span>`;
                            const addSessBtn = document.createElement('button');
                            addSessBtn.type = 'button';
                            addSessBtn.className = 'btn btn-link p-0 text-primary text-decoration-none';
                            addSessBtn.style.fontSize = '12px';
                            addSessBtn.title = `Đặt lịch ${sessBadgeMap[sessKey].full} ngày ${dateLabel(dayIso)}`;
                            addSessBtn.innerHTML = '<i class="bi bi-plus-circle"></i>';
                            addSessBtn.addEventListener('click', (e) => {
                                e.stopPropagation();
                                openCreateModalWith(dayIso, sessKey);
                            });
                            bandHead.appendChild(addSessBtn);
                            band.appendChild(bandHead);
                            sessEvents.slice(0, 4).forEach(a => band.appendChild(buildCompactCalendarCard(a)));
                            if (sessEvents.length > 4) {
                                const more = document.createElement('button');
                                more.type = 'button';
                                more.className = 'calendar-more text-primary small cursor-pointer border-0 bg-transparent p-0 mt-1 fw-semibold text-start';
                                more.textContent = `+${sessEvents.length - 4} ca khác`;
                                more.addEventListener('click', (ev) => {
                                    ev.preventDefault();
                                    ev.stopPropagation();
                                    openDayAppointmentsModal(dayIso, events, openQuickStatusModal);
                                });
                                band.appendChild(more);
                            }
                            dayCell.appendChild(band);
                        });
                    }
                } else {
                    events.slice(0, maxVisible).forEach(a => dayCell.appendChild(buildCompactCalendarCard(a)));
                    if (events.length > maxVisible) {
                        const more = document.createElement('button');
                        more.type = 'button';
                        more.className = 'calendar-more text-primary small cursor-pointer border-0 bg-transparent p-0 mt-1 fw-semibold text-start';
                        more.textContent = `+${events.length - maxVisible} ca khác`;
                        more.addEventListener('click', (ev) => {
                            ev.preventDefault();
                            ev.stopPropagation();
                            openDayAppointmentsModal(dayIso, events, openQuickStatusModal);
                        });
                        dayCell.appendChild(more);
                    }
                }

                grid.appendChild(dayCell);
                current = addDays(current, 1);
            }
        }

        // Calendar Next/Prev navigation
        $('calPrev')?.addEventListener('click', () => {
            $('prevDateBtn')?.click();
        });

        $('calNext')?.addEventListener('click', () => {
            $('nextDateBtn')?.click();
        });

        // Select changes
        branch.addEventListener('change', async () => {
            try {
                const bId = branch.value || options.branches?.[0]?.id;
                if (bId) await loadModalSessionWindows(bId);
                await loadDoctors();
                if (createModalEl?.classList.contains('show')) {
                    const modalBranch = $('modalBranchId');
                    if (modalBranch && branch.value) modalBranch.value = branch.value;
                    await loadModalDoctors();
                }
                await load();
            } catch (e) {
                error(e.message);
            }
        });

        // Initial Load
        const initSessionBranch = branch.value || options.branches?.[0]?.id;
        if (initSessionBranch) {
            await loadModalSessionWindows(initSessionBranch);
        }
        await loadDoctors();
        await load();

        // Tự động mở modal Thêm lịch hẹn khi điều hướng từ hồ sơ bệnh nhân
        if (urlParams.get('openCreate') === '1' && $('openCreateModalBtn')) {
            await openCreateModalWith(dateInput.value || today(), $('advFilterSession')?.value || 'MORNING');
            const prefillQuery = urlParams.get('query')?.trim();
            if (prefillQuery) {
                if ($('modalPatientSearch')) $('modalPatientSearch').value = prefillQuery;
                try {
                    const bId = $('modalBranchId')?.value || branch.value || '';
                    const url = bId
                        ? `/patients?branchId=${encodeURIComponent(bId)}&query=${encodeURIComponent(prefillQuery)}`
                        : `/patients?query=${encodeURIComponent(prefillQuery)}`;
                    const matched = await request(url);
                    const exactMatches = Array.isArray(matched) ? matched.filter(p => p.code === prefillQuery) : [];
                    const target = exactMatches.length === 1
                        ? exactMatches[0]
                        : (Array.isArray(matched) && matched.length === 1 && !matched[0].crossBranch ? matched[0] : null);
                    if (target) {
                        $('modalProfileId').value = target.id;
                        $('modalPatientCode').value = target.code || '';
                        $('modalPatientName').value = target.name;
                        $('modalPatientPhone').value = target.phone || '';
                        $('selectedPatientName').textContent = target.name;
                        $('selectedPatientCode').textContent = `(${target.code})`;
                        $('selectedPatientChip').style.display = 'flex';
                        if ($('newPatientFieldsContainer')) $('newPatientFieldsContainer').style.display = 'none';
                        if ($('modalPatientResults')) $('modalPatientResults').style.display = 'none';
                        patientListVisible = false;
                        if (target.dob) updatePriorityFromDob(target.dob);
                    }
                } catch (_) {}
            }
        }
    }

    async function calendarPage() {
        const options = await request('/options');
        const branch = $('calendarBranch'), view = $('calendarView'), date = $('calendarDate');
        const url = new URLSearchParams(location.search);
        branches(branch, options, true); date.value = url.get('date') || today();
        if (url.get('branchId') && [...branch.options].some(o => o.value === url.get('branchId'))) branch.value = url.get('branchId');
        view.value = url.get('view') === 'month' ? 'month' : 'week';
        async function loadCalendarDoctors() {
            const select = $('calendarDoctor'); select.replaceChildren(option('', 'Tất cả bác sĩ'));
            select.disabled = !branch.value;
            if (!branch.value) return;
            try {
                const res = await request(`/doctors?branchId=${encodeURIComponent(branch.value)}&date=${encodeURIComponent(date.value)}`);
                const doctors = Array.isArray(res) ? res : (Array.isArray(res?.doctors) ? res.doctors : []);
                doctors.forEach(d => select.appendChild(option(d.id, d.name)));
            } catch (err) {
                console.warn('Không tải được danh sách bác sĩ:', err);
            }
        }
        function move(direction) {
            const current = fromDate(date.value);
            if (view.value === 'month') {
                current.setUTCDate(1);
                current.setUTCMonth(current.getUTCMonth() + direction);
            }
            else current.setUTCDate(current.getUTCDate() + direction * 7);
            date.value = iso(current);
            load().catch(e => error(e.message));
        }
        async function load() {
            const reference = fromDate(date.value), month = view.value === 'month';
            const start = month ? new Date(Date.UTC(reference.getUTCFullYear(), reference.getUTCMonth(), 1)) : new Date(reference);
            const dayOfWeek = (start.getUTCDay() + 6) % 7;
            const first = addDays(start, -dayOfWeek), last = addDays(first, month ? 41 : 6);
            const params = new URLSearchParams({start: iso(first), end: iso(last)});
            if (branch.value) params.set('branchId', branch.value);
            if ($('calendarDoctor').value) params.set('doctorId', $('calendarDoctor').value);
            const term = $('calendarSearch').value.trim().toLocaleLowerCase('vi');
            const list = (await request(`/calendar?${params}`)).filter(a => !term || [a.patientName, a.patientCode, a.patientPhone].some(v => String(v || '').toLocaleLowerCase('vi').includes(term)));
            const counts = new Map();
            list.forEach(a => {
                const value = counts.get(a.date) || {total: 0, pending: 0, tk: 0};
                value.total++;
                if (a.status === 'PENDING') value.pending++;
                if (a.code && a.code.startsWith('TK')) value.tk++;
                counts.set(a.date, value);
            });
            const grid = $('calendarGrid'); grid.replaceChildren();
            grid.classList.toggle('is-week', !month);
            $('calendarWeekLink').classList.toggle('is-current', !month);
            $('calendarMonthLink').classList.toggle('is-current', month);
            $('calendarTitle').textContent = month
                ? `Tháng ${reference.getUTCMonth() + 1}/${reference.getUTCFullYear()}`
                : `${dateLabel(iso(first))} – ${dateLabel(iso(last))}`;
            ['T2', 'T3', 'T4', 'T5', 'T6', 'T7', 'CN'].forEach(label => { const heading = document.createElement('div'); heading.className = 'appointment-calendar-header'; heading.textContent = label; grid.appendChild(heading); });
            let current = new Date(first);
            while (current <= last) {
                const dayIso = iso(current);
                const dayLink = document.createElement('div');
                dayLink.className = 'appointment-day';
                if (month && current.getUTCMonth() !== reference.getUTCMonth()) dayLink.classList.add('is-outside');
                if (dayIso === today()) dayLink.classList.add('is-today');
                const dayNumber = document.createElement('a'); dayNumber.className = 'calendar-day-number'; dayNumber.href = `/reception/appointments?date=${dayIso}${branch.value ? '&branchId=' + encodeURIComponent(branch.value) : ''}`; dayNumber.textContent = String(current.getUTCDate());
                const count = counts.get(dayIso);
                dayLink.append(dayNumber);
                const events = list.filter(a => a.date === dayIso).sort((a,b) => (a.expectedTime || '99:99').localeCompare(b.expectedTime || '99:99'));
                events.slice(0, month ? 3 : 30).forEach(a => {
                    const event = document.createElement('a');
                    event.className = 'calendar-event';
                    event.dataset.status = a.status;
                    event.href = `/reception/appointments/${encodeURIComponent(a.id)}`;
                    const sessKey = resolveAppointmentSession(a);
                    const sessBadgeMap = {
                        MORNING: { text: 'Sáng', cls: 'morning' },
                        AFTERNOON: { text: 'Chiều', cls: 'afternoon' },
                        EVENING: { text: 'Tối', cls: 'evening' }
                    };
                    const badgeInfo = sessBadgeMap[sessKey] || { text: 'Sáng', cls: 'morning' };
                    event.innerHTML = `<span class="cal-session-badge ${badgeInfo.cls}">${badgeInfo.text}</span> <span class="text-truncate">${escapeHtml(a.patientName || a.patientCode)}</span>`;
                    event.title = `${a.patientName || ''} · ${statusName[a.status] || a.status}`;
                    dayLink.appendChild(event);
                });
                if (month && events.length > 3) {
                    const more = document.createElement('button');
                    more.type = 'button';
                    more.className = 'calendar-more border-0 bg-transparent p-0';
                    more.textContent = `+${events.length - 3} lịch khác`;
                    more.setAttribute('aria-label', `Xem ${events.length - 3} lịch hẹn khác ngày ${dateLabel(dayIso)}`);
                    more.addEventListener('click', event => {
                        event.preventDefault();
                        event.stopPropagation();
                        openDayAppointmentsModal(dayIso, events, openReadOnlyAppointmentDetails);
                    });
                    dayLink.appendChild(more);
                }
                if (!month && count) { const countLabel = document.createElement('small'); countLabel.className = 'calendar-count'; countLabel.textContent = `${count.total} lịch`; dayNumber.appendChild(countLabel); }
                grid.appendChild(dayLink);
                current = addDays(current, 1);
            }
        }
        branch.addEventListener('change', async () => { try { await loadCalendarDoctors(); await load(); } catch (e) { error(e.message); } });
        $('calendarDoctor').addEventListener('change', () => load().catch(e => error(e.message)));
        $('calendarPrevious').addEventListener('click', () => move(-1));
        $('calendarNext').addEventListener('click', () => move(1));
        view.addEventListener('change', () => load().catch(e => error(e.message)));
        date.addEventListener('change', () => load().catch(e => error(e.message)));
        let searchTimer; $('calendarSearch').addEventListener('input', () => { clearTimeout(searchTimer); searchTimer = setTimeout(() => load().catch(e => error(e.message)), 250); });
        await loadCalendarDoctors(); await load();
    }

    async function formPage() {
        const form = $('appointmentForm');
        const id = form.dataset.appointmentId || '';
        const editing = Boolean(id);
        const canAssignDoctor = form.dataset.canAssignDoctor === 'true';
        const options = await request('/options');
        const serviceDurations = new Map((options.services || []).map(s => [String(s.id), Number(s.durationMinutes || 30)]));
        function addMinutes(hhmm, mins) {
            const parts = String(hhmm || '').slice(0, 5).split(':');
            if (parts.length !== 2) return '';
            const total = Number(parts[0]) * 60 + Number(parts[1]) + Number(mins || 30);
            return `${String(Math.floor(total / 60) % 24).padStart(2, '0')}:${String(total % 60).padStart(2, '0')}`;
        }
        branches($('branchId'), options);
        setSelect($('serviceId'), options.services, 'Chưa chọn dịch vụ · 30 phút', s => `${s.name} · ${s.durationMinutes} phút`);
        $('appointmentDate').min = today();
        let current = null;
        if (editing) {
            current = (await request(`/${id}`)).appointment;
            $('branchId').value = String(current.branchId); $('branchId').disabled = true;
            $('patientSearchBox').hidden = true; $('profileId').disabled = true;
            $('existingPatientBox').hidden = false; $('existingPatientName').textContent = `${current.patientName} (${current.patientCode})`;
            $('appointmentDate').value = current.date; $('preferredSession').value = current.session;
            $('serviceId').value = current.serviceId || ''; $('symptoms').value = current.symptoms || '';
            $('updateReasonBox').hidden = false; $('updateReason').required = true;
            $('submitAppointment').textContent = 'Lưu thay đổi';
        } else {
            const branchParam = new URLSearchParams(location.search).get('branchId');
            if (branchParam && options.branches.some(b => String(b.id) === branchParam)) $('branchId').value = branchParam;
            const dateParam = new URLSearchParams(location.search).get('date');
            if (dateParam && dateParam >= today()) $('appointmentDate').value = dateParam;
            const queryParam = new URLSearchParams(location.search).get('query');
            if (queryParam) {
                $('patientSearch').value = queryParam;
                setTimeout(() => findPatient().catch(e => error(e.message)), 150);
            }
        }

        let patientSeq = 0, availabilitySeq = 0, available = false;
        let currentSessionsOverview = [];

        async function loadFormSessionWindows() {
            const branchId = $('branchId')?.value;
            const sessionSelect = $('preferredSession');
            if (!branchId || !sessionSelect) return;
            try {
                const list = await request(`/sessions?branchId=${encodeURIComponent(branchId)}`);
                if (!Array.isArray(list) || !list.length) return;
                const currentSelected = sessionSelect.value;
                list.forEach(w => {
                    const opt = [...sessionSelect.options].find(o => o.value === w.session);
                    if (!opt) return;
                    const isActive = w.active !== false;
                    const range = w.startTime && w.endTime ? `${w.startTime.slice(0, 5)} - ${w.endTime.slice(0, 5)}` : '';
                    opt.textContent = isActive
                        ? (range ? `${w.label} (${range})` : w.label)
                        : `${w.label} (Tạm tắt nhận lịch)`;
                    opt.disabled = !isActive && !(editing && current?.session === w.session);
                });
                const selectedOpt = [...sessionSelect.options].find(o => o.value === currentSelected);
                if (!editing && selectedOpt && selectedOpt.disabled) {
                    const firstEnabled = [...sessionSelect.options].find(o => !o.disabled && o.value);
                    if (firstEnabled) sessionSelect.value = firstEnabled.value;
                }
            } catch (_) {}
        }

        async function loadSessionOverview() {
            const branchId = $('branchId').value;
            const date = $('appointmentDate').value;
            const container = $('sessionLoadCard');
            const bars = $('sessionLoadBars');
            if (!container || !bars) return;
            if (!branchId || !date) {
                container.hidden = true;
                return;
            }
            try {
                const list = await request(`/sessions-overview?branchId=${encodeURIComponent(branchId)}&date=${encodeURIComponent(date)}`);
                currentSessionsOverview = list || [];
                container.hidden = false;
                if ($('sessionLoadDate')) $('sessionLoadDate').textContent = dateLabel(date);
                bars.replaceChildren();
                currentSessionsOverview.forEach(s => {
                    const badgeClass = s.loadStatus === 'LOW' ? 'bg-success-subtle text-success border border-success'
                        : s.loadStatus === 'BALANCED' ? 'bg-primary-subtle text-primary border border-primary'
                        : s.loadStatus === 'HIGH' ? 'bg-warning-subtle text-warning-emphasis border border-warning'
                        : s.loadStatus === 'FULL' ? 'bg-danger-subtle text-danger border border-danger'
                        : 'bg-light text-secondary border';
                    const statusText = s.loadStatus === 'LOW' ? 'Vắng (Khuyên dùng)'
                        : s.loadStatus === 'BALANCED' ? 'Bình thường'
                        : s.loadStatus === 'HIGH' ? 'Sắp đầy'
                        : s.loadStatus === 'FULL' ? 'Đã đủ định mức'
                        : 'Không trực';
                    const pill = document.createElement('div');
                    pill.className = `p-2 rounded-2 ${badgeClass} d-flex align-items-center justify-content-between flex-fill`;
                    pill.style.minWidth = '160px';
                    pill.innerHTML = `
                        <div>
                            <strong style="font-size: 13px;">${escapeHtml(s.sessionName)}</strong>
                            <div style="font-size: 11.5px;">${s.loadStatus === 'OFF' ? 'Không có ca trực' : s.bookedCount + '/' + s.capacity + ' ca (' + s.remaining + ' chỗ)'}</div>
                        </div>
                        <span class="badge ${s.loadStatus === 'LOW' ? 'bg-success' : s.loadStatus === 'HIGH' ? 'bg-warning text-dark' : s.loadStatus === 'FULL' ? 'bg-danger' : 'bg-secondary'}" style="font-size: 11px;">${statusText}</span>
                    `;
                    bars.appendChild(pill);
                });
                updateRecommendation();
            } catch (e) {
                container.hidden = true;
            }
        }

        function updateRecommendation() {
            const recEl = $('sessionRecommendation');
            if (!recEl) return;
            const currentSession = $('preferredSession').value;
            const found = currentSessionsOverview.find(s => s.session === currentSession);
            if (found && found.recommendation && (found.loadStatus === 'HIGH' || found.loadStatus === 'FULL' || found.loadStatus === 'LOW')) {
                recEl.hidden = false;
                recEl.className = found.loadStatus === 'HIGH' ? 'mt-2 text-warning-emphasis small p-2 rounded bg-warning-subtle border border-warning'
                    : found.loadStatus === 'FULL' ? 'mt-2 text-danger small p-2 rounded bg-danger-subtle border border-danger'
                    : 'mt-2 text-success small p-2 rounded bg-success-subtle border border-success';
                recEl.innerHTML = `<i class="bi bi-lightbulb-fill me-1"></i><strong>Gợi ý điều phối ca:</strong> ${escapeHtml(found.recommendation)}`;
            } else {
                recEl.hidden = true;
            }
        }

        async function loadSlots(token) {
            const select = $('slotTime');
            const previous = select.value || (current?.expectedTime || '').slice(0, 5);
            select.disabled = true; select.replaceChildren(option('', 'Đang tải gợi ý giờ…'));
            const params = new URLSearchParams({branchId: $('branchId').value, date: $('appointmentDate').value,
                sessionPeriod: $('preferredSession').value});
            if (editing && current?.isDoctorRequested && current?.doctorId) params.set('doctorId', current.doctorId);
            if ($('serviceId').value) params.set('serviceId', $('serviceId').value);
            if (editing) params.set('excludeAppointmentId', id);
            let list = [];
            try {
                list = await request(`/slots?${params}`);
            } catch (e) {
                list = [];
            }
            if (token !== availabilitySeq) return;
            const duration = $('serviceId')?.value
                ? (serviceDurations.get(String($('serviceId').value)) || 30)
                : (current?.durationMinutes || 30);
            select.replaceChildren(option('', 'Linh động trong ca (Chưa chốt giờ)'));
            list.forEach(slot => {
                const start = slot.time.slice(0, 5);
                const end = addMinutes(start, duration);
                select.appendChild(option(start, `${start} – ${end} · còn ${slot.remaining} chỗ (${duration}p)`));
            });
            if (previous && list.some(slot => slot.time.slice(0, 5) === previous)) {
                select.value = previous;
            } else if (previous) {
                select.appendChild(option(previous, `${previous} (Giờ dự kiến đã lưu)`));
                select.value = previous;
            }
            select.disabled = false;
            // The appointment can still be submitted if the session is available
            $('submitAppointment').disabled = !available;
            if (!list.length && available) {
                $('availabilityMessage').textContent += ' (Lịch hẹn tiếp nhận linh động theo ca, sắp xếp khi bệnh nhân đến khám).';
            }
        }

        async function findPatient() {
            const token = ++patientSeq, query = $('patientSearch').value.trim(), branchId = $('branchId').value;
            const select = $('profileId');
            select.replaceChildren(option('', query ? 'Chọn hồ sơ từ kết quả tìm kiếm' : 'Chọn khách hàng từ danh sách (hoặc nhập để lọc)'));
            if (!branchId) return;
            const list = await request(`/patients?branchId=${encodeURIComponent(branchId)}&query=${encodeURIComponent(query)}`);
            if (token !== patientSeq) return;
            list.forEach(p => select.appendChild(option(p.id, `${p.name} (${p.code}) · ${p.phone}`)));
            if (!list.length) select.replaceChildren(option('', 'Không tìm thấy hồ sơ phù hợp'));
        }

        let debounce;
        $('patientSearch').addEventListener('input', () => { clearTimeout(debounce);
            debounce = setTimeout(() => findPatient().catch(e => error(e.message)), 250); });
        $('patientSearch').addEventListener('focus', () => {
            if (!$('patientSearch').value.trim() && $('profileId').options.length <= 1) {
                findPatient().catch(() => {});
            }
        });

        async function availability() {
            const token = ++availabilitySeq, branchId = $('branchId').value,
                date = $('appointmentDate').value, session = $('preferredSession').value;
            const notice = $('doctorAutoNotice'), message = $('availabilityMessage'), button = $('submitAppointment');
            available = false; button.disabled = true;
            $('slotTime').disabled = true; $('slotTime').replaceChildren(option('', 'Linh động trong ca (Chưa chốt giờ)'));
            message.className = 'appointment-availability';
            if (!branchId || !date || !session) { message.textContent = 'Chọn chi nhánh, ngày và buổi để xem khả năng tiếp nhận.'; return; }
            message.textContent = 'Đang kiểm tra khả năng tiếp nhận…';
            const exclude = editing ? `&excludeAppointmentId=${encodeURIComponent(id)}` : '';
            const result = await request(`/availability?branchId=${encodeURIComponent(branchId)}&date=${date}&sessionPeriod=${session}${exclude}`);
            if (token !== availabilitySeq) return;
            if (!result.available) { message.textContent = result.reason || 'Buổi khám không còn chỗ.'; message.classList.add('is-error'); return; }
            const preservesRequested = Boolean(editing && current?.isDoctorRequested && current?.doctorId && result.doctors.some(d => d.id === current.doctorId));
            if (notice) {
                const span = notice.querySelector('span');
                if (span) {
                    span.textContent = preservesRequested
                        ? `BS. ${current.doctorName || 'Bác sĩ yêu cầu'} (Khách đặt đích danh)`
                        : 'Tự động phân bổ bác sĩ (Mô hình thác nước)';
                }
            }
            available = true; button.disabled = false;
            message.textContent = `Buổi khám còn ${result.remainingBranch} chỗ. Hệ thống tự động điều phối bác sĩ theo mô hình thác nước.`;
            if (editing && current?.isDoctorRequested && current?.doctorId && !preservesRequested)
                message.textContent += ' Bác sĩ yêu cầu cũ không trực ca này, sẽ chuyển sang tự động phân bổ.';
            message.classList.add('is-success');
            updateRecommendation();
            await loadSlots(token);
        }

        $('branchId').addEventListener('change', () => {
            ++patientSeq; $('profileId').replaceChildren(option('', 'Chọn khách hàng từ danh sách'));
            loadFormSessionWindows().catch(() => {});
            loadSessionOverview().catch(e => error(e.message));
            availability().catch(e => error(e.message));
            if (!editing) findPatient().catch(e => error(e.message));
        });
        $('appointmentDate').addEventListener('change', () => {
            loadSessionOverview().catch(e => error(e.message));
            availability().catch(e => error(e.message));
        });
        $('preferredSession').addEventListener('change', () => {
            availability().catch(e => error(e.message));
        });
        $('serviceId').addEventListener('change', () => {
            if (available) loadSlots(availabilitySeq).catch(e => error(e.message));
        });

        await loadFormSessionWindows();
        if (!editing && !new URLSearchParams(location.search).get('query') && $('branchId').value) {
            findPatient().catch(() => {});
        }
        if (editing) {
            await loadSessionOverview();
            await availability();
        } else if ($('branchId').value && $('appointmentDate').value) {
            await loadSessionOverview();
        }

        form.addEventListener('submit', async event => {
            event.preventDefault(); clearError(); if (!form.reportValidity() || !available) return;
            const button = $('submitAppointment'); button.disabled = true;
            const payload = {date: $('appointmentDate').value, session: $('preferredSession').value,
                expectedTime: $('slotTime').value || null,
                doctorId: (editing && current?.isDoctorRequested && current?.doctorId && $('doctorAutoNotice')?.textContent.includes('đích danh')) ? current.doctorId : null,
                serviceId: $('serviceId').value ? Number($('serviceId').value) : null,
                symptoms: $('symptoms').value.trim() || null};
            try {
                const saved = editing ? await request(`/${id}`, {method: 'PUT', body: JSON.stringify({...payload, reason: $('updateReason').value.trim()})})
                    : await request('', {method: 'POST', body: JSON.stringify({...payload,
                        branchId: Number($('branchId').value), profileId: Number($('profileId').value)})});
                location.href = `/reception/appointments/${saved.id}?saved=${editing ? 'updated' : 'created'}`;
            } catch (e) {
                error(e.message);
                button.disabled = !available;
                if (available && /khung giờ|trùng|khe trống|đã được đặt/i.test(e.message || '')) {
                    availability().catch(() => {});
                }
            }
        });
    }

    function setSelect(select, entries, placeholder, label) {
        select.replaceChildren(option('', placeholder));
        entries.forEach(entry => select.appendChild(option(entry.id, label(entry))));
    }

    async function detailPage() {
        const id = $('appointmentDetail').dataset.appointmentId;
        const detail = await request(`/${id}`), a = detail.appointment;
        $('appointmentCode').textContent = a.code;
        const saved = new URLSearchParams(location.search).get('saved');
        if (saved) { $('successMessage').textContent = saved === 'confirmed' ? 'Đã xác nhận lịch hẹn.'
            : saved === 'cancelled' ? 'Đã hủy lịch hẹn.' : saved === 'updated' ? 'Đã lưu thay đổi.' : 'Đã tạo lịch hẹn.';
            $('successMessage').hidden = false; }
        $('doctorWarning').hidden = !a.doctorUnavailable;
        if (a.conflictNotes) {
            if (a.status === 'CHECKED_IN') {
                $('doctorWarning').className = 'alert alert-info d-flex align-items-center justify-content-between mb-3';
                $('doctorWarning').innerHTML = `<div><strong><i class="bi bi-info-circle-fill me-1"></i> Lưu ý điều phối:</strong> ${escapeHtml(a.conflictNotes)}</div> <a href="/reception/dispatch?branchId=${a.branchId || ''}" class="btn btn-sm btn-primary ms-3 text-nowrap"><i class="bi bi-diagram-3 me-1"></i>Đến Bàn điều phối ghế nha</a>`;
                $('doctorWarning').hidden = false;
            } else if (a.status === 'PENDING' || a.status === 'CONFIRMED') {
                $('doctorWarning').className = 'alert alert-warning mb-3';
                $('doctorWarning').innerHTML = `<span class="badge bg-warning text-dark me-2">NEEDS_REASSIGNMENT</span><strong><i class="bi bi-exclamation-triangle-fill me-1"></i> Cần điều phối lại:</strong> ${escapeHtml(a.conflictNotes)}. <a href="/reception/appointments/${id}/edit" class="alert-link ms-2">Đổi bác sĩ / Đề xuất dời lịch</a>`;
                $('doctorWarning').hidden = false;
            } else {
                $('doctorWarning').hidden = true;
            }
        }
        const facts = [
            ['Mã lịch', a.code + (a.code.startsWith('TK') ? ' (Lịch tái khám sau điều trị - FT18)' : '')],
            ['Bệnh nhân', `${a.patientName} (${a.patientCode})`],
            ['Số điện thoại', a.patientPhone], ['Chi nhánh', a.branchName], ['Ngày khám', dateLabel(a.date)],
            ['Buổi khám', sessionName[a.session] || a.session], ['Giờ hẹn', a.expectedTime ? a.expectedTime.slice(0, 5) : 'Chưa chốt giờ'],
            ['Thời lượng dự kiến', a.durationMinutes ? `${a.durationMinutes} phút` : 'Chưa rõ'],
            ['Bác sĩ yêu cầu', a.doctorName || 'Không yêu cầu đích danh'],
            ['Dịch vụ quan tâm', a.serviceName || (a.code.startsWith('TK') ? 'Tái khám theo dõi chuyên khoa' : 'Chưa chọn')],
            [a.code.startsWith('TK') ? 'Nội dung dặn dò tái khám' : 'Tình trạng ban đầu', a.symptoms || 'Chưa khai báo'],
            ['Nguồn', a.code.startsWith('TK') ? 'Bác sĩ hẹn tái khám (FT18)' : (a.source === 'ONLINE' ? 'Trực tuyến (Portal)' : 'Lễ tân')],
            ['Trạng thái', statusName[a.status] || a.status],
            ['Số lần đổi lịch', String(a.rescheduleCount)], ['Lý do hủy', a.cancelReason || '—']];
        if (a.conflictNotes) {
            facts.splice(4, 0, ['Cảnh báo xung đột', a.conflictNotes]);
        }
        $('appointmentFacts').replaceChildren();
        facts.forEach(([name, value]) => {
            const box = document.createElement('div'), label = document.createElement('span'), content = document.createElement('strong');
            label.textContent = name; content.textContent = value; box.append(label, content); $('appointmentFacts').appendChild(box);
        });

        // Timeline rendering for Appointment History (Replaces ugly raw database strings)
        const history = $('appointmentHistory');
        history.replaceChildren();
        if (!detail.history || !detail.history.length) {
            const empty = document.createElement('li');
            empty.className = 'text-muted small py-2';
            empty.textContent = 'Chưa có lịch sử thay đổi.';
            history.appendChild(empty);
        } else {
            const actionInfo = {
                CREATE: { label: 'Tạo lịch hẹn', badge: 'bg-primary-subtle text-primary border-primary-subtle', icon: 'bi-calendar-plus' },
                UPDATE: { label: 'Cập nhật lịch', badge: 'bg-info-subtle text-info border-info-subtle', icon: 'bi-pencil-square' },
                RESCHEDULE: { label: 'Đổi ngày / buổi khám', badge: 'bg-warning-subtle text-warning border-warning-subtle', icon: 'bi-arrow-repeat' },
                CONFIRM: { label: 'Lễ tân xác nhận', badge: 'bg-success-subtle text-success border-success-subtle', icon: 'bi-check-circle' },
                CANCEL: { label: 'Hủy lịch hẹn', badge: 'bg-danger-subtle text-danger border-danger-subtle', icon: 'bi-x-circle' },
                COMPLETE: { label: 'Hoàn tất lượt khám', badge: 'bg-info-subtle text-info border-info-subtle', icon: 'bi-check2-all' }
                ,CHECK_IN: { label: 'Bệnh nhân đã đến', badge: 'bg-info-subtle text-info border-info-subtle', icon: 'bi-person-check' }
                ,NO_SHOW: { label: 'Bệnh nhân không đến', badge: 'bg-danger-subtle text-danger border-danger-subtle', icon: 'bi-person-x' }
                ,REVERT_CHECK_IN: { label: 'Hoàn tác tiếp đón', badge: 'bg-warning-subtle text-warning border-warning-subtle', icon: 'bi-arrow-counterclockwise' }
            };

            detail.history.forEach((h, idx) => {
                const item = document.createElement('li');
                item.className = 'timeline-entry mb-3';
                item.style.listStyle = 'none';

                const act = actionInfo[h.action] || { label: h.action, badge: 'bg-secondary-subtle text-secondary border', icon: 'bi-clock-history' };
                const snap = formatSnapshot(h.newValue);

                let snapText = '';
                if (snap) {
                    snapText = `<div class="small mt-1 text-secondary">
                        <span><i class="bi bi-calendar3 me-1"></i>Ngày hẹn: <strong>${escapeHtml(snap.date)}</strong> (${escapeHtml(snap.session)})${snap.timeText ? ' · ' + escapeHtml(snap.timeText) : ''}</span>
                        <span class="mx-1.5 text-muted">·</span>
                        <span><i class="bi bi-person-badge me-1"></i>${escapeHtml(snap.doctorText)}</span>
                        ${snap.statusText ? `<span class="mx-1.5 text-muted">·</span><span class="badge bg-light text-dark border">${escapeHtml(snap.statusText)}</span>` : ''}
                    </div>`;
                } else if (h.newValue) {
                    snapText = `<div class="small mt-1 text-muted">${escapeHtml(h.newValue)}</div>`;
                }

                let reasonText = '';
                if (h.reason) {
                    reasonText = `<div class="small text-muted fst-italic mt-1 ps-2 border-start border-2 border-primary-subtle">
                        <i class="bi bi-chat-quote me-1"></i>${escapeHtml(h.reason)}
                    </div>`;
                }

                item.innerHTML = `
                    <div class="d-flex align-items-center gap-2">
                        <span class="badge ${act.badge} py-1 px-2 fw-semibold">
                            <i class="bi ${act.icon} me-1"></i>${escapeHtml(act.label)}
                        </span>
                        <span class="text-muted small fw-medium">${h.createdAt ? escapeHtml(h.createdAt.replace('T', ' ').slice(0, 16)) : `Lần #${idx + 1}`}</span>
                    </div>
                    ${snapText}
                    ${reasonText}
                `;
                history.appendChild(item);
            });
        }

        if (a.status === 'CHECKED_IN') {
            const checkedInActions = $('checkedInActions');
            if (checkedInActions) {
                checkedInActions.hidden = false;
                const dLink = $('dispatchLink');
                if (dLink) dLink.href = `/reception/dispatch?branchId=${a.branchId || ''}`;
                const rBranch = $('revertBranchId');
                if (rBranch) rBranch.value = a.branchId || '';
                const rForm = $('revertCheckInForm');
                if (rForm) {
                    rForm.action = `/reception/appointments/${id}/revert`;
                    rForm.onsubmit = () => confirm('Bạn có chắc chắn muốn hoàn tác tiếp đón cho bệnh nhân này? Lịch hẹn sẽ quay về trạng thái Đã xác nhận và lượt khám chờ sẽ bị hủy.');
                }
            }
            return;
        }
        if (a.status !== 'PENDING' && a.status !== 'CONFIRMED') return;
        $('appointmentActions').hidden = false; $('editLink').href = `/reception/appointments/${id}/edit`;
        if (a.status === 'CONFIRMED') {
            const cLink = $('checkInDirectLink');
            if (cLink) {
                cLink.hidden = false;
                const params = new URLSearchParams({branchId: String(a.branchId || ''), appointmentId: String(a.id)});
                cLink.href = `/reception/check-in?${params}`;
            }
        }
        if (a.status === 'PENDING') $('confirmButton').hidden = false;
        $('confirmButton').addEventListener('click', async () => {
            $('confirmBox').hidden = !$('confirmBox').hidden; $('cancelForm').hidden = true;
            if ($('confirmBox').hidden) return;
            $('confirmSubmit').disabled = true;
            const note = $('confirmWaterfallNote');
            try {
                const result = await request(`/availability?branchId=${a.branchId}&date=${a.date}&sessionPeriod=${a.session}&excludeAppointmentId=${id}`);
                if (!result.available) {
                    error(result.reason || 'Buổi đã đầy.');
                } else {
                    if (note) {
                        const keepsRequested = Boolean(a.isDoctorRequested && a.doctorId && result.doctors.some(d => d.id === a.doctorId));
                        note.textContent = keepsRequested
                            ? `Xác nhận giữ bác sĩ khách yêu cầu (${a.doctorName || ''}). Buổi khám còn ${result.remainingBranch} lượt tiếp nhận.`
                            : `Xác nhận lịch hẹn vào luồng điều phối tự động (Mô hình thác nước). Buổi khám còn ${result.remainingBranch} lượt tiếp nhận.`;
                    }
                    $('confirmSubmit').disabled = false;
                }
            } catch (e) { error(e.message); }
        });
        $('confirmSubmit').addEventListener('click', async () => { clearError(); try {
            await request(`/${id}/confirm`, {method: 'POST', body: JSON.stringify({doctorId: (a.isDoctorRequested && a.doctorId) ? a.doctorId : null})});
            location.href = `/reception/appointments/${id}?saved=confirmed`;
        } catch (e) { error(e.message); } });
        $('cancelButton').addEventListener('click', () => { $('cancelForm').hidden = !$('cancelForm').hidden; $('confirmBox').hidden = true; });
        $('cancelForm').addEventListener('submit', async event => { event.preventDefault(); clearError();
            const reason = $('cancelReason').value, note = $('cancelNote').value.trim();
            if (!reason || reason === 'Khác' && !note) { error('Vui lòng chọn hoặc ghi rõ lý do hủy.'); return; }
            try { await request(`/${id}/cancel`, {method: 'POST', body: JSON.stringify({reasonCode: reason, note: note || null})});
                location.href = `/reception/appointments/${id}?saved=cancelled`;
            } catch (e) { error(e.message); } });
    }

    async function noShowsPage() {
        const options = await request('/options'), branch = $('filterBranch'); branches(branch, options, true);
        async function load() {
            const list = await request(`/no-shows${branch.value ? '?branchId=' + encodeURIComponent(branch.value) : ''}`);
            const rows = $('noShowRows'); rows.replaceChildren();
            if (!list.length) { const row = document.createElement('tr'); cell(row, 'Không có khách không đến trong 7 ngày gần đây.').colSpan = 6; rows.appendChild(row); return; }
            list.forEach(a => { const row = document.createElement('tr'); cell(row, `${dateLabel(a.date)} · ${sessionName[a.session] || a.session} · ${a.expectedTime ? a.expectedTime.slice(0, 5) : 'Chưa chốt giờ'}`);
                cell(row, a.code); cell(row, a.patientName); cell(row, a.patientPhone); cell(row, a.branchName);
                detailLink(a, cell(row)); rows.appendChild(row); });
        }
        branch.addEventListener('change', () => load().catch(e => error(e.message))); await load();
    }

    const task = $('appointmentRows') ? dashboardPage() : $('calendarGrid') ? calendarPage()
        : $('appointmentForm') ? formPage() : $('appointmentDetail') ? detailPage()
        : $('noShowRows') ? noShowsPage() : Promise.resolve();
    task.catch(e => error(e.message));
})();
