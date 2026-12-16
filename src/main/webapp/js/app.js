/* ============================================================
   Библиотека им. Ф. М. Достоевского
   Логика интерфейса: запросы к Java API и обновление страницы.
   ============================================================ */

"use strict";

const state = {
    staff: null,
    currentView: "dashboard",
    loanFilter: "active",
    books: [],
    bookOptions: [],
    readers: [],
    loans: [],
    currentLoanForReturn: null,
    halls: null
};

const $ = (id) => document.getElementById(id);

/* ============================================================
   Работа с API
   ============================================================ */

async function api(path, options = {}) {
    const config = {
        method: options.method || "GET",
        headers: {}
    };

    if (options.body !== undefined) {
        config.headers["Content-Type"] = "application/json";
        config.body = JSON.stringify(options.body);
    }

    let response;
    try {
        response = await fetch(path, config);
    } catch {
        throw new Error("Не удалось связаться с сервером. Проверьте, запущен ли Tomcat.");
    }

    const text = await response.text();
    let data = null;

    if (text) {
        try {
            data = JSON.parse(text);
        } catch {
            data = null;
        }
    }

    if (!response.ok) {
        if (response.status === 401 && !options.skipAuthHandling) {
            showLogin();
        }

        const message = data && data.error
            ? data.error
            : "Не удалось выполнить запрос. Код ответа: " + response.status;

        throw new Error(message);
    }

    return data;
}

/* ============================================================
   Вход, выход и сессия
   ============================================================ */

async function checkSession() {
    try {
        const staff = await api("api/me", { skipAuthHandling: true });
        state.staff = staff;
        showApp();
    } catch {
        showLogin();
    }
}

async function handleLogin(event) {
    event.preventDefault();

    const loginError = $("loginError");
    loginError.hidden = true;

    const login = $("loginInput").value.trim();
    const password = $("passwordInput").value;

    if (!login || !password) {
        loginError.textContent = "Введите логин и пароль.";
        loginError.hidden = false;
        return;
    }

    const loginButton = $("loginButton");
    loginButton.disabled = true;

    try {
        const result = await api("api/login", {
            method: "POST",
            body: { login, password },
            skipAuthHandling: true
        });

        state.staff = result.staff;
        $("passwordInput").value = "";
        showApp();

    } catch (error) {
        loginError.textContent = error.message;
        loginError.hidden = false;
        $("passwordInput").focus();
        $("passwordInput").select();
    } finally {
        loginButton.disabled = false;
    }
}

async function handleLogout() {
    try {
        await api("api/logout", { method: "POST", skipAuthHandling: true });
    } catch {
        // Даже если запрос не прошёл, показываем экран входа.
    }
    showLogin();
}

function showLogin() {
    state.staff = null;
    state.books = [];
    state.bookOptions = [];
    state.readers = [];
    state.loans = [];
    state.currentLoanForReturn = null;
    state.halls = null;
    state.loanFilter = "active";

    document.querySelectorAll("[data-loan-filter]").forEach((tab) => {
        const isActive = tab.dataset.loanFilter === "active";
        tab.classList.toggle("is-active", isActive);
        tab.setAttribute("aria-selected", String(isActive));
    });

    closeAllModals();
    $("loginScreen").hidden = false;
    $("appScreen").hidden = true;
    $("loginError").hidden = true;
    $("globalError").hidden = true;
    $("loginForm").reset();
    $("passwordInput").value = "";
    $("bookSearchInput").value = "";
    $("bookReaderFilter").value = "";
    $("loanReaderFilter").value = "";
    $("loanBookFilter").value = "";
    $("booksCountLabel").textContent = "0";
    $("loansCountLabel").textContent = "0";
    document.body.classList.remove("modal-open");
    document.title = "Вход — Библиотека им. Ф. М. Достоевского";

    setTimeout(() => $("loginInput").focus(), 50);
}

function showApp() {
    if (!state.staff) {
        showLogin();
        return;
    }

    $("loginScreen").hidden = true;
    $("appScreen").hidden = false;

    $("userName").textContent = state.staff.fullName;
    $("userPosition").textContent = state.staff.position || "Сотрудник библиотеки";

    showCurrentDate();
    document.title = "Библиотека им. Ф. М. Достоевского";

    switchView("dashboard");
}

function showCurrentDate() {
    const date = new Date().toLocaleDateString("ru-RU", {
        weekday: "long",
        day: "numeric",
        month: "long",
        year: "numeric"
    });

    $("currentDate").textContent = capitalize(date);
}

/* ============================================================
   Навигация по разделам
   ============================================================ */

function switchView(view) {
    state.currentView = view;

    document.querySelectorAll(".nav-link").forEach((link) => {
        link.classList.toggle("is-active", link.dataset.view === view);
    });

    document.querySelectorAll(".view").forEach((section) => {
        section.hidden = section.id !== "view-" + view;
    });

    const titles = {
        dashboard: "Главная",
        books: "Каталог",
        readers: "Читатели",
        loans: "Выдачи"
    };

    $("pageTitle").textContent = titles[view] || "Главная";
    clearGlobalError();

    if (view === "dashboard") {
        loadDashboard();
    } else if (view === "books") {
        loadBooks();
    } else if (view === "readers") {
        loadReaders();
    } else if (view === "loans") {
        loadLoans(state.loanFilter);
    }
}

function refreshCurrentView() {
    clearGlobalError();

    if (state.currentView === "dashboard") {
        loadDashboard();
    } else if (state.currentView === "books") {
        loadBooks();
    } else if (state.currentView === "readers") {
        loadReaders();
    } else if (state.currentView === "loans") {
        loadLoans(state.loanFilter);
    }
}

/* ============================================================
   Главная страница
   ============================================================ */

async function loadDashboard() {
    const tableBody = $("recentLoansTableBody");

    tableBody.innerHTML = loadingRow(5);
    clearGlobalError();

    try {
        const [stats, loans] = await Promise.all([
            api("api/dashboard"),
            api("api/loans?status=active")
        ]);

        $("statBooks").textContent = formatNumber(stats.booksCount);
        $("statAvailable").textContent = formatNumber(stats.availableCopies);
        $("statReaders").textContent = formatNumber(stats.readersCount);
        $("statLoans").textContent = formatNumber(stats.activeLoans);

        renderRecentLoans(loans);
        clearGlobalError();
    } catch (error) {
        tableBody.innerHTML = errorRow(5, "Не удалось загрузить данные.");
        showGlobalError(error.message);
    }
}

function renderRecentLoans(loans) {
    const tableBody = $("recentLoansTableBody");

    if (!loans || loans.length === 0) {
        tableBody.innerHTML = emptyRow(5, "Активных выдач нет");
        return;
    }

    const recent = [...loans]
        .sort((a, b) => String(b.issueDate).localeCompare(String(a.issueDate)))
        .slice(0, 8);

    tableBody.innerHTML = recent.map((loan) => {
        const overdue = isOverdue(loan.plannedReturnDate);
        const status = overdue
            ? '<span class="badge badge-empty">Просрочена</span>'
            : '<span class="badge badge-available">На руках</span>';

        return `
            <tr>
                <td><span class="cell-main">${escapeHtml(loan.readerName)}</span></td>
                <td>
                    <span class="cell-main">${escapeHtml(loan.bookTitle)}</span>
                    <span class="cell-sub">${escapeHtml(loan.inventoryNumber)}</span>
                </td>
                <td>${formatDate(loan.issueDate)}</td>
                <td>${formatDate(loan.plannedReturnDate)}</td>
                <td>${status}</td>
            </tr>
        `;
    }).join("");
}

/* ============================================================
   Каталог книг
   ============================================================ */

async function loadBooks() {
    const search = $("bookSearchInput").value.trim();
    const readerId = $("bookReaderFilter").value;
    const tableBody = $("booksTableBody");

    tableBody.innerHTML = loadingRow(7);
    clearGlobalError();

    try {
        await loadReaderFilterOptions();

        const params = new URLSearchParams();
        if (search) {
            params.set("search", search);
        }
        if (readerId) {
            params.set("readerId", readerId);
        }

        const query = params.toString() ? "?" + params.toString() : "";
        const books = await api("api/books" + query);

        state.books = books;

        const readerName = readerId ? readerNameById(readerId) : "";

        $("booksPanelLabel").textContent = readerId
            ? "Книг на руках"
            : (search ? "Найдено книг" : "Всего книг");
        $("booksCountLabel").textContent = books.length;

        const statusParts = [];
        if (search) {
            statusParts.push("Поиск: «" + search + "»");
        }
        if (readerName) {
            statusParts.push("Читатель: " + readerName);
        }
        $("searchStatus").textContent = statusParts.join(" · ");

        if (books.length === 0) {
            let message = "В каталоге нет книг";
            if (readerId) {
                message = search
                    ? "У выбранного читателя по запросу ничего не найдено"
                    : "У выбранного читателя нет книг на руках";
            } else if (search) {
                message = "По запросу ничего не найдено";
            }
            tableBody.innerHTML = emptyRow(7, message);
            return;
        }

        tableBody.innerHTML = books.map((book) => {
            const availability = book.availableCopies > 0
                ? '<span class="badge badge-available">'
                    + book.availableCopies + " из " + book.totalCopies + "</span>"
                : '<span class="badge badge-empty">'
                    + "0 из " + book.totalCopies + "</span>";

            const borrowers = Array.isArray(book.borrowers) ? book.borrowers : [];
            const borrowersCell = borrowers.length === 0
                ? '<span class="cell-sub">—</span>'
                : borrowers.map((borrower) => {
                    const overdue = isOverdue(borrower.plannedReturnDate);
                    const planned = borrower.plannedReturnDate
                        ? "до " + formatDate(borrower.plannedReturnDate)
                            + (overdue ? " · просрочено" : "")
                        : "";

                    return `
                        <span class="borrower-item">
                            <span class="cell-main">${escapeHtml(borrower.readerName)}</span>
                            <span class="cell-sub">${escapeHtml(borrower.inventoryNumber)}${planned ? " · " + planned : ""}</span>
                        </span>
                    `;
                }).join("");

            return `
                <tr>
                    <td class="mono">${escapeHtml(book.isbn)}</td>
                    <td class="cell-main">${escapeHtml(book.title)}</td>
                    <td>${escapeHtml(book.author)}</td>
                    <td>${book.publicationYear}</td>
                    <td><span class="badge badge-type">${escapeHtml(book.genre)}</span></td>
                    <td class="borrowers-cell">${borrowersCell}</td>
                    <td class="align-right">${availability}</td>
                </tr>
            `;
        }).join("");

        clearGlobalError();
    } catch (error) {
        tableBody.innerHTML = errorRow(7, "Не удалось загрузить каталог.");
        showGlobalError(error.message);
    }
}

/* ============================================================
   Читатели
   ============================================================ */

async function loadReaders() {
    const tableBody = $("readersTableBody");

    tableBody.innerHTML = loadingRow(4);
    clearGlobalError();

    try {
        const readers = await api("api/readers");
        state.readers = readers;

        $("readersCountLabel").textContent = readers.length;

        if (readers.length === 0) {
            tableBody.innerHTML = emptyRow(4, "Читателей нет");
            return;
        }

        tableBody.innerHTML = readers.map((reader) => `
            <tr>
                <td><span class="cell-main">${escapeHtml(reader.fullName)}</span></td>
                <td><span class="badge badge-type">${escapeHtml(reader.readerType)}</span></td>
                <td>${escapeHtml(reader.phone || "—")}</td>
                <td>${escapeHtml(reader.email || "—")}</td>
            </tr>
        `).join("");

        clearGlobalError();
    } catch (error) {
        tableBody.innerHTML = errorRow(4, "Не удалось загрузить читателей.");
        showGlobalError(error.message);
    }
}

function openReaderModal() {
    $("readerForm").reset();
    $("readerFormError").hidden = true;
    openModal("readerModal");
}

async function handleCreateReader(event) {
    event.preventDefault();

    const form = $("readerForm");
    const formError = $("readerFormError");

    formError.hidden = true;

    if (!form.reportValidity()) {
        return;
    }

    const submitButton = $("readerSubmitButton");
    submitButton.disabled = true;

    try {
        const created = await api("api/readers", {
            method: "POST",
            body: {
                fullName: $("readerFullName").value.trim(),
                readerType: $("readerType").value,
                phone: $("readerPhone").value.trim(),
                email: $("readerEmail").value.trim()
            }
        });

        closeModal($("readerModal"));
        showToast('Читатель «' + created.fullName + '» добавлен.', "success");
        switchView("readers");

    } catch (error) {
        formError.textContent = error.message;
        formError.hidden = false;
    } finally {
        submitButton.disabled = false;
    }
}

/* ============================================================
   Выдачи книг
   ============================================================ */

async function loadLoans(filter) {
    const tableBody = $("loansTableBody");
    const readerId = $("loanReaderFilter").value;
    const isbn = $("loanBookFilter").value;

    document.getElementById("view-loans").dataset.filter = filter;
    tableBody.innerHTML = loadingRow(6);
    clearGlobalError();

    try {
        await Promise.all([loadReaderFilterOptions(), loadBookFilterOptions()]);

        const params = new URLSearchParams();
        params.set("status", filter);
        if (readerId) {
            params.set("readerId", readerId);
        }
        if (isbn) {
            params.set("isbn", isbn);
        }

        const loans = await api("api/loans?" + params.toString());
        state.loans = loans;

        $("loansCountLabel").textContent = loans.length;

        if (loans.length === 0) {
            const active = filter === "active";
            let message = active
                ? "Активных выдач нет"
                : "Завершённых выдач нет";

            if (isbn && readerId) {
                message = active
                    ? "У выбранного читателя нет активных выдач этой книги"
                    : "У выбранного читателя нет завершённых выдач этой книги";
            } else if (isbn) {
                message = active
                    ? "По выбранной книге нет активных выдач"
                    : "По выбранной книге нет завершённых выдач";
            } else if (readerId) {
                message = active
                    ? "У выбранного читателя нет активных выдач"
                    : "У выбранного читателя нет завершённых выдач";
            }

            tableBody.innerHTML = emptyRow(6, message);
            return;
        }

        tableBody.innerHTML = loans.map((loan) => {
            const returned = loan.actualReturnDate !== null
                && loan.actualReturnDate !== undefined;

            const overdue = !returned && isOverdue(loan.plannedReturnDate);

            const plannedDate = formatDate(loan.plannedReturnDate)
                + (overdue ? '<span class="badge badge-overdue">просрочено</span>' : "");

            const issueCell = formatDate(loan.issueDate)
                + '<span class="cell-sub">' + escapeHtml(loan.issueHallName || "—") + "</span>";

            const actualCell = returned
                ? formatDate(loan.actualReturnDate)
                    + '<span class="cell-sub">' + escapeHtml(loan.returnHallName || "—") + "</span>"
                : "—";

            const action = returned
                ? '<span class="cell-sub">Книга возвращена</span>'
                : '<button type="button" class="small-button" data-return-loan="'
                    + loan.loanId + '">Вернуть</button>';

            return `
                <tr>
                    <td>
                        <span class="cell-main">${escapeHtml(loan.readerName)}</span>
                    </td>
                    <td>
                        <span class="cell-main">${escapeHtml(loan.bookTitle)}</span>
                        <span class="cell-sub">${escapeHtml(loan.inventoryNumber)}</span>
                    </td>
                    <td>${issueCell}</td>
                    <td>${plannedDate}</td>
                    <td>${actualCell}</td>
                    <td class="align-right">${action}</td>
                </tr>
            `;
        }).join("");

        clearGlobalError();
    } catch (error) {
        tableBody.innerHTML = errorRow(6, "Не удалось загрузить выдачи.");
        showGlobalError(error.message);
    }
}

/* ============================================================
   Форма выдачи книги
   ============================================================ */

async function openLoanModal() {
    const form = $("loanForm");
    const formError = $("loanFormError");
    const submitButton = $("loanSubmitButton");

    form.reset();
    formError.hidden = true;

    $("loanIssueDate").value = todayIso();
    $("loanPlannedReturnDate").value = addDaysIso(14);
    $("loanPlannedReturnDate").min = todayIso();

    fillSelect($("loanReader"), [], () => "", () => "", "Загрузка читателей…");
    fillSelect($("loanCopy"), [], () => "", () => "", "Загрузка экземпляров…");
    fillSelect($("loanStaff"), [], () => "", () => "", "Загрузка библиотекарей…");
    fillSelect($("loanHall"), [], () => "", () => "", "Загрузка залов…");

    submitButton.disabled = true;
    openModal("loanModal");

    try {
        const [readers, staff, halls, copies] = await Promise.all([
            api("api/readers"),
            api("api/staff"),
            api("api/halls"),
            api("api/copies/available")
        ]);

        fillSelect(
            $("loanReader"),
            readers,
            (reader) => reader.readerId,
            (reader) => reader.fullName + " — " + reader.readerType,
            "Выберите читателя"
        );

        fillSelect(
            $("loanCopy"),
            copies,
            (copy) => copy.copyId,
            (copy) => "«" + copy.title + "» — " + copy.inventoryNumber + " (" + copy.author + ")",
            copies.length > 0 ? "Выберите экземпляр" : "Нет доступных экземпляров"
        );

        fillSelect(
            $("loanStaff"),
            staff,
            (employee) => employee.staffId,
            (employee) => employee.fullName,
            "Выберите библиотекаря"
        );

        fillSelect(
            $("loanHall"),
            halls,
            (hall) => hall.hallId,
            (hall) => hall.name,
            "Выберите зал"
        );

        state.halls = halls;

        if (state.staff) {
            $("loanStaff").value = String(state.staff.staffId);
        }

        if (copies.length === 0) {
            formError.textContent =
                "Сейчас нет доступных экземпляров. Сначала верните книгу в библиотеку.";
            formError.hidden = false;
        } else {
            submitButton.disabled = false;
        }

    } catch (error) {
        formError.textContent = error.message;
        formError.hidden = false;
    }
}

async function handleCreateLoan(event) {
    event.preventDefault();

    const form = $("loanForm");
    const formError = $("loanFormError");

    formError.hidden = true;

    if (!form.reportValidity()) {
        return;
    }

    const issueDate = $("loanIssueDate").value;
    const plannedReturnDate = $("loanPlannedReturnDate").value;

    if (plannedReturnDate < issueDate) {
        formError.textContent =
            "Планируемая дата возврата не может быть раньше даты выдачи.";
        formError.hidden = false;
        return;
    }

    const submitButton = $("loanSubmitButton");
    submitButton.disabled = true;

    try {
        const result = await api("api/loans", {
            method: "POST",
            body: {
                readerId: Number($("loanReader").value),
                copyId: Number($("loanCopy").value),
                staffId: Number($("loanStaff").value),
                issueHallId: Number($("loanHall").value),
                issueDate: issueDate,
                plannedReturnDate: plannedReturnDate
            }
        });

        closeModal($("loanModal"));
        showToast("Книга выдана. Номер выдачи: " + result.loanId + ".", "success");
        await refreshAfterLoanChange();

    } catch (error) {
        formError.textContent = error.message;
        formError.hidden = false;
    } finally {
        submitButton.disabled = false;
    }
}

/* ============================================================
   Возврат книги
   ============================================================ */

async function openReturnModal(loan) {
    state.currentLoanForReturn = loan;

    $("returnBookTitle").textContent = loan.bookTitle;
    $("returnReaderName").textContent =
        loan.readerName + " · " + loan.inventoryNumber;
    $("returnDate").value = todayIso();
    $("returnDate").min = loan.issueDate;
    $("returnFormError").hidden = true;

    fillSelect($("returnHall"), [], () => "", () => "", "Загрузка залов…");
    $("returnSubmitButton").disabled = true;

    openModal("returnModal");

    try {
        const halls = state.halls || await api("api/halls");
        state.halls = halls;

        fillSelect(
            $("returnHall"),
            halls,
            (hall) => hall.hallId,
            (hall) => hall.name,
            "Выберите зал"
        );

        $("returnSubmitButton").disabled = false;

    } catch (error) {
        $("returnFormError").textContent = error.message;
        $("returnFormError").hidden = false;
    }
}

async function handleReturnLoan(event) {
    event.preventDefault();

    const form = $("returnForm");
    const formError = $("returnFormError");

    formError.hidden = true;

    if (!form.reportValidity()) {
        return;
    }

    const loan = state.currentLoanForReturn;
    if (!loan) {
        formError.textContent = "Выдача не выбрана.";
        formError.hidden = false;
        return;
    }

    const returnDate = $("returnDate").value;

    if (returnDate < loan.issueDate) {
        formError.textContent =
            "Дата возврата не может быть раньше даты выдачи.";
        formError.hidden = false;
        return;
    }

    const submitButton = $("returnSubmitButton");
    submitButton.disabled = true;

    try {
        await api("api/loans/return", {
            method: "POST",
            body: {
                loanId: loan.loanId,
                returnHallId: Number($("returnHall").value),
                actualReturnDate: returnDate
            }
        });

        closeModal($("returnModal"));
        state.currentLoanForReturn = null;
        showToast("Книга возвращена. Экземпляр снова доступен.", "success");
        await refreshAfterLoanChange();

    } catch (error) {
        formError.textContent = error.message;
        formError.hidden = false;
    } finally {
        submitButton.disabled = false;
    }
}

/**
 * После выдачи или возврата обновляем те разделы, где могли
 * измениться данные: главную, каталог и список выдач.
 */
async function refreshAfterLoanChange() {
    await loadDashboard();

    if (state.currentView === "books") {
        await loadBooks();
    } else if (state.currentView === "loans") {
        await loadLoans(state.loanFilter);
    }
}

/* ============================================================
   Модальные окна
   ============================================================ */

function openModal(id) {
    closeAllModals();

    const modal = $(id);
    modal.hidden = false;
    document.body.classList.add("modal-open");

    setTimeout(() => {
        const firstField = modal.querySelector("select, input");
        if (firstField) {
            firstField.focus();
        }
    }, 60);
}

function closeModal(modal) {
    if (!modal) {
        return;
    }

    modal.hidden = true;

    const anyOpen = document.querySelector(".modal:not([hidden])");
    if (!anyOpen) {
        document.body.classList.remove("modal-open");
    }
}

function closeAllModals() {
    document.querySelectorAll(".modal").forEach((modal) => {
        modal.hidden = true;
    });
    document.body.classList.remove("modal-open");
}

/* ============================================================
   Вспомогательные функции
   ============================================================ */

function fillSelect(select, items, getValue, getLabel, placeholder) {
    select.innerHTML = "";
    select.add(new Option(placeholder, ""));

    items.forEach((item) => {
        select.add(new Option(getLabel(item), getValue(item)));
    });
}

/**
 * Загружает читателей один раз и обновляет выпадающие фильтры
 * в «Каталоге» и «Выдачах», сохраняя выбранное значение.
 */
async function loadReaderFilterOptions() {
    if (state.readers.length === 0) {
        try {
            state.readers = await api("api/readers");
        } catch {
            return;
        }
    }

    fillReaderFilter($("bookReaderFilter"), state.readers);
    fillReaderFilter($("loanReaderFilter"), state.readers);
}

function fillReaderFilter(select, readers) {
    const selected = select.value;

    select.innerHTML = "";
    select.add(new Option("Все читатели", ""));

    readers.forEach((reader) => {
        select.add(new Option(
            reader.fullName + " — " + reader.readerType,
            reader.readerId
        ));
    });

    if (selected && readers.some((reader) => String(reader.readerId) === selected)) {
        select.value = selected;
    }
}

function readerNameById(readerId) {
    const reader = state.readers.find(
        (item) => String(item.readerId) === String(readerId)
    );
    return reader ? reader.fullName : "";
}

/**
 * Загружает список книг один раз и заполняет фильтр в «Выдачах»,
 * сохраняя выбранную книгу.
 */
async function loadBookFilterOptions() {
    if (state.bookOptions.length === 0) {
        try {
            state.bookOptions = await api("api/books");
        } catch {
            return;
        }
    }

    fillBookFilter($("loanBookFilter"), state.bookOptions);
}

function fillBookFilter(select, books) {
    const selected = select.value;

    select.innerHTML = "";
    select.add(new Option("Все книги", ""));

    books.forEach((book) => {
        select.add(new Option(book.title, book.isbn));
    });

    if (selected && books.some((book) => book.isbn === selected)) {
        select.value = selected;
    }
}

function loadingRow(columns) {
    return '<tr class="loading-row"><td colspan="' + columns + '">Загрузка данных…</td></tr>';
}

function emptyRow(columns, message) {
    return '<tr class="empty-row"><td colspan="' + columns + '">'
        + escapeHtml(message) + "</td></tr>";
}

function errorRow(columns, message) {
    return '<tr class="empty-row"><td colspan="' + columns + '">'
        + escapeHtml(message) + "</td></tr>";
}

function showGlobalError(message) {
    const banner = $("globalError");
    banner.textContent = message;
    banner.hidden = false;
}

function clearGlobalError() {
    const banner = $("globalError");
    banner.textContent = "";
    banner.hidden = true;
}

let toastTimer = null;

function showToast(message, type) {
    const toast = $("toast");
    toast.textContent = message;
    toast.className = "toast is-" + (type || "success");
    toast.hidden = false;

    window.clearTimeout(toastTimer);
    toastTimer = window.setTimeout(() => {
        toast.hidden = true;
    }, 3800);
}

function todayIso() {
    return toIsoDate(new Date());
}

function addDaysIso(days) {
    const date = new Date();
    date.setDate(date.getDate() + days);
    return toIsoDate(date);
}

function toIsoDate(date) {
    const year = date.getFullYear();
    const month = String(date.getMonth() + 1).padStart(2, "0");
    const day = String(date.getDate()).padStart(2, "0");
    return year + "-" + month + "-" + day;
}

function formatDate(isoDate) {
    if (!isoDate) {
        return "—";
    }

    const parts = isoDate.split("-");
    if (parts.length !== 3) {
        return escapeHtml(isoDate);
    }

    return parts[2] + "." + parts[1] + "." + parts[0];
}

function isOverdue(plannedReturnDate) {
    return Boolean(plannedReturnDate) && plannedReturnDate < todayIso();
}

function formatNumber(value) {
    return Number(value).toLocaleString("ru-RU");
}

function capitalize(value) {
    if (!value) {
        return value;
    }
    return value.charAt(0).toUpperCase() + value.slice(1);
}

function escapeHtml(value) {
    return String(value === null || value === undefined ? "" : value)
        .replaceAll("&", "&amp;")
        .replaceAll("<", "&lt;")
        .replaceAll(">", "&gt;")
        .replaceAll('"', "&quot;")
        .replaceAll("'", "&#39;");
}

/* ============================================================
   Подключение обработчиков
   ============================================================ */

document.addEventListener("DOMContentLoaded", () => {
    $("loginForm").addEventListener("submit", handleLogin);
    $("logoutButton").addEventListener("click", handleLogout);
    $("refreshButton").addEventListener("click", refreshCurrentView);

    document.querySelectorAll("[data-view]").forEach((button) => {
        button.addEventListener("click", () => switchView(button.dataset.view));
    });

    document.querySelectorAll("[data-open-loan]").forEach((button) => {
        button.addEventListener("click", openLoanModal);
    });

    document.querySelectorAll("[data-open-reader]").forEach((button) => {
        button.addEventListener("click", openReaderModal);
    });

    $("openReaderModalButton").addEventListener("click", openReaderModal);
    $("readerForm").addEventListener("submit", handleCreateReader);
    $("loanForm").addEventListener("submit", handleCreateLoan);
    $("returnForm").addEventListener("submit", handleReturnLoan);

    $("bookSearchForm").addEventListener("submit", (event) => {
        event.preventDefault();
        loadBooks();
    });

    $("bookSearchInput").addEventListener("search", () => {
        if ($("bookSearchInput").value === "") {
            loadBooks();
        }
    });

    $("bookReaderFilter").addEventListener("change", () => {
        loadBooks();
    });

    $("loanReaderFilter").addEventListener("change", () => {
        loadLoans(state.loanFilter);
    });

    $("loanBookFilter").addEventListener("change", () => {
        loadLoans(state.loanFilter);
    });

    $("loanIssueDate").addEventListener("change", () => {
        const issueDate = $("loanIssueDate").value;
        $("loanPlannedReturnDate").min = issueDate;

        if ($("loanPlannedReturnDate").value < issueDate) {
            $("loanPlannedReturnDate").value = issueDate;
        }
    });

    document.querySelectorAll("[data-loan-filter]").forEach((tab) => {
        tab.addEventListener("click", () => {
            state.loanFilter = tab.dataset.loanFilter;

            document.querySelectorAll("[data-loan-filter]").forEach((otherTab) => {
                const isActive = otherTab === tab;
                otherTab.classList.toggle("is-active", isActive);
                otherTab.setAttribute("aria-selected", String(isActive));
            });

            if (state.currentView !== "loans") {
                switchView("loans");
            } else {
                loadLoans(state.loanFilter);
            }
        });
    });

    $("loansTableBody").addEventListener("click", (event) => {
        const button = event.target.closest("[data-return-loan]");
        if (!button) {
            return;
        }

        const loanId = Number(button.dataset.returnLoan);
        const loan = state.loans.find((item) => item.loanId === loanId);

        if (loan) {
            openReturnModal(loan);
        }
    });

    document.querySelectorAll("[data-close-modal]").forEach((button) => {
        button.addEventListener("click", () => {
            closeModal(button.closest(".modal"));
        });
    });

    document.addEventListener("keydown", (event) => {
        if (event.key === "Escape") {
            closeAllModals();
        }
    });

    checkSession();
});
