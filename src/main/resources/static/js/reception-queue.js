(() => {
let refreshTimer;

function initialiseQueue() {
    const content = document.getElementById('reception-content-area');
    if (!content || content.dataset.queueInitialised === 'true') return;
    content.dataset.queueInitialised = 'true';
    let board = document.getElementById('queueRows');
    const filter = document.getElementById('doctorFilter');
    const branch = document.getElementById('queueConfig')?.textContent.trim();
    const modalEl = document.getElementById('queueActionModal');
    const formEl = document.getElementById('queueActionForm');
    const titleEl = document.getElementById('queueActionModalLabel');
    const subtitleEl = document.getElementById('queueActionModalSubtitle');
    const patientNameEl = document.getElementById('modalActionPatientName');
    const visitCodeEl = document.getElementById('modalActionVisitCode');
    const ticketNoEl = document.getElementById('modalActionTicketNumber');
    const presetsContainer = document.getElementById('queuePresetOptions');
    const reasonInput = document.getElementById('queueActionReasonInput');
    const submitBtn = document.getElementById('modalActionSubmitBtn');

    if (!board || !branch) return;

    const PRESETS = {
        'PAUSE': {
            title: 'Tạm dừng số khám',
            subtitle: 'Bệnh nhân tạm vắng mặt; chọn lý do để lưu vết và đưa vào cột Tạm dừng.',
            btnText: 'Xác nhận tạm dừng',
            btnClass: 'btn-secondary',
            options: [
                'Bệnh nhân có việc ra ngoài tạm thời',
                'Chờ người nhà đến đón bệnh nhân',
                'Bệnh nhân cần đi vệ sinh hoặc nghỉ ngơi',
                'Bác sĩ yêu cầu tạm dừng ca khám'
            ]
        },
        'EMERGENCY': {
            title: '🚨 Báo cấp cứu tới bàn bác sĩ',
            subtitle: 'Đánh dấu ca cấp cứu ưu tiên hàng đầu và gửi cảnh báo ngay tới bàn phụ trách (không tự ngắt ca bác sĩ đang khám).',
            btnText: 'Xác nhận báo cấp cứu',
            btnClass: 'btn-danger',
            options: [
                'Ca cấp cứu đau răng cấp tính cần xử lý ngay',
                'Chấn thương vùng hàm mặt chảy máu nhiều',
                'Đau nhức dữ dội không thể chờ đợi',
                'Viêm tủy cấp tính sưng đau hàm'
            ]
        }
    };

    function showRecallToast(msg) {
        const toastEl = document.getElementById('queueRecallToast');
        const msgEl = document.getElementById('queueRecallToastMsg');
        if (msgEl) msgEl.innerHTML = `<i class="bi bi-megaphone-fill me-2"></i> <span>${msg}</span>`;
        if (toastEl && window.bootstrap?.Toast) {
            const toast = window.bootstrap.Toast.getOrCreateInstance(toastEl, { delay: 3500 });
            toast.show();
        }
    }

    function bindRecallActions() {
    }

    function bindQueueActions() {
        bindRecallActions();
        document.querySelectorAll('.btn-queue-action').forEach(btn => {
            btn.onclick = (e) => {
                e.preventDefault();
                const ticketId = btn.dataset.ticketId;
                const action = btn.dataset.action;
                const patientName = btn.dataset.patientName || 'Bệnh nhân';
                const ticketNo = btn.dataset.displayNumber || '--';
                const visitCode = btn.dataset.visitCode || '';

                if (!ticketId || !action || !modalEl) return;

                const config = PRESETS[action] || {
                    title: 'Thao tác số khám',
                    subtitle: 'Ghi nhận lý do điều phối.',
                    btnText: 'Xác nhận',
                    btnClass: 'btn-primary',
                    options: ['Yêu cầu điều phối chuyên môn phòng khám']
                };

                // Update modal elements
                if (titleEl) titleEl.innerHTML = `<i class="bi bi-gear-fill text-primary me-1"></i> ${config.title}`;
                if (subtitleEl) subtitleEl.textContent = config.subtitle;
                if (patientNameEl) patientNameEl.textContent = patientName;
                if (visitCodeEl) visitCodeEl.textContent = `Mã khám: ${visitCode}`;
                if (ticketNoEl) ticketNoEl.textContent = ticketNo;

                if (submitBtn) {
                    submitBtn.textContent = config.btnText;
                    submitBtn.className = `btn btn-sm fw-bold px-3 ${config.btnClass}`;
                }

                // Setup presets
                if (presetsContainer) {
                    presetsContainer.innerHTML = '';
                    config.options.forEach((optText, idx) => {
                        const optDiv = document.createElement('label');
                        optDiv.className = 'd-flex align-items-center gap-2 p-2 border rounded-2 bg-light cursor-pointer small';
                        optDiv.style.cursor = 'pointer';
                        optDiv.innerHTML = `
                            <input type="radio" name="presetReasonRadio" class="form-check-input mt-0" value="${optText}" ${idx === 0 ? 'checked' : ''}>
                            <span>${optText}</span>
                        `;
                        optDiv.querySelector('input').addEventListener('change', () => {
                            if (reasonInput) reasonInput.value = optText;
                        });
                        presetsContainer.appendChild(optDiv);
                    });
                }

                if (reasonInput) {
                    reasonInput.value = config.options[0] || '';
                }

                if (formEl) {
                    formEl.action = `/reception/queue/${ticketId}/${action}`;
                }

                if (window.bootstrap?.Modal) {
                    const modal = window.bootstrap.Modal.getOrCreateInstance(modalEl);
                    modal.show();
                }
            };
        });
    }

    const searchInput = document.getElementById('queueSearchInput');
    const priorityBtns = document.querySelectorAll('[data-queue-priority]');
    let activePriorityFilter = 'ALL';

    function normalizeText(str) {
        return (str || '').toString().toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g, '').replace(/đ/g, 'd').trim();
    }

    function applyFilter() {
        const docVal = filter ? filter.value : '';
        const query = normalizeText(searchInput ? searchInput.value : '');
        board.querySelectorAll('.queue-doctor-section[data-doctor]').forEach(sec => {
            sec.hidden = Boolean(docVal) && sec.dataset.doctor !== docVal;
        });
        board.querySelectorAll('.queue-card').forEach(card => {
            const matchDoc = !docVal || card.dataset.doctor === docVal;
            const matchPri = activePriorityFilter !== 'PRIORITY' || card.dataset.priority === 'true';
            const matchSearch = !query || normalizeText(card.dataset.search || card.textContent).includes(query);
            card.hidden = !(matchDoc && matchPri && matchSearch);
        });
    }

    if (filter) {
        filter.addEventListener('change', applyFilter);
    }
    if (searchInput) {
        searchInput.addEventListener('input', applyFilter);
    }
    priorityBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            activePriorityFilter = btn.dataset.queuePriority || 'ALL';
            priorityBtns.forEach(b => b.classList.toggle('active', b === btn));
            applyFilter();
        });
    });

    function updateQueueViews() {
        const btnTable = document.getElementById('btnViewQueueTable');
        const isTable = btnTable && btnTable.classList.contains('active');
        const tableSec = document.getElementById('viewQueueTableSection');
        const kanbanSec = document.getElementById('viewQueueKanbanSection');
        if (tableSec && kanbanSec) {
            tableSec.style.display = isTable ? '' : 'none';
            kanbanSec.style.display = isTable ? 'none' : '';
        }
    }

    const btnTable = document.getElementById('btnViewQueueTable');
    const btnKanban = document.getElementById('btnViewQueueKanban');
    if (btnTable && btnKanban) {
        btnTable.addEventListener('click', () => {
            btnTable.classList.add('btn-primary', 'active');
            btnTable.classList.remove('btn-outline-secondary');
            btnKanban.classList.remove('btn-primary', 'active');
            btnKanban.classList.add('btn-outline-secondary');
            updateQueueViews();
        });
        btnKanban.addEventListener('click', () => {
            btnKanban.classList.add('btn-primary', 'active');
            btnKanban.classList.remove('btn-outline-secondary');
            btnTable.classList.remove('btn-primary', 'active');
            btnTable.classList.add('btn-outline-secondary');
            updateQueueViews();
        });
    }

    bindQueueActions();
    updateQueueViews();
    if (window.ReceptionUI) window.ReceptionUI.updateWaitTimers();

    async function refresh() {
        if (board.querySelector('details[open]') || board.contains(document.activeElement) || document.querySelector('.modal.show')) {
            return;
        }
        try {
            const response = await fetch('/reception/queue/rows?branchId=' + encodeURIComponent(branch), {cache: 'no-store'});
            if (!response.ok) return;
            const html = await response.text();
            const parsed = new DOMParser().parseFromString(html, 'text/html');
            const fresh = parsed.getElementById('queueRows');
            if (fresh) {
                board.replaceWith(fresh);
                board = fresh;
                applyFilter();
                bindQueueActions();
                updateQueueViews();
                if (window.ReceptionUI) window.ReceptionUI.updateWaitTimers();
            }
        } catch (_) {
            return;
        }
    }

    refreshTimer = window.setInterval(refresh, 5000);
    if (window.SockJS && window.Stomp && branch) {
        try {
            const sock = new window.SockJS('/ws-chat');
            const stomp = window.Stomp.over(sock);
            stomp.debug = null;
            stomp.connect({}, () => {
                stomp.subscribe(`/topic/queue/branch/${branch}`, () => refresh());
            }, () => {});
        } catch (_) {}
    }
}

function cleanupQueue() {
    if (refreshTimer) {
        window.clearInterval(refreshTimer);
        refreshTimer = null;
    }
}

if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', initialiseQueue, {once: true});
else initialiseQueue();
document.addEventListener('reception:content-loaded', initialiseQueue);
document.addEventListener('reception:content-will-change', cleanupQueue);
})();
