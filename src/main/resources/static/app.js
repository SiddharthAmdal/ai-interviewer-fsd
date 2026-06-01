const API_BASE = "/api";
const interviewState = {
    profile: null,
    session: null,
    startPayload: null,
    drafts: {}
};

function getToken() {
    return localStorage.getItem("token");
}

function setToken(token) {
    localStorage.setItem("token", token);
}

function logout() {
    localStorage.removeItem("token");
    localStorage.removeItem("sessionId");
    window.location.href = "/login.html";
}

async function apiFetch(url, options = {}) {
    const headers = new Headers(options.headers || {});
    const token = getToken();
    if (token) {
        headers.set("Authorization", `Bearer ${token}`);
    }

    const isFormData = options.body instanceof FormData;
    if (!headers.has("Content-Type") && options.body && !isFormData) {
        headers.set("Content-Type", "application/json");
    }

    const response = await fetch(url, { ...options, headers });
    if (!response.ok) {
        let message = "Request failed";
        try {
            const contentType = response.headers.get("content-type") || "";
            if (contentType.includes("application/json")) {
                const body = await response.json();
                message = body.error || JSON.stringify(body);
            } else {
                message = await response.text();
            }
        } catch (err) {
            message = "Request failed";
        }
        throw new Error(message);
    }

    if (response.status === 204) {
        return null;
    }

    const contentType = response.headers.get("content-type") || "";
    if (contentType.includes("application/json")) {
        return response.json();
    }
    return response.text();
}

async function authFetchRaw(url, options = {}) {
    const headers = new Headers(options.headers || {});
    const token = getToken();
    if (token) {
        headers.set("Authorization", `Bearer ${token}`);
    }
    const response = await fetch(url, { ...options, headers });
    if (!response.ok) {
        throw new Error(await response.text() || "Request failed");
    }
    return response;
}

document.addEventListener("DOMContentLoaded", () => {
    const page = document.body.dataset.page;
    if (page === "register") initRegister();
    if (page === "login") initLogin();
    if (page === "dashboard") initDashboard();
    if (page === "interview") initInterview();
    if (page === "db-viewer") initDbViewer();
});

function initRegister() {
    const form = document.getElementById("registerForm");
    const statusEl = document.getElementById("status");
    form.addEventListener("submit", async (e) => {
        e.preventDefault();
        statusEl.textContent = "";
        try {
            const payload = {
                email: form.email.value.trim(),
                password: form.password.value.trim()
            };
            const res = await apiFetch(`${API_BASE}/auth/register`, {
                method: "POST",
                body: JSON.stringify(payload)
            });
            setToken(res.token);
            statusEl.className = "success";
            statusEl.textContent = "Registration successful. Redirecting...";
            setTimeout(() => {
                window.location.href = "/dashboard.html";
            }, 500);
        } catch (err) {
            statusEl.className = "error";
            statusEl.textContent = err.message;
        }
    });
}

function initLogin() {
    const form = document.getElementById("loginForm");
    const statusEl = document.getElementById("status");
    form.addEventListener("submit", async (e) => {
        e.preventDefault();
        statusEl.textContent = "";
        try {
            const payload = {
                email: form.email.value.trim(),
                password: form.password.value.trim()
            };
            const res = await apiFetch(`${API_BASE}/auth/login`, {
                method: "POST",
                body: JSON.stringify(payload)
            });
            setToken(res.token);
            statusEl.className = "success";
            statusEl.textContent = "Login successful. Redirecting...";
            setTimeout(() => {
                window.location.href = "/dashboard.html";
            }, 400);
        } catch (err) {
            statusEl.className = "error";
            statusEl.textContent = err.message;
        }
    });
}

async function initDashboard() {
    if (!getToken()) {
        window.location.href = "/login.html";
        return;
    }

    document.getElementById("logoutBtn").addEventListener("click", logout);
    document.getElementById("newInterviewBtn").addEventListener("click", () => {
        localStorage.removeItem("sessionId");
        window.location.href = "/interview.html";
    });

    const list = document.getElementById("sessions");
    const statusEl = document.getElementById("status");

    try {
        const sessions = await apiFetch(`${API_BASE}/dashboard/sessions`);
        if (!sessions.length) {
            list.innerHTML = "<div class='panel muted-block'><p class='muted'>No sessions yet. Start your first interview.</p></div>";
            return;
        }

        list.innerHTML = sessions.map((session) => {
            const questionHistory = session.questions.map((question) => `
                <div class="question-history-item">
                    <div class="question-meta-row">
                        <span class="badge">Q${question.questionOrder + 1}</span>
                        <span class="badge badge-soft">${escapeHtml(question.source || "RAG")}</span>
                    </div>
                    <p><strong>${escapeHtml(question.question)}</strong></p>
                    <p><strong>Answer:</strong> ${question.answer ? escapeHtml(question.answer) : "Not answered yet"}</p>
                    ${question.score != null ? `<p><strong>Score:</strong> ${question.score}/10</p>` : ""}
                    ${question.strengths ? `<p><strong>Strengths:</strong> ${escapeHtml(question.strengths)}</p>` : ""}
                    ${question.improvements ? `<p><strong>Improvements:</strong> ${escapeHtml(question.improvements)}</p>` : ""}
                </div>
            `).join("");

            return `
                <div class="session-card">
                    <div class="session-header">
                        <div class="question-meta-row">
                            <span class="badge">${escapeHtml(session.role)}</span>
                            <span class="badge badge-soft">${escapeHtml(session.targetLevel || "Mid")}</span>
                            <span class="badge badge-soft">${escapeHtml(session.interviewerTone || "Medium")}</span>
                        </div>
                        <h3>${escapeHtml(session.interviewerPersona || "Friendly Mentor")}</h3>
                        <p class="muted">${escapeHtml(session.analysisFocus || "Interview session created from resume context.")}</p>
                    </div>

                    <div class="summary-grid">
                        ${metricCard("Answered", `${session.answeredCount}/${session.questionCount}`)}
                        ${metricCard("Average", session.averageScore != null ? `${session.averageScore.toFixed(2)}/10` : "-")}
                        ${metricCard("Benchmark", session.benchmarkPercentile != null ? `${session.benchmarkPercentile}th` : "-")}
                        ${metricCard("Decision", session.hiringDecision || (session.completed ? "Pending" : "In Progress"))}
                    </div>

                    ${session.skills?.length ? `<div class="chip-wrap">${session.skills.map(skill => `<span class="chip">${escapeHtml(skill)}</span>`).join("")}</div>` : ""}

                    <div class="button-row">
                        <button type="button" data-resume-session="${session.sessionId}">Open Session</button>
                        ${session.debriefReport ? `<button type="button" class="button-secondary" data-report-session="${session.sessionId}">Download Report</button>` : ""}
                    </div>

                    <div class="question-history">${questionHistory}</div>
                </div>
            `;
        }).join("");

        list.querySelectorAll("[data-resume-session]").forEach((button) => {
            button.addEventListener("click", () => {
                localStorage.setItem("sessionId", button.dataset.resumeSession);
                window.location.href = "/interview.html";
            });
        });
        list.querySelectorAll("[data-report-session]").forEach((button) => {
            button.addEventListener("click", () => downloadReport(button.dataset.reportSession));
        });
    } catch (err) {
        statusEl.className = "error";
        statusEl.textContent = err.message;
    }
}

async function initInterview() {
    if (!getToken()) {
        window.location.href = "/login.html";
        return;
    }

    const els = {
        dashboardBtn: document.getElementById("dashboardBtn"),
        logoutBtn: document.getElementById("logoutBtn"),
        roleMode: document.getElementById("roleMode"),
        manualRole: document.getElementById("manualRole"),
        targetLevel: document.getElementById("targetLevel"),
        questionCount: document.getElementById("questionCount"),
        resumeFile: document.getElementById("resumeFile"),
        jobDescriptionFile: document.getElementById("jobDescriptionFile"),
        jobDescriptionText: document.getElementById("jobDescriptionText"),
        jdSection: document.getElementById("jdSection"),
        interviewerTone: document.getElementById("interviewerTone"),
        interviewerPersona: document.getElementById("interviewerPersona"),
        analyzeBtn: document.getElementById("analyzeBtn"),
        startInterviewBtn: document.getElementById("startInterviewBtn"),
        analysisStatus: document.getElementById("analysisStatus"),
        profileSummary: document.getElementById("profileSummary"),
        profileRole: document.getElementById("profileRole"),
        profileFocus: document.getElementById("profileFocus"),
        profileSkills: document.getElementById("profileSkills"),
        interviewStatus: document.getElementById("interviewStatus"),
        interviewWorkspace: document.getElementById("interviewWorkspace"),
        questionCounter: document.getElementById("questionCounter"),
        questionSource: document.getElementById("questionSource"),
        questionText: document.getElementById("questionText"),
        answerInput: document.getElementById("answerInput"),
        liveCoach: document.getElementById("liveCoach"),
        submitAnswerBtn: document.getElementById("submitAnswerBtn"),
        prevQuestionBtn: document.getElementById("prevQuestionBtn"),
        nextQuestionBtn: document.getElementById("nextQuestionBtn"),
        stopInterviewBtn: document.getElementById("stopInterviewBtn"),
        evaluationPanel: document.getElementById("evaluationPanel"),
        summaryPanel: document.getElementById("summaryPanel")
    };
    interviewState.elements = els;

    els.dashboardBtn.addEventListener("click", () => window.location.href = "/dashboard.html");
    els.logoutBtn.addEventListener("click", logout);
    els.roleMode.addEventListener("change", () => syncRoleMode(els));
    els.answerInput.addEventListener("input", () => {
        const session = interviewState.session;
        if (!session) return;
        const current = getCurrentQuestion(session);
        if (!current) return;
        interviewState.drafts[current.questionId] = els.answerInput.value;
        renderLiveCoach(els.liveCoach, els.answerInput.value);
    });

    els.analyzeBtn.addEventListener("click", () => analyzeProfile(els));
    els.startInterviewBtn.addEventListener("click", () => startInterview(els));
    els.submitAnswerBtn.addEventListener("click", () => submitAnswer(els));
    els.prevQuestionBtn.addEventListener("click", () => moveQuestion(els, -1));
    els.nextQuestionBtn.addEventListener("click", () => moveQuestion(els, 1));
    els.stopInterviewBtn.addEventListener("click", () => stopInterview(els));

    syncRoleMode(els);

    const sessionId = localStorage.getItem("sessionId");
    if (sessionId) {
        try {
            const session = await apiFetch(`${API_BASE}/interview/sessions/${sessionId}`);
            renderSession(els, session);
        } catch (err) {
            localStorage.removeItem("sessionId");
            els.interviewStatus.className = "status-box error";
            els.interviewStatus.textContent = err.message;
        }
    }
}

function syncRoleMode(els) {
    const inferFromJd = els.roleMode.value === "Infer From Job Description";
    els.jdSection.classList.toggle("hidden", !inferFromJd);
    els.manualRole.disabled = inferFromJd;
}

async function analyzeProfile(els) {
    const resumeFile = els.resumeFile.files[0];
    if (!resumeFile) {
        els.analysisStatus.className = "status-box error";
        els.analysisStatus.textContent = "Upload a resume first.";
        return;
    }

    if (els.roleMode.value === "Infer From Job Description"
        && !els.jobDescriptionFile.files[0]
        && !els.jobDescriptionText.value.trim()) {
        els.analysisStatus.className = "status-box error";
        els.analysisStatus.textContent = "Upload or paste a job description to infer the role.";
        return;
    }

    const formData = new FormData();
    formData.append("roleMode", els.roleMode.value);
    formData.append("selectedRole", els.manualRole.value);
    formData.append("resumeFile", resumeFile);
    if (els.jobDescriptionFile.files[0]) {
        formData.append("jobDescriptionFile", els.jobDescriptionFile.files[0]);
    }
    if (els.jobDescriptionText.value.trim()) {
        formData.append("jobDescriptionText", els.jobDescriptionText.value.trim());
    }

    els.analysisStatus.className = "status-box muted";
    els.analysisStatus.textContent = "Analyzing resume and job context...";

    try {
        const profile = await apiFetch(`${API_BASE}/interview/profile/analyze`, {
            method: "POST",
            body: formData
        });
        interviewState.profile = profile;
        renderProfileSummary(els, profile);
        els.analysisStatus.className = "status-box success";
        els.analysisStatus.textContent = "Profile analyzed. You can start the interview now.";
    } catch (err) {
        els.analysisStatus.className = "status-box error";
        els.analysisStatus.textContent = err.message;
    }
}

function renderProfileSummary(els, profile) {
    els.profileSummary.classList.remove("hidden");
    els.profileRole.textContent = profile.role;
    els.profileFocus.textContent = profile.jdFocus || "Interview focus inferred from your resume.";
    els.profileSkills.innerHTML = (profile.skills || [])
        .map((skill) => `<span class="chip">${escapeHtml(skill)}</span>`)
        .join("");
}

async function startInterview(els) {
    if (!interviewState.profile) {
        els.analysisStatus.className = "status-box error";
        els.analysisStatus.textContent = "Run profile analysis first so the app can set role and skills.";
        return;
    }

    const questionCount = clampNumber(Number(els.questionCount.value || 6), 3, 12);
    const payload = {
        roleMode: els.roleMode.value,
        selectedRole: els.manualRole.value,
        analyzedRole: interviewState.profile.role,
        targetLevel: els.targetLevel.value,
        interviewerTone: els.interviewerTone.value,
        interviewerPersona: els.interviewerPersona.value,
        questionCount,
        skills: interviewState.profile.skills || [],
        resumeText: interviewState.profile.resumeText || "",
        jobDescriptionText: interviewState.profile.jobDescriptionText || "",
        analysisFocus: interviewState.profile.jdFocus || ""
    };

    interviewState.startPayload = payload;
    els.interviewStatus.className = "status-box muted";
    els.interviewStatus.textContent = "Building your interview session...";

    try {
        const session = await apiFetch(`${API_BASE}/interview/sessions/start`, {
            method: "POST",
            body: JSON.stringify(payload)
        });
        renderSession(els, session);
    } catch (err) {
        els.interviewStatus.className = "status-box error";
        els.interviewStatus.textContent = err.message;
    }
}

async function submitAnswer(els) {
    const session = interviewState.session;
    const current = session ? getCurrentQuestion(session) : null;
    if (!current) {
        els.interviewStatus.className = "status-box error";
        els.interviewStatus.textContent = "No active question found.";
        return;
    }

    const answerText = els.answerInput.value.trim();
    if (!answerText) {
        els.interviewStatus.className = "status-box error";
        els.interviewStatus.textContent = "Write an answer before submitting.";
        return;
    }

    interviewState.drafts[current.questionId] = answerText;
    els.interviewStatus.className = "status-box muted";
    els.interviewStatus.textContent = "Reviewing your answer and preparing feedback...";

    try {
        const updated = await apiFetch(`${API_BASE}/interview/questions/${current.questionId}/answer`, {
            method: "POST",
            body: JSON.stringify({ answerText })
        });
        delete interviewState.drafts[current.questionId];
        renderSession(els, updated);
        els.interviewStatus.className = "status-box success";
        els.interviewStatus.textContent = "Answer reviewed. You can move to the next question when ready.";
    } catch (err) {
        els.interviewStatus.className = "status-box error";
        els.interviewStatus.textContent = err.message;
    }
}

async function moveQuestion(els, delta) {
    const session = interviewState.session;
    if (!session) return;

    const current = getCurrentQuestion(session);
    if (current) {
        interviewState.drafts[current.questionId] = els.answerInput.value;
    }

    const nextIndex = clampNumber((session.currentQuestionIndex || 0) + delta, 0, Math.max(0, session.questions.length - 1));
    if (nextIndex === session.currentQuestionIndex) {
        return;
    }

    try {
        const updated = await apiFetch(`${API_BASE}/interview/sessions/${session.sessionId}/current-index`, {
            method: "POST",
            body: JSON.stringify({ currentQuestionIndex: nextIndex })
        });
        renderSession(els, updated);
    } catch (err) {
        els.interviewStatus.className = "status-box error";
        els.interviewStatus.textContent = err.message;
    }
}

async function stopInterview(els) {
    const session = interviewState.session;
    if (!session) return;

    try {
        const updated = await apiFetch(`${API_BASE}/interview/sessions/${session.sessionId}/stop`, {
            method: "POST"
        });
        renderSession(els, updated);
        els.interviewStatus.className = "status-box success";
        els.interviewStatus.textContent = "Interview stopped. Your summary and report are ready below.";
    } catch (err) {
        els.interviewStatus.className = "status-box error";
        els.interviewStatus.textContent = err.message;
    }
}

function renderSession(els, session) {
    interviewState.session = session;
    localStorage.setItem("sessionId", session.sessionId);

    els.interviewWorkspace.classList.remove("hidden");
    els.interviewerTone.value = session.interviewerTone || "Medium";
    els.interviewerPersona.value = session.interviewerPersona || "Friendly Mentor";
    els.interviewerTone.disabled = true;
    els.interviewerPersona.disabled = true;

    const current = getCurrentQuestion(session);
    if (current) {
        els.questionCounter.textContent = `Question ${current.questionOrder + 1} of ${session.questions.length}`;
        els.questionSource.textContent = current.source || "RAG";
        els.questionText.textContent = current.question;
        const draft = interviewState.drafts[current.questionId];
        els.answerInput.value = current.answer || draft || "";
        renderLiveCoach(els.liveCoach, els.answerInput.value);
        renderEvaluationPanel(els.evaluationPanel, current);
    } else {
        els.questionCounter.textContent = "Interview Complete";
        els.questionSource.textContent = session.completed ? "Summary" : "Ready";
        els.questionText.textContent = "All available questions are complete.";
        els.answerInput.value = "";
        renderLiveCoach(els.liveCoach, "");
        els.evaluationPanel.classList.add("hidden");
    }

    els.submitAnswerBtn.disabled = !current || session.completed;
    els.prevQuestionBtn.disabled = !current || session.currentQuestionIndex === 0;
    els.nextQuestionBtn.disabled = !current || session.currentQuestionIndex >= session.questions.length - 1;
    els.stopInterviewBtn.disabled = session.completed;

    renderSummaryPanel(els.summaryPanel, session);

    if (session.completed) {
        els.interviewStatus.className = "status-box success";
        els.interviewStatus.textContent = "Interview complete. Review your benchmark, hiring signal, and debrief report.";
    } else {
        els.interviewStatus.className = "status-box muted";
        els.interviewStatus.textContent = `Interview in progress: ${session.answeredCount}/${session.questionCount} questions answered.`;
    }
}

function renderEvaluationPanel(panel, question) {
    if (question.score == null) {
        panel.classList.add("hidden");
        panel.innerHTML = "";
        return;
    }

    const competencies = Object.entries(question.competencies || {})
        .map(([label, value]) => `<div class="competency-pill"><strong>${escapeHtml(label)}</strong><div>${escapeHtml(String(value))}/10</div></div>`)
        .join("");

    panel.classList.remove("hidden");
    panel.innerHTML = `
        <h3>Answer Review</h3>
        <div class="summary-grid">
            ${metricCard("Score", `${question.score}/10`)}
            ${metricCard("Source", question.source || "RAG")}
        </div>
        ${question.strengths ? `<p><strong>Strengths:</strong> ${escapeHtml(question.strengths)}</p>` : ""}
        ${question.improvements ? `<p><strong>Improvements:</strong> ${escapeHtml(question.improvements)}</p>` : ""}
        ${question.interviewerReply ? `<p><strong>AI Interviewer:</strong> ${escapeHtml(question.interviewerReply)}</p>` : ""}
        ${question.referenceAnswer ? `<p><strong>Reference Answer:</strong> ${escapeHtml(question.referenceAnswer)}</p>` : ""}
        ${competencies ? `<div class="competency-grid">${competencies}</div>` : ""}
    `;
}

function renderSummaryPanel(panel, session) {
    const averageCompetencies = Object.entries(session.averageCompetencies || {})
        .map(([label, value]) => `<div class="competency-pill"><strong>${escapeHtml(label)}</strong><div>${escapeHtml(String(value))}/10</div></div>`)
        .join("");

    panel.classList.remove("hidden");
    panel.innerHTML = `
        <h3>Interview Summary</h3>
        <div class="summary-grid">
            ${metricCard("Role", session.role)}
            ${metricCard("Level", session.targetLevel || "-")}
            ${metricCard("Answered", `${session.answeredCount}/${session.questionCount}`)}
            ${metricCard("Average", session.averageScore != null ? `${session.averageScore.toFixed(2)}/10` : "-")}
            ${metricCard("Benchmark", session.benchmarkPercentile != null ? `${session.benchmarkPercentile}th (${escapeHtml(session.benchmarkBand || "")})` : "-")}
            ${metricCard("Decision", session.hiringDecision || (session.completed ? "Pending" : "In Progress"))}
        </div>
        ${session.analysisFocus ? `<p><strong>Focus:</strong> ${escapeHtml(session.analysisFocus)}</p>` : ""}
        ${session.hiringRationale ? `<p><strong>Hiring Signal:</strong> ${escapeHtml(session.hiringRationale)}</p>` : ""}
        ${session.hiringEvidence?.length ? `<div>${session.hiringEvidence.map((item) => `<p class="muted">- ${escapeHtml(item)}</p>`).join("")}</div>` : ""}
        ${averageCompetencies ? `<div class="competency-grid">${averageCompetencies}</div>` : ""}
        <div class="button-row">
            ${session.debriefReport ? `<button type="button" id="downloadReportBtn">Download Debrief Report</button>` : ""}
            ${interviewState.startPayload ? `<button type="button" id="retakeInterviewBtn" class="button-secondary">Retake Interview</button>` : ""}
        </div>
    `;

    const reportBtn = document.getElementById("downloadReportBtn");
    if (reportBtn) {
        reportBtn.addEventListener("click", () => downloadReport(session.sessionId));
    }

    const retakeBtn = document.getElementById("retakeInterviewBtn");
    if (retakeBtn) {
        retakeBtn.addEventListener("click", async () => {
            if (!interviewState.startPayload) return;
            try {
                const newSession = await apiFetch(`${API_BASE}/interview/sessions/start`, {
                    method: "POST",
                    body: JSON.stringify(interviewState.startPayload)
                });
                interviewState.drafts = {};
                renderSession(interviewState.elements, newSession);
            } catch (err) {
                alert(err.message);
            }
        });
    }
}

function getCurrentQuestion(session) {
    if (!session?.questions?.length) return null;
    const index = Math.max(0, Math.min(session.currentQuestionIndex || 0, session.questions.length - 1));
    return session.questions[index];
}

function renderLiveCoach(container, answer) {
    const hints = [];
    const text = (answer || "").trim().toLowerCase();
    const tokens = text.split(/\s+/).filter(Boolean);
    if (tokens.length < 20) hints.push("Add more technical depth in 3 to 5 sentences.");
    if (!["example", "for instance", "e.g", "such as"].some((item) => text.includes(item))) hints.push("Include one concrete implementation example.");
    if (!["trade-off", "tradeoff", "pros", "cons", "however"].some((item) => text.includes(item))) hints.push("Mention one trade-off and why it matters.");
    if (!/\d/.test(text)) hints.push("Add a measurable outcome or constraint like latency, scale, or cost.");
    if (!["first", "then", "finally", "because"].some((item) => text.includes(item))) hints.push("Structure the answer clearly: approach, reasoning, result.");

    if (!hints.length) {
        container.innerHTML = "<span class='muted'>Live Coach: your answer already has solid structure.</span>";
        return;
    }

    container.innerHTML = `<strong>Live Coach</strong>${hints.slice(0, 3).map((hint) => `<div>- ${escapeHtml(hint)}</div>`).join("")}`;
}

async function downloadReport(sessionId) {
    try {
        const response = await authFetchRaw(`${API_BASE}/interview/sessions/${sessionId}/report`);
        const blob = await response.blob();
        const url = URL.createObjectURL(blob);
        const link = document.createElement("a");
        link.href = url;
        link.download = `interview_debrief_${sessionId}.md`;
        document.body.appendChild(link);
        link.click();
        link.remove();
        URL.revokeObjectURL(url);
    } catch (err) {
        alert(err.message);
    }
}

function metricCard(label, value) {
    return `
        <div class="metric-card">
            <div class="metric-label">${escapeHtml(label)}</div>
            <div class="metric-value">${escapeHtml(String(value ?? "-"))}</div>
        </div>
    `;
}

function clampNumber(value, min, max) {
    if (Number.isNaN(value)) return min;
    return Math.max(min, Math.min(max, value));
}

function escapeHtml(str) {
    return String(str)
        .replaceAll("&", "&amp;")
        .replaceAll("<", "&lt;")
        .replaceAll(">", "&gt;")
        .replaceAll('"', "&quot;")
        .replaceAll("'", "&#039;");
}

async function initDbViewer() {
    if (!getToken()) {
        window.location.href = "/login.html";
        return;
    }

    document.getElementById("logoutBtn").addEventListener("click", logout);
    document.getElementById("dashboardBtn").addEventListener("click", () => window.location.href = "/dashboard.html");
    document.getElementById("closeModalBtn").addEventListener("click", () => document.getElementById("cellModal").classList.add("hidden"));

    const tabsContainer = document.getElementById("dbTabs");
    const statusEl = document.getElementById("dbStatus");
    const headerEl = document.getElementById("dbTableHeader");
    const bodyEl = document.getElementById("dbTableBody");

    try {
        statusEl.className = "status-box muted";
        statusEl.textContent = "Loading database tables...";
        
        const tables = await apiFetch(`${API_BASE}/admin/db/tables`);
        if (!tables || !tables.length) {
            statusEl.className = "status-box error";
            statusEl.textContent = "No database tables found or unauthorized.";
            return;
        }

        // Render Tabs
        tabsContainer.innerHTML = tables.map((t, idx) => `
            <div class="db-tab ${idx === 0 ? 'active' : ''}" data-table="${t.name}">
                ${escapeHtml(t.name.toUpperCase())} <span style="font-size:11px; opacity:0.7;">(${t.rowCount})</span>
            </div>
        `).join("");

        // Add Tab Listeners
        const tabElements = tabsContainer.querySelectorAll(".db-tab");
        tabElements.forEach((tab) => {
            tab.addEventListener("click", () => {
                tabElements.forEach(t => t.classList.remove("active"));
                tab.classList.add("active");
                loadTableData(tab.dataset.table);
            });
        });

        // Load First Table
        if (tables.length > 0) {
            loadTableData(tables[0].name);
        }

    } catch (err) {
        statusEl.className = "status-box error";
        statusEl.textContent = "Error loading tables: " + err.message;
    }

    async function loadTableData(tableName) {
        try {
            statusEl.className = "status-box muted";
            statusEl.textContent = `Loading records from table '${tableName}'...`;
            headerEl.innerHTML = "";
            bodyEl.innerHTML = "";

            const data = await apiFetch(`${API_BASE}/admin/db/tables/${tableName}`);
            if (data.error) {
                statusEl.className = "status-box error";
                statusEl.textContent = data.error;
                return;
            }

            statusEl.className = "status-box success";
            statusEl.textContent = `Loaded ${data.rows.length} record(s) from table '${tableName}' successfully. (Ordered by ID Desc, Limit 100)`;

            // Render Headers
            if (!data.columns || !data.columns.length) {
                headerEl.innerHTML = "<th>No columns</th>";
                bodyEl.innerHTML = "<tr><td style='text-align:center;'>No columns found in schema.</td></tr>";
                return;
            }
            
            headerEl.innerHTML = data.columns.map(col => `<th>${escapeHtml(col.toUpperCase())}</th>`).join("");

            // Render Rows
            if (!data.rows || !data.rows.length) {
                bodyEl.innerHTML = `<tr><td colspan="${data.columns.length}" style="text-align:center;" class="muted">Table is empty. No records found.</td></tr>`;
                return;
            }

            bodyEl.innerHTML = data.rows.map((row) => {
                const cells = data.columns.map((col) => {
                    const val = row[col];
                    if (val === null || val === undefined) {
                        return `<td class="muted">NULL</td>`;
                    }
                    const strVal = String(val);
                    if (strVal.length > 50) {
                        const cellId = `cell_${Math.random().toString(36).substr(2, 9)}`;
                        // Cache for full preview
                        window[cellId] = val;
                        return `<td>
                            <span>${escapeHtml(strVal.substring(0, 47))}...</span>
                            <span class="db-cell-expand" onclick="showFullCell('${cellId}', '${escapeHtml(col)}')">Expand</span>
                        </td>`;
                    }
                    return `<td>${escapeHtml(strVal)}</td>`;
                }).join("");
                return `<tr>${cells}</tr>`;
            }).join("");

        } catch (err) {
            statusEl.className = "status-box error";
            statusEl.textContent = `Error loading table '${tableName}': ` + err.message;
        }
    }
}

function showFullCell(cellId, columnName) {
    const rawVal = window[cellId];
    const modal = document.getElementById("cellModal");
    const title = document.getElementById("modalTitle");
    const content = document.getElementById("modalContent");

    title.textContent = `Field Detail: ${columnName.toUpperCase()}`;
    
    // Try pretty formatting if it is JSON
    let formatted = String(rawVal);
    try {
        if (formatted.trim().startsWith('{') || formatted.trim().startsWith('[')) {
            const parsed = JSON.parse(formatted);
            formatted = JSON.stringify(parsed, null, 4);
        }
    } catch (e) {
        // Not JSON, keep raw
    }

    content.textContent = formatted;
    modal.classList.remove("hidden");
}
