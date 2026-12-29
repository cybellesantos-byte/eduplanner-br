document.addEventListener("DOMContentLoaded", () => {
    const sidebar = document.getElementById("sidebar");
    const overlay = document.getElementById("sidebarOverlay");
    const mobileMenu = document.getElementById("mobileMenu");

    function toggleSidebar() {
        sidebar.classList.toggle("open");
        overlay.classList.toggle("active");
        mobileMenu?.setAttribute("aria-expanded", String(sidebar.classList.contains("open")));
    }

    document.addEventListener("keydown", (e) => {
        if (e.key === "Escape" && sidebar.classList.contains("open")) {
            toggleSidebar();
        }
    });

    mobileMenu?.addEventListener("click", toggleSidebar);
    overlay?.addEventListener("click", toggleSidebar);

    document.querySelectorAll(".sidebar .nav-item").forEach((item) => {
        item.addEventListener("click", () => {
            if (window.innerWidth <= 900) {
                sidebar.classList.remove("open");
                overlay.classList.remove("active");
            }
        });
    });

    const daysContainer = document.getElementById("calendarDays");
    const monthLabel = document.getElementById("calendarMonth");
    const previousButton = document.getElementById("prevMonth");
    const nextButton = document.getElementById("nextMonth");

    if (!daysContainer || !monthLabel) return;

    const monthNames = [
        "janeiro", "fevereiro", "março", "abril", "maio", "junho",
        "julho", "agosto", "setembro", "outubro", "novembro", "dezembro"
    ];

    let currentDate = new Date();

    function renderCalendar() {
        const year = currentDate.getFullYear();
        const month = currentDate.getMonth();

        monthLabel.textContent = `${monthNames[month]} ${year}`;

        const firstDay = new Date(year, month, 1).getDay();
        const lastDate = new Date(year, month + 1, 0).getDate();
        const previousLastDate = new Date(year, month, 0).getDate();

        const today = new Date();

        daysContainer.innerHTML = "";

        for (let i = firstDay - 1; i >= 0; i--) {
            const day = document.createElement("span");
            day.className = "calendar-day muted";
            day.textContent = previousLastDate - i;
            daysContainer.appendChild(day);
        }

        for (let dayNumber = 1; dayNumber <= lastDate; dayNumber++) {
            const day = document.createElement("span");
            day.className = "calendar-day";
            day.textContent = dayNumber;

            if (
                dayNumber === today.getDate() &&
                month === today.getMonth() &&
                year === today.getFullYear()
            ) {
                day.classList.add("today");
            }

            daysContainer.appendChild(day);
        }

        const totalCells = Math.ceil(daysContainer.children.length / 7) * 7;

        for (let i = daysContainer.children.length; i < totalCells; i++) {
            const day = document.createElement("span");
            day.className = "calendar-day muted";
            day.textContent = i - (firstDay + lastDate) + 1;
            daysContainer.appendChild(day);
        }
    }

    previousButton?.addEventListener("click", () => {
        currentDate.setMonth(currentDate.getMonth() - 1);
        renderCalendar();
    });

    nextButton?.addEventListener("click", () => {
        currentDate.setMonth(currentDate.getMonth() + 1);
        renderCalendar();
    });

    renderCalendar();
});
