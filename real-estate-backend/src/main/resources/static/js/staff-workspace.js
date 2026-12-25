(() => {
    const workspace = document.querySelector('.staff-workspace');
    if (!workspace) return;
    if (window.matchMedia('(max-width: 991px)').matches) {
        document.querySelector('.sidebar .nav-link-custom.active')?.scrollIntoView({ block: 'nearest', inline: 'center' });
    }

    const showError = (form, message) => {
        const error = form.querySelector('.staff-validation');
        error.textContent = message;
        error.hidden = !message;
    };

    const ownFilter = workspace.querySelector('[data-own-filter]');
    ownFilter?.addEventListener('change', () => {
        workspace.querySelectorAll('.staff-timetable td').forEach(cell => {
            const people = cell.querySelectorAll('.staff-assignee');
            people.forEach(person => { person.hidden = ownFilter.checked && person.dataset.own !== 'true'; });
            const hasOwn = [...people].some(person => person.dataset.own === 'true');
            cell.querySelector('.staff-no-own').hidden = !ownFilter.checked || hasOwn;
            const empty = cell.querySelector('.staff-unassigned');
            if (empty) empty.hidden = ownFilter.checked;
        });
    });

    const assignment = workspace.querySelector('[data-assignment-form]');
    if (assignment) {
        const from = assignment.elements.from;
        const to = assignment.elements.to;
        const dateValue = input => Date.parse(`${input.value}T00:00:00Z`);
        const selected = name => [...assignment.querySelectorAll(`input[name="${name}"]:checked`)];
        const update = () => {
            showError(assignment, '');
            const days = selected('days').map(input => Number(input.value));
            const shifts = selected('shifts').length;
            const start = dateValue(from);
            const end = dateValue(to);
            let count = 0;
            if (Number.isFinite(start) && Number.isFinite(end) && end >= start && end - start <= 365 * 86400000) {
                for (let day = start; day <= end; day += 86400000) {
                    if (days.includes(new Date(day).getUTCDay() || 7)) count += shifts;
                }
            }
            assignment.querySelector('[data-assignment-summary]').textContent = `${count} ca được chọn · Chưa lưu thay đổi`;
            return count;
        };
        assignment.querySelectorAll('[data-days]').forEach(button => {
            button.addEventListener('click', () => {
                const days = button.dataset.days.split(',');
                assignment.querySelectorAll('input[name="days"]').forEach(input => { input.checked = days.includes(input.value); });
                update();
            });
        });
        assignment.addEventListener('input', update);
        assignment.addEventListener('change', update);
        assignment.addEventListener('submit', event => {
            let message = '';
            if (dateValue(to) < dateValue(from)) message = 'Ngày kết thúc phải bằng hoặc sau ngày bắt đầu.';
            else if (dateValue(to) - dateValue(from) > 365 * 86400000) message = 'Chọn khoảng thời gian tối đa 366 ngày.';
            else if (!selected('days').length || !selected('shifts').length) message = 'Chọn ít nhất một thứ và một ca làm việc.';
            else if (!update()) message = 'Không có ca phù hợp. Kiểm tra lại khoảng ngày và các thứ đã chọn.';
            if (message) {
                event.preventDefault();
                showError(assignment, message);
                const error = assignment.querySelector('.staff-validation');
                error.setAttribute('tabindex', '-1');
                error.focus();
            }
        });
        update();
    }

    workspace.querySelector('[data-week-action]')?.addEventListener('submit', event => {
        const empty = event.submitter?.value === 'true';
        const date = event.currentTarget.elements.week.value.split('-').reverse().join('/');
        const message = empty
            ? `Để trống toàn bộ tuần bắt đầu ${date}? Các phân công sẽ bị gỡ và tuần này không tự kế thừa lịch cũ.`
            : `Thay thế toàn bộ lịch tuần bắt đầu ${date} bằng lịch tuần trước?`;
        if (!window.confirm(message)) event.preventDefault();
    });

    const configuration = workspace.querySelector('[data-shift-configuration]');
    configuration?.addEventListener('input', () => showError(configuration, ''));
    configuration?.addEventListener('submit', event => {
        const fields = configuration.elements;
        if (!(fields.firstStart.value < fields.firstEnd.value
            && fields.firstEnd.value <= fields.secondStart.value
            && fields.secondStart.value < fields.secondEnd.value)) {
            event.preventDefault();
            showError(configuration, 'Giờ bắt đầu phải trước giờ kết thúc; ca 2 không được chồng ca 1.');
        }
    });

    // Disable after submission data has been collected, preserving named submit buttons.
    workspace.querySelector('[data-confirm-assignment]')?.addEventListener('submit', event => {
        const button = event.submitter;
        if (!button) return;
        if (button.dataset.submitted) { event.preventDefault(); return; }
        button.dataset.submitted = 'true';
        button.setAttribute('aria-disabled', 'true');
        button.textContent = 'Đang lưu phân công…';
    });
})();
