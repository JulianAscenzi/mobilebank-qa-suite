const state = {
  token: null,
  user: null,
  accounts: [],
  balanceMasked: false,
  currentBalance: null
};

const BIOMETRIC_TOKENS = {
  qa_primary: "bio-token-primary-001",
  qa_secondary: "bio-token-secondary-002",
  qa_low_balance: "bio-token-low-003",
  qa_locked: "bio-token-locked-004"
};

const el = (id) => document.getElementById(id);

function showError(targetId, message) {
  const box = el(targetId);
  box.textContent = message;
  box.classList.remove("hidden");
}

function hideBox(targetId) {
  el(targetId).classList.add("hidden");
}

function formatMoney(value, currency = "USD") {
  const num = Number(value ?? 0);
  return `${currency} ${num.toLocaleString("en-US", { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
}

async function apiFetch(path, options = {}) {
  const headers = {
    "Content-Type": "application/json",
    ...(options.headers || {})
  };
  if (state.token) {
    headers["Authorization"] = `Bearer ${state.token}`;
  }
  const resp = await fetch(path, { ...options, headers });
  const correlationId = resp.headers.get("X-Correlation-ID") || "";
  const data = await resp.json().catch(() => ({}));
  if (!resp.ok) {
    const err = new Error(data.message || `HTTP ${resp.status}`);
    err.status = resp.status;
    err.errorCode = data.errorCode || "ERR_HTTP";
    err.correlationId = data.correlationId || correlationId;
    throw err;
  }
  return { data, correlationId };
}

async function initHealth() {
  try {
    const { data } = await apiFetch("/api/v1/health");
    el("env-status").textContent = data.seededBugs ? "SEEDED BUGS ON" : "QA SUT CLEAN";
  } catch {
    el("env-status").textContent = "OFFLINE";
  }
}

async function onAuthenticated(auth) {
  state.token = auth.token;
  state.user = auth;
  el("login-view").classList.add("hidden");
  el("dashboard-view").classList.remove("hidden");
  el("welcome-user").textContent = auth.fullName || auth.username;
  el("auth-method-badge").textContent = auth.authMethod;
  await loadAccountsAndBalance();
}

async function loadAccountsAndBalance() {
  const { data: accounts } = await apiFetch("/api/v1/accounts");
  state.accounts = accounts;
  const select = el("from-account");
  select.innerHTML = "";
  accounts.forEach((acc) => {
    const option = document.createElement("option");
    option.value = acc.accountNumber;
    option.textContent = `${acc.accountNumber} (${acc.accountType})`;
    select.appendChild(option);
  });
  if (accounts.length > 0) {
    await refreshBalance(accounts[0].accountNumber);
  }
}

async function refreshBalance(accountNumber) {
  const { data } = await apiFetch(`/api/v1/accounts/${encodeURIComponent(accountNumber)}/balance`);
  state.currentBalance = data;
  el("active-account-label").textContent = data.accountNumber;
  renderBalance();
}

function renderBalance() {
  const data = state.currentBalance;
  if (!data) return;
  el("account-balance").textContent = state.balanceMasked
    ? "••••••"
    : formatMoney(data.balance, data.currency);
  el("remaining-limit").textContent = formatMoney(data.remainingDailyLimit, data.currency);
  el("btn-toggle-mask").textContent = state.balanceMasked ? "Show" : "Hide";
}

el("login-form").addEventListener("submit", async (e) => {
  e.preventDefault();
  hideBox("auth-error");
  try {
    const { data } = await apiFetch("/api/v1/auth/login", {
      method: "POST",
      body: JSON.stringify({
        username: el("username").value.trim(),
        password: el("password").value
      })
    });
    await onAuthenticated(data);
  } catch (err) {
    showError("auth-error", `${err.errorCode}: ${err.message}`);
  }
});

el("btn-biometric-open").addEventListener("click", () => {
  hideBox("auth-error");
  const username = el("username").value.trim() || "qa_primary";
  el("bio-target-user").textContent = username;
  el("biometric-modal").classList.remove("hidden");
});

el("btn-biometric-cancel").addEventListener("click", () => {
  el("biometric-modal").classList.add("hidden");
});

async function submitBiometric(valid) {
  const username = el("username").value.trim() || "qa_primary";
  const biometricToken = valid
    ? (BIOMETRIC_TOKENS[username] || "bio-token-primary-001")
    : "invalid-biometric-assertion";
  el("biometric-modal").classList.add("hidden");
  try {
    const { data } = await apiFetch("/api/v1/auth/biometric", {
      method: "POST",
      body: JSON.stringify({
        username,
        biometricToken,
        deviceId: "qa-mobile-web-01"
      })
    });
    await onAuthenticated(data);
  } catch (err) {
    showError("auth-error", `${err.errorCode}: ${err.message}`);
  }
}

el("btn-biometric-confirm").addEventListener("click", () => submitBiometric(true));
el("btn-biometric-fail").addEventListener("click", () => submitBiometric(false));

el("btn-toggle-mask").addEventListener("click", () => {
  state.balanceMasked = !state.balanceMasked;
  renderBalance();
});

el("btn-refresh-balance").addEventListener("click", async () => {
  const selected = el("from-account").value;
  if (selected) {
    await refreshBalance(selected);
  }
});

el("from-account").addEventListener("change", async (e) => {
  await refreshBalance(e.target.value);
});

el("transfer-form").addEventListener("submit", async (e) => {
  e.preventDefault();
  hideBox("transfer-error");
  hideBox("transfer-receipt");
  try {
    const { data } = await apiFetch("/api/v1/transfers", {
      method: "POST",
      body: JSON.stringify({
        fromAccountNumber: el("from-account").value,
        toAccountNumber: el("to-account").value.trim(),
        amount: Number(el("transfer-amount").value),
        reference: el("transfer-reference").value.trim()
      })
    });
    const box = el("transfer-receipt");
    box.textContent = `Transfer ${data.status}: ${formatMoney(data.amount, data.currency)} to ${data.toAccountNumber}. TxID=${data.transactionId} (CID=${data.correlationId})`;
    box.classList.remove("hidden");
    await refreshBalance(el("from-account").value);
  } catch (err) {
    showError("transfer-error", `${err.errorCode}: ${err.message}`);
  }
});

el("btn-logout").addEventListener("click", () => {
  state.token = null;
  state.user = null;
  state.accounts = [];
  state.currentBalance = null;
  el("dashboard-view").classList.add("hidden");
  el("login-view").classList.remove("hidden");
  hideBox("transfer-error");
  hideBox("transfer-receipt");
});

initHealth();
