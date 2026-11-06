"use strict";

(() => {
  const $ = (id) => document.getElementById(id);
  const icons = {
    grid: "M3 3h7v7H3z M14 3h7v7h-7z M3 14h7v7H3z M14 14h7v7h-7z",
    accounts: "M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2 M9 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8 M22 21v-2a4 4 0 0 0-3-3.87 M16 3.13a4 4 0 0 1 0 7.75",
    materials: "M3 7a2 2 0 0 1 2-2h5l2 2h7a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z M3 10h18",
    send: "m22 2-7 20-4-9-9-4z M22 2 11 13",
    message: "M21 11.5a8.4 8.4 0 0 1-.9 3.8 8.5 8.5 0 0 1-7.6 4.7 8.4 8.4 0 0 1-3.8-.9L3 21l1.9-5.7A8.4 8.4 0 0 1 4 11.5a8.5 8.5 0 0 1 4.7-7.6 8.4 8.4 0 0 1 3.8-.9h.5a8.5 8.5 0 0 1 8 8v.5z",
    key: "M15.5 7.5a4 4 0 1 1-5.7 5.7L3 20v2h4v-3h3l3.3-3.3 M15.5 7.5h.01",
    users: "M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2 M9 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8 M23 21v-2a4 4 0 0 0-3-3.87 M17 3.13a4 4 0 0 1 0 7.75",
    shield: "m12 3 9 4v5c0 5-9 9-9 9s-9-4-9-9V7z m-4 9 3 3 5-6",
    settings: "M12 8a4 4 0 1 0 0 8 4 4 0 0 0 0-8 M9 3l-1 3-3 1-2 3 2 2-1 4 3 2 3-1 2 3 3-1 1-3 3-1 2-3-2-2 1-4-3-2-3 1-2-3z",
    refresh: "M20 7v5h-5 M4 17v-5h5 M6.1 6.1A8 8 0 0 1 20 12 M4 12a8 8 0 0 0 13.9 5.9",
    menu: "M4 6h16 M4 12h16 M4 18h16",
    close: "m6 6 12 12 M6 18 18 6",
    plus: "M12 5v14 M5 12h14",
    arrow: "M5 12h14 m-5-5 5 5-5 5",
    check: "m5 12 4 4L19 6",
    clock: "M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18 M12 7v5l3 2",
    image: "M4 3h16a1 1 0 0 1 1 1v16a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1 M3 16l5-5 4 4 4-6 5 7 M8 7h.01",
    video: "M3 5h18v14H3z m7 4 5 3-5 3z",
    search: "M10.5 3a7.5 7.5 0 1 0 0 15 7.5 7.5 0 0 0 0-15 m5.5 13 5 5",
    external: "M14 3h7v7 M10 14 21 3 M10 3H4a1 1 0 0 0-1 1v16a1 1 0 0 0 1 1h16a1 1 0 0 0 1-1v-6",
    qr: "M3 3h6v6H3z M15 3h6v6h-6z M3 15h6v6H3z M15 15h3v3h3v3h-6z M21 12h-3 M12 3v3 M12 9v6h3 M3 12h3",
    alert: "m12 3 10 18H2z M12 9v5 M12 17h.01",
    copy: "M9 9h12v12H9z M15 9V3H3v12h6",
    logout: "M9 3H4v18h5 M9 12h12 m-5-5 5 5-5 5",
    lock: "M5 10h14v11H5z M8 10V7a4 4 0 0 1 8 0v3 M12 14v3",
    info: "M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18 M12 11v6 M12 7h.01"
  };
  function icon(name) {
    const svg = document.createElementNS("http://www.w3.org/2000/svg", "svg");
    for (const [key, value] of Object.entries({ viewBox: "0 0 24 24", fill: "none", stroke: "currentColor", "stroke-width": "1.6", "stroke-linecap": "round", "stroke-linejoin": "round", "aria-hidden": "true" })) svg.setAttribute(key, value);
    const path = document.createElementNS("http://www.w3.org/2000/svg", "path");
    path.setAttribute("d", icons[name] || icons.grid);
    svg.append(path);
    return svg;
  }
  function el(tag, attrs = {}, ...children) {
    const element = document.createElement(tag);
    for (const [key, value] of Object.entries(attrs)) {
      if (value === undefined || value === null) continue;
      if (key === "class") element.className = value;
      else if (key === "text") element.textContent = String(value);
      else if (key.startsWith("on")) element.addEventListener(key.slice(2), value);
      else if (key in element && !key.startsWith("aria-")) element[key] = value;
      else element.setAttribute(key, String(value));
    }
    for (const child of children.flat()) {
      if (child !== null && child !== undefined) element.append(child instanceof Node ? child : document.createTextNode(String(child)));
    }
    return element;
  }
  function button(text, handler, kind = "secondary", iconName, attrs = {}) {
    return el("button", { type: "button", class: `button ${kind}`, onclick: handler, ...attrs }, iconName ? icon(iconName) : null, el("span", { text }));
  }
  const textButton = (text, handler, name = "arrow") => el("button", { type: "button", class: "text-button", onclick: handler }, text, icon(name));
  const state = { user: null, csrf: "", view: "overview", accounts: [], materials: [], tasks: [], keys: [], users: [], renderVersion: 0, sessionVersion: 0 };
  let modalCleanup = null;
  let modalVersion = 0;
  let isLoggingOut = false;
  const views = {
    overview: { title: "工作概览", eyebrow: "WORKSPACE OVERVIEW", description: "把创作的每一步，安排得更从容。" },
    accounts: { title: "平台账号", eyebrow: "CONNECTED ACCOUNTS", description: "连接你的平台账号，让创作抵达更多人。" },
    materials: { title: "素材库", eyebrow: "CONTENT LIBRARY", description: "整理每一份好素材，为下一次创作做好准备。" },
    tasks: { title: "发布与任务", eyebrow: "PUBLISH & TASKS", description: "从准备到发布，每一步进展都清晰可见。" },
    interactions: { title: "评论与私信", eyebrow: "COMMENTS & MESSAGES", description: "查看互动上下文，回复每一份关心。" },
    keys: { title: "API 密钥", eyebrow: "API & INTEGRATIONS", description: "将你的创作空间连接到支持 MCP 的应用。" },
    users: { title: "用户管理", eyebrow: "USER MANAGEMENT", description: "为创作者开通独立空间，管理账号的使用权限。" }
  };
  const statusLabels = {
    active: ["已连接", "success"], valid: ["已连接", "success"], invalid: ["需要重新连接", "danger"], expired: ["已过期", "warning"], inactive: ["已停用", "danger"],
    queued: ["等待发布", "purple"], running: ["发布中", "purple"], succeeded: ["发布成功", "success"], failed: ["发布失败", "danger"], partial: ["部分成功", "warning"], unknown: ["结果待核实", "warning"],
    pending: ["等待扫码", "purple"], new: ["等待扫码", "purple"], scanned: ["已扫码，等待确认", "purple"], confirmed: ["连接成功", "success"], verification_required: ["需要安全验证", "warning"], verifying: ["正在验证", "purple"], account_pending: ["正在确认账号", "purple"]
  };
  function statusBadge(status) {
    const [label, kind] = statusLabels[status] || [status ? String(status) : "待确认", ""];
    return el("span", { class: `badge ${kind}` }, el("span", { class: "badge-dot" }), label);
  }
  const platformName = (platform) => ({ douyin: "抖音", xhs: "小红书" }[platform] || String(platform || "平台"));
  function platformLogo(platform) { return el("span", { class: `platform-logo ${platform === "douyin" ? "douyin-logo" : "xhs-logo"}`, "aria-hidden": "true", text: platform === "douyin" ? "♪" : "小红书" }); }
  function accountAvatar(account) {
    const fallback = platformLogo(account.platform);
    const url = safeUrl(account.avatar_url);
    if (!url) return fallback;
    const image = el("img", { class: "account-avatar", alt: `${account.nickname || "账号"}的头像`, width: 38, height: 38, referrerpolicy: "no-referrer" });
    image.addEventListener("error", () => image.replaceWith(fallback), { once: true });
    image.src = url;
    return image;
  }
  function date(value, short = false) {
    if (!value) return "—";
    const parsed = new Date(value);
    return Number.isNaN(parsed.getTime()) ? "—" : new Intl.DateTimeFormat("zh-CN", { month: "2-digit", day: "2-digit", ...(short ? {} : { hour: "2-digit", minute: "2-digit" }) }).format(parsed);
  }
  function safeUrl(value) {
    try { const url = new URL(String(value)); return ["http:", "https:"].includes(url.protocol) && !url.username && !url.password ? url.href : null; } catch { return null; }
  }
  const unwrap = (data, field) => data?.[field] || data;
  class ApiError extends Error { constructor(message, code, status) { super(message); this.code = code; this.status = status; } }
  async function api(path, { method = "GET", body, signal } = {}) {
    const session = state.sessionVersion;
    const headers = { Accept: "application/json" };
    if (body !== undefined) headers["Content-Type"] = "application/json";
    if (method !== "GET" && method !== "HEAD" && state.csrf) headers["X-CSRF-Token"] = state.csrf;
    let response;
    try { response = await fetch(path, { method, headers, credentials: "same-origin", cache: "no-store", ...(body === undefined ? {} : { body: JSON.stringify(body) }), signal }); }
    catch (error) { if (error.name === "AbortError") throw error; throw new ApiError("暂时无法连接服务，请检查网络后重试。", "network_error", 0); }
    let data = {};
    try { data = await response.json(); } catch { /* An empty success response is valid for deletion. */ }
    if (!response.ok) {
      if (response.status === 401 && state.user && session === state.sessionVersion) showLogin("登录已失效，请重新登录。");
      const message = typeof data?.error?.message === "string" ? data.error.message : response.status === 403 ? "当前操作未获允许，请刷新页面后重试。" : "操作暂未完成，请稍后重试。";
      throw new ApiError(message, data?.error?.code || "request_failed", response.status);
    }
    return data;
  }
  function toast(message, error = false) {
    const item = el("div", { class: `toast${error ? " error" : ""}`, role: error ? "alert" : "status" }, el("span", {}, icon(error ? "alert" : "check")), el("p", { text: message }));
    const dismiss = el("button", { class: "icon-button", type: "button", "aria-label": "关闭提示", onclick: () => item.remove() }, icon("close"));
    item.append(dismiss); $("toast-region").append(item);
    setTimeout(() => item.remove(), error ? 9000 : 5000);
  }
  function formError() { return el("p", { class: "form-error", role: "alert", hidden: true }); }
  async function busy(buttonNode, action, errorNode) {
    if (buttonNode.disabled) return;
    buttonNode.disabled = true;
    try { await action(); }
    catch (error) {
      if (error.name === "AbortError") return;
      if (errorNode?.isConnected) { errorNode.textContent = error.message; errorNode.hidden = false; }
      else if (state.user) toast(error.message, true);
    } finally { buttonNode.disabled = false; }
  }
  function field(label, input, help) {
    const id = input.id || `field-${++field.counter}`; input.id = id;
    const helpNode = help ? el("small", { id: `${id}-help`, class: "field-help", text: help }) : null;
    if (helpNode) input.setAttribute("aria-describedby", helpNode.id);
    return el("div", { class: "field" }, el("label", { htmlFor: id, text: label }), input, helpNode);
  }
  field.counter = 0;
  function makeSelect(options, attrs = {}) { return el("select", attrs, options.map(([value, label]) => el("option", { value, text: label }))); }
  function openDialog(title, description = "", large = false) {
    clearModal();
    $("app-dialog").classList.toggle("large", large);
    $("dialog-title").textContent = title; $("dialog-description").textContent = description;
    $("dialog-description").hidden = !description;
    if (!$("app-dialog").open) $("app-dialog").showModal();
    return $("dialog-body");
  }
  function clearModal() { modalVersion++; if (modalCleanup) modalCleanup(); modalCleanup = null; $("dialog-body").replaceChildren(); }
  function closeDialog() { clearModal(); $("app-dialog").close(); }
  function footer(...actions) { return el("div", { class: "dialog-footer" }, ...actions); }
  function empty(title, message, iconName, action, compact = false) {
    return el("div", { class: `empty-state${compact ? " compact" : ""}` }, el("div", { class: "empty-icon" }, icon(iconName)), el("h3", { text: title }), el("p", { text: message }), action);
  }
  const loading = () => el("div", { class: "loading-state", role: "status" }, el("span", { class: "spinner" }), "正在载入你的工作空间…");
  function panel(title, subtitle, content, action) {
    return el("section", { class: "panel" }, el("div", { class: "panel-header" }, el("div", {}, el("h2", { text: title }), subtitle ? el("p", { text: subtitle }) : null), action), content);
  }
  function table(headers, rows) {
    return el("div", { class: "table-wrap" }, el("table", {}, el("thead", {}, el("tr", {}, headers.map((h, i) => el("th", { scope: "col", class: i === headers.length - 1 ? "table-right" : "", text: h })))), el("tbody", {}, rows)));
  }
  const td = (...children) => el("td", {}, ...children);
  const byRecent = (items) => [...items].sort((a, b) => String(b.created_at || "").localeCompare(String(a.created_at || "")));
  function accountName(id) { return state.accounts.find((a) => a.id === id)?.nickname || id; }

  function showLogin(message = "") {
    state.sessionVersion++; state.renderVersion++; state.user = null; state.csrf = "";
    state.accounts = []; state.materials = []; state.tasks = []; state.keys = []; state.users = [];
    closeDialog(); closeSidebar();
    $("view-content").replaceChildren(); $("toast-region").replaceChildren();
    $("boot-screen").hidden = true; $("app-shell").hidden = true; $("login-screen").hidden = false;
    $("login-password").value = "";
    $("login-error").textContent = message; $("login-error").hidden = !message;
    document.title = "登录 · CreatorBridge";
  }
  function establishSession(data) {
    state.user = data.user; state.csrf = data.csrf_token; state.sessionVersion++;
    $("login-form").reset(); $("login-error").hidden = true;
    $("login-screen").hidden = true; $("boot-screen").hidden = true; $("app-shell").hidden = false;
    $("profile-name").textContent = state.user.username;
    $("profile-role").textContent = state.user.role === "admin" ? "空间管理员" : "创作者";
    const initial = String(state.user.username || "C").slice(0, 1).toUpperCase();
    $("profile-avatar").textContent = initial; $("topbar-avatar").textContent = initial;
    $("admin-nav").hidden = state.user.role !== "admin";
    navigate("overview");
  }
  async function navigate(name) {
    if (!state.user) return;
    if (!views[name] || (name === "users" && state.user.role !== "admin")) name = "overview";
    state.view = name; closeSidebar();
    document.querySelectorAll("[data-view]").forEach((item) => {
      item.classList.toggle("active", item.dataset.view === name);
      if (item.dataset.view === name) item.setAttribute("aria-current", "page"); else item.removeAttribute("aria-current");
    });
    const view = views[name];
    $("breadcrumb-title").textContent = view.title;
    $("page-title").textContent = name === "overview" ? `你好，${state.user.username}` : view.title;
    $("page-description").textContent = view.description; $("page-eyebrow").textContent = view.eyebrow;
    document.title = `${view.title} · CreatorBridge`;
    $("page-actions").replaceChildren();
    if (name === "overview" || name === "tasks") $("page-actions").append(button("新建发布", openPublish, "primary", "plus"));
    if (name === "overview") $("page-actions").prepend(button("连接账号", openLogin, "secondary", "qr"));
    if (name === "accounts") $("page-actions").append(button("连接平台账号", openLogin, "primary", "plus"));
    if (name === "materials") $("page-actions").append(button("登记素材", openMaterial, "primary", "plus"));
    if (name === "keys") $("page-actions").append(button("创建密钥", openKey, "primary", "plus"));
    if (name === "users") $("page-actions").append(button("创建用户", openUser, "primary", "plus"));
    const version = ++state.renderVersion;
    $("view-content").replaceChildren(loading()); $("view-content").setAttribute("aria-busy", "true");
    const resources = { overview: ["accounts", "materials", "tasks"], accounts: ["accounts"], materials: ["materials"], tasks: ["tasks", "accounts"], interactions: ["accounts"], keys: ["keys"], users: ["users"] }[name];
    try {
      const results = await Promise.all(resources.map((key) => api(`/api/${key}`)));
      if (version !== state.renderVersion || !state.user) return;
      resources.forEach((key, i) => { state[key] = Array.isArray(results[i][key]) ? results[i][key] : []; });
      if (resources.includes("accounts")) updateAccountCount();
      $("view-content").replaceChildren({ overview: renderOverview, accounts: renderAccounts, materials: renderMaterials, tasks: renderTasks, interactions: renderInteractions, keys: renderKeys, users: renderUsers }[name]());
    } catch (error) {
      if (version !== state.renderVersion || !state.user) return;
      $("view-content").replaceChildren(el("div", { class: "error-state", role: "alert" }, el("span", {}, icon("alert")), el("div", {}, el("h3", { text: "暂时没有载入成功" }), el("p", { text: error.message }), button("重新载入", () => navigate(name), "secondary small", "refresh"))));
    } finally { if (version === state.renderVersion) $("view-content").setAttribute("aria-busy", "false"); }
  }
  function renderInteractions() {
    if (!state.accounts.length) return empty("先连接平台账号", "连接抖音或小红书账号后，即可查看评论与私信。", "message", button("连接账号", openLogin, "primary"));
    const version = state.renderVersion, session = state.sessionVersion;
    let sequence = 0, selected = null;
    const account = makeSelect(state.accounts.map(a => [a.id, `${a.nickname} · ${a.platform === "douyin" ? "抖音" : "小红书"}`]), { id: "interaction-account" });
    const mode = makeSelect([["comments", "作品评论"], ["messages", "私信会话"]], { id: "interaction-mode" });
    const list = el("div", { class: "interaction-list" }), detail = el("div", { class: "interaction-detail" }), composer = el("div", { class: "interaction-composer" });
    const valid = ticket => state.user && session === state.sessionVersion && version === state.renderVersion && ticket === sequence;
    const query = (path, values) => api(`/api/interactions/${path}?${new URLSearchParams(values)}`);
    function reset() { sequence++; selected = null; list.replaceChildren(); detail.replaceChildren(); composer.replaceChildren(); read.textContent = mode.value === "comments" ? "读取作品" : "读取会话"; }
    function pagination(container, result, action) {
      if (result.next_cursor !== null && result.next_cursor !== undefined && result.has_more !== false) container.append(button(result.has_more === null ? "尝试下一页" : "下一页", () => action(result.next_cursor), "secondary small", "arrow"));
    }
    async function loadRoots(cursor = "") {
      const ticket = ++sequence, aid = account.value, kind = mode.value;
      selected = null; composer.replaceChildren(); detail.replaceChildren(); list.replaceChildren(loading());
      try {
        const result = await query(kind === "comments" ? "content" : "conversations", { account_id: aid, cursor });
        if (!valid(ticket)) return;
        list.replaceChildren();
        if (!result.items.length) list.append(el("p", { class: "muted", text: kind === "comments" ? "这一页没有作品。" : "这一页没有私信会话。" }));
        result.items.forEach(item => {
          const title = kind === "comments" ? (item.title || item.id) : (item.peer_name || item.peer_id || item.id);
          list.append(el("article", { class: "interaction-root" }, button(title, () => loadDetail(item), "secondary"),
            el("small", { class: "muted", text: kind === "comments" ? `${item.comment_count ?? 0} 条评论` : (item.last_message || "查看历史消息") })));
        });
        pagination(list, result, loadRoots);
      } catch (error) { if (valid(ticket)) list.replaceChildren(el("p", { class: "form-error", role: "alert", text: error.message })); }
    }
    async function loadDetail(item, cursor = "", parent = null) {
      const ticket = ++sequence, aid = account.value, kind = mode.value;
      selected = item; composer.replaceChildren(); detail.replaceChildren(loading());
      try {
        const values = kind === "comments" ? { account_id: aid, content_id: item.id, xsec_token: item.xsec_token || "", cursor } : { account_id: aid, conversation_id: item.id, cursor };
        if (parent) values.comment_id = parent.id;
        const result = await query(kind === "comments" ? (parent ? "comment-replies" : "comments") : "messages", values);
        if (!valid(ticket)) return;
        detail.replaceChildren(el("h3", { text: kind === "comments" ? (item.title || "作品评论") : (item.peer_name || "私信消息") }));
        if (parent) detail.append(button("返回评论", () => loadDetail(item), "secondary small"));
        if (!result.items.length) detail.append(el("p", { class: "muted", text: "这一页没有消息。" }));
        result.items.forEach(row => {
          const actions = el("div", { class: "interaction-row-actions" });
          if (kind === "comments") {
            actions.append(button("回复", () => compose(row), "secondary small"));
            if (!parent && row.reply_count > 0) actions.append(button(`查看 ${row.reply_count} 条回复`, () => loadDetail(item, "", row), "secondary small"));
          }
          detail.append(el("article", { class: "interaction-message" }, el("strong", { text: row.author?.nickname || row.sender_id || "用户" }),
            el("p", { class: "interaction-text", text: row.text || (row.type !== undefined ? `[${row.type} 类型消息]` : "") }), actions));
        });
        if (kind === "messages") detail.append(button("回复此会话", () => compose(null), "primary", "send"));
        pagination(detail, result, next => loadDetail(item, next, parent));
      } catch (error) { if (valid(ticket)) detail.replaceChildren(el("p", { class: "form-error", role: "alert", text: error.message })); }
    }
    function compose(comment) {
      const ticket = sequence, aid = account.value, item = selected, kind = mode.value;
      let key = crypto.randomUUID(), record = null, inFlight = false;
      const text = el("textarea", { id: "interaction-reply", rows: 4, maxLength: 1000, required: true, placeholder: "写下回复…" });
      const feedback = el("p", { role: "status", class: "interaction-result" });
      const check = button("查询回复状态", async () => {
        if (!record?.id || !valid(ticket)) return;
        await busy(check, async () => { const result = await api(`/api/interactions/replies/${encodeURIComponent(record.id)}`); if (valid(ticket)) showResult(result); });
      }, "secondary small");
      check.hidden = true;
      function showResult(result) {
        record = result; check.hidden = false;
        const labels = { succeeded: "回复已发送", unknown: "结果待确认，可查询回复状态；此记录不会自动重发。", sending: "正在发送，可查询回复状态。", failed: result.error?.message || "平台未接受此回复。" };
        feedback.textContent = labels[result.status] || "请查询回复状态。";
        text.readOnly = true; send.disabled = true;
      }
      const send = button("发送回复", null, "primary", "send", { type: "submit" });
      const form = el("form", {}, el("h3", { text: comment ? `回复 ${comment.author?.nickname || "评论"}` : `回复 ${item.peer_name || "此会话"}` }),
        comment ? el("blockquote", { class: "interaction-text", text: comment.text }) : null,
        field("回复内容", text), feedback, el("div", { class: "interaction-row-actions" }, send, check));
      form.addEventListener("submit", async event => {
        event.preventDefault();
        if (inFlight || record || !text.value.trim() || !valid(ticket)) return;
        inFlight = true; send.disabled = true;
        const payload = { account_id: aid, text: text.value, idempotency_key: key, ...(kind === "comments" ? { content_id: item.id, comment_id: comment.id } : { conversation_id: item.id }) };
        try {
          const result = await api(`/api/interactions/${kind === "comments" ? "reply-comment" : "reply-message"}`, { method: "POST", body: payload });
          if (valid(ticket)) showResult(result);
        } catch (error) {
          if (valid(ticket)) { feedback.textContent = `${error.message} 再次点击将核对原请求，不会创建另一条回复。`; send.disabled = false; }
        } finally { inFlight = false; }
      });
      composer.replaceChildren(form); text.focus();
    }
    const read = button("读取作品", () => loadRoots(), "primary", "refresh");
    account.addEventListener("change", reset); mode.addEventListener("change", reset);
    return el("div", {}, panel("互动账号", "选择账号和互动类型，读取后逐条回复。", el("div", { class: "interaction-controls" }, field("平台账号", account), field("互动类型", mode), read)),
      el("div", { class: "interaction-columns" }, panel("作品与会话", "", list), panel("互动内容", "", detail)), composer);
  }
  function updateAccountCount() { $("nav-account-count").textContent = state.accounts.length; $("nav-account-count").hidden = !state.accounts.length; }
  function metric(label, value, subtitle, iconName, kind = "") {
    return el("div", { class: "metric-card" }, el("div", { class: "metric-top" }, el("span", { class: "metric-label", text: label }), el("span", { class: `metric-icon ${kind}` }, icon(iconName))), el("strong", { class: "metric-value", text: value }), el("small", { class: "metric-sub", text: subtitle }));
  }
  function renderOverview() {
    const active = state.accounts.filter((a) => a.status === "active" || a.status === "valid").length;
    const pending = state.tasks.filter((t) => ["queued", "running"].includes(t.status)).length;
    const success = state.tasks.filter((t) => t.status === "succeeded").length;
    const metrics = el("div", { class: "metrics-grid" }, metric("平台账号", state.accounts.length, `${active} 个账号已连接`, "accounts"), metric("素材总数", state.materials.length, "随时准备好下一次创作", "materials", "blue"), metric("进行中任务", pending, "等待发布与正在发布", "clock", "amber"), metric("成功任务", success, "已全部发布成功的任务", "check", "green"));
    const platformRows = ["douyin", "xhs"].map((p) => {
      const accounts = state.accounts.filter((a) => a.platform === p);
      return el("div", { class: "platform-row" }, platformLogo(p), el("div", { class: "platform-info" }, el("strong", { text: platformName(p) }), el("small", { text: accounts.length ? `${accounts.filter((a) => a.status === "active").length} 个账号连接正常` : "连接账号，开启平台创作" })), el("span", { class: "platform-value" }, el("strong", { text: accounts.length }), "个账号"));
    });
    const steps = [["01", "连接创作账号", "扫码即可连接你的平台账号", "accounts"], ["02", "准备发布素材", "登记图片或视频的素材地址", "materials"], ["03", "开启内容发布", "选择账号和素材，确认发布", "tasks"]];
    const quick = el("div", { class: "panel-body quick-start" }, steps.map(([n, title, desc, target]) => el("div", { class: "quick-step" }, el("span", { class: "step-number", text: n }), el("div", {}, el("strong", { text: title }), el("p", { text: desc })), textButton("前往", () => navigate(target)))));
    const columns = el("div", { class: "overview-columns" }, panel("已连接平台", "你的内容，可以从这里抵达更多地方", el("div", { class: "panel-body" }, platformRows), textButton("管理账号", () => navigate("accounts"))), panel("创作，三步就绪", "让每一次发布都有条不紊", quick));
    const strip = el("div", { class: "info-strip" }, el("span", { class: "metric-icon" }, icon("key")), el("div", {}, el("strong", { text: "让你的 AI 助手，也加入创作流程" }), el("p", { text: "创建专属 API 密钥，将 CreatorBridge 连接到支持 MCP 的应用。" })), textButton("配置连接", () => navigate("keys")));
    const recent = byRecent(state.tasks).slice(0, 5);
    return el("div", {}, metrics, columns, strip, panel("最近发布任务", "创作进展，一目了然", recent.length ? taskTable(recent) : empty("你的下一次发布，从这里开始", "连接账号、准备素材后，就可以创建第一条发布任务。", "send", button("创建第一条任务", openPublish, "secondary small", "plus"), true), textButton("全部任务", () => navigate("tasks"))));
  }
  function renderAccounts() {
    if (!state.accounts.length) return panel("我的平台账号", "使用平台 App 扫码连接", empty("把你的第一个账号连接进来", "支持抖音与小红书。使用对应平台 App 扫码，即可在这里管理账号与发布内容。", "accounts", button("连接平台账号", openLogin, "primary", "plus")));
    const body = el("div");
    const search = el("input", { type: "search", placeholder: "搜索账号昵称或平台…", "aria-label": "搜索平台账号" });
    const draw = () => {
      const q = search.value.trim().toLowerCase();
      const accounts = state.accounts.filter((a) => `${a.nickname} ${a.external_id} ${platformName(a.platform)}`.toLowerCase().includes(q));
      body.replaceChildren(accounts.length ? table(["账号", "平台", "连接状态", "最近更新", "操作"], accounts.map((a) => {
        const refresh = textButton("刷新状态", () => busy(refresh, async () => {
          const session = state.sessionVersion;
          const account = unwrap(await api(`/api/accounts/${encodeURIComponent(a.id)}/refresh`, { method: "POST", body: {} }), "account");
          if (session !== state.sessionVersion) return;
          state.accounts = state.accounts.map((x) => x.id === a.id ? account : x); draw(); toast("账号状态已更新。");
        }), "refresh");
        return el("tr", {}, td(el("div", { class: "account-cell" }, accountAvatar(a), el("div", {}, el("strong", { class: "row-primary", text: a.nickname || "未命名账号" }), el("span", { class: "row-secondary", text: `平台 ID · ${a.external_id || "—"}` })))), td(platformName(a.platform)), td(statusBadge(a.status)), td(el("span", { class: "muted", text: date(a.updated_at) })), td(el("div", { class: "cell-actions" }, refresh)));
      })) : empty("没有找到匹配的账号", "试试其他昵称或平台名称。", "search", null, true));
    };
    search.addEventListener("input", draw); draw();
    return panel("我的平台账号", "扫码连接后，可随时刷新账号状态", el("div", {}, el("div", { class: "toolbar" }, el("div", { class: "search-field" }, icon("search"), search), el("span", { class: "toolbar-right", text: `共 ${state.accounts.length} 个账号` })), body));
  }

  function renderMaterials() {
    if (!state.materials.length) return panel("我的素材", "把图片和视频收纳在一起", empty("为下一个灵感，准备好素材", "登记可访问的图片或视频地址，发布时即可直接选择。", "materials", button("登记第一份素材", openMaterial, "primary", "plus")));
    const content = el("div");
    const search = el("input", { type: "search", placeholder: "搜索素材名称…", "aria-label": "搜索素材" });
    const filter = makeSelect([["all", "全部类型"], ["image", "图片"], ["video", "视频"]], { class: "filter-select", "aria-label": "按素材类型筛选" });
    const draw = () => {
      const matches = byRecent(state.materials).filter((m) => String(m.name).toLowerCase().includes(search.value.toLowerCase()) && (filter.value === "all" || m.kind === filter.value));
      content.replaceChildren(matches.length ? table(["素材名称", "类型", "素材地址", "登记时间", "操作"], matches.map((m) => {
        const url = safeUrl(m.url);
        return el("tr", {}, td(el("div", { class: "material-cell" }, el("span", { class: `material-icon ${m.kind}` }, icon(m.kind === "video" ? "video" : "image")), el("strong", { class: "row-primary", text: m.name }))), td(el("span", { class: "badge", text: m.kind === "video" ? "视频" : "图片" })), td(el("span", { class: "material-link muted", text: m.url })), td(el("span", { class: "muted", text: date(m.created_at) })), td(el("div", { class: "cell-actions" }, url ? el("a", { class: "text-button", href: url, target: "_blank", rel: "noopener noreferrer", "aria-label": `在新标签页查看素材：${m.name}` }, "查看", icon("external")) : el("span", { class: "muted", text: "地址不可用" }))));
      })) : empty("没有找到匹配的素材", "调整搜索内容或素材类型，再试一次。", "search", null, true));
    };
    search.addEventListener("input", draw); filter.addEventListener("change", draw); draw();
    return panel("我的素材", "按需整理，发布时轻松调用", el("div", {}, el("div", { class: "toolbar" }, el("div", { class: "search-field" }, icon("search"), search), filter, el("span", { class: "toolbar-right", text: `共 ${state.materials.length} 份素材` })), content));
  }
  function openMaterial() {
    const body = openDialog("登记素材", "将准备好的图片或视频，收进你的素材库。");
    const name = el("input", { required: true, maxLength: 200, placeholder: "例如：秋日穿搭 · 第一张" });
    const kind = makeSelect([["image", "图片"], ["video", "视频"]]);
    const url = el("input", { type: "url", required: true, placeholder: "https://example.com/your-material.jpg" });
    const error = formError();
    const form = el("form", {}, el("div", { class: "form-stack" }, field("素材名称", name), field("素材类型", kind), field("素材地址", url, "请提供可公开下载的 HTTP 或 HTTPS 地址。"), error));
    const save = button("登记素材", null, "primary", "plus", { type: "submit" });
    form.append(footer(button("取消", closeDialog), save));
    form.addEventListener("submit", (event) => { event.preventDefault(); busy(save, async () => {
      if (!safeUrl(url.value)) throw new Error("请填写不含账号密码的有效 HTTP 或 HTTPS 地址。");
      const session = state.sessionVersion;
      await api("/api/materials", { method: "POST", body: { name: name.value.trim(), kind: kind.value, url: url.value.trim() } });
      if (session !== state.sessionVersion) return;
      if (form.isConnected && $("app-dialog").open) closeDialog();
      toast("素材已登记，随时可以用于发布。"); navigate("materials");
    }, error); });
    body.append(form); name.focus();
  }

  function taskTable(tasks) {
    return table(["发布任务", "账号数量", "任务状态", "创建时间", "操作"], tasks.map((task) => el("tr", {}, td(el("strong", { class: "row-primary", text: task.title || task.payload?.title || "发布任务" }), el("span", { class: "row-secondary", text: task.id })), td(el("span", { class: "muted", text: Array.isArray(task.jobs) ? `${task.jobs.length} 个账号` : "—" })), td(statusBadge(task.status)), td(el("span", { class: "muted", text: date(task.created_at) })), td(el("div", { class: "cell-actions" }, textButton("查看详情", () => openTask(task.id)))))));
  }
  function renderTasks() {
    if (!state.tasks.length) return panel("发布任务", "从这里，开启内容的下一站", empty("还没有发布任务", "选择平台账号与素材，检查内容后确认发布。任务进展会显示在这里。", "send", button("新建发布任务", openPublish, "primary", "plus")));
    const body = el("div");
    const filter = makeSelect([["all", "全部任务"], ["queued", "等待发布"], ["running", "发布中"], ["succeeded", "发布成功"], ["partial", "部分成功"], ["failed", "发布失败"], ["unknown", "结果待核实"]], { class: "filter-select", "aria-label": "按任务状态筛选" });
    const draw = () => { const tasks = byRecent(state.tasks).filter((t) => filter.value === "all" || t.status === filter.value); body.replaceChildren(tasks.length ? taskTable(tasks) : empty("这个状态下还没有任务", "可以选择其他任务状态查看。", "send", null, true)); };
    filter.addEventListener("change", draw); draw();
    return panel("全部发布任务", "查看每个账号的发布进展与结果", el("div", {}, el("div", { class: "toolbar" }, filter, el("span", { class: "toolbar-right", text: `共 ${state.tasks.length} 条任务` })), body));
  }
  function checklist(items, label, describe) {
    const group = el("div", { class: "checklist", role: "group", "aria-label": label });
    for (const item of items) group.append(el("label", { class: "check-row" }, el("input", { type: "checkbox", value: item.id }), el("span", {}, el("strong", { text: describe(item) }), el("small", { text: item.platform ? platformName(item.platform) : item.kind === "video" ? "视频" : "图片" }))));
    return group;
  }
  const selected = (group) => [...group.querySelectorAll("input:checked")].map((input) => input.value);
  async function openPublish() {
    const body = openDialog("新建发布", "选择内容与目标账号，在下一步检查并确认。", true);
    body.append(loading());
    let canceled = false; modalCleanup = () => { canceled = true; };
    try {
      const [accounts, materials] = await Promise.all([api("/api/accounts"), api("/api/materials")]);
      if (canceled || !state.user) return;
      state.accounts = accounts.accounts || []; state.materials = materials.materials || []; updateAccountCount();
      body.replaceChildren();
      if (!state.accounts.length || !state.materials.length) {
        body.append(empty("再准备一步，就可以发布了", !state.accounts.length ? "请先连接至少一个平台账号，再创建发布任务。" : "请先登记图片或视频素材，再创建发布任务。", !state.accounts.length ? "accounts" : "materials", button(!state.accounts.length ? "去连接账号" : "去登记素材", () => { closeDialog(); navigate(!state.accounts.length ? "accounts" : "materials"); }, "primary")));
        return;
      }
      const kind = makeSelect([["image", "图文内容"], ["video", "视频内容"]]);
      const title = el("input", { required: true, maxLength: 100, placeholder: "为这次创作写一个标题" });
      const description = el("textarea", { required: true, maxLength: 5000, placeholder: "分享你的故事、想法或创作说明…", rows: 4 });
      const accountsGroup = checklist(state.accounts, "选择发布账号", (a) => a.nickname || a.external_id);
      const materialWrap = el("div"); let materialsGroup;
      const cover = makeSelect([["", "不指定封面"], ...state.materials.filter((m) => m.kind === "image").map((m) => [m.id, m.name])]);
      const coverField = field("视频封面", cover, "发布抖音视频时，需要选择一张图片作为封面。"); coverField.hidden = true;
      function drawMaterials() {
        const items = state.materials.filter((m) => m.kind === kind.value);
        materialsGroup = checklist(items, "选择发布素材", (m) => m.name);
        materialWrap.replaceChildren(items.length ? materialsGroup : el("div", { class: "notice", text: kind.value === "video" ? "素材库里还没有视频，请先登记视频素材。" : "素材库里还没有图片，请先登记图片素材。" }));
        coverField.hidden = kind.value !== "video";
      }
      kind.addEventListener("change", drawMaterials); drawMaterials();
      const error = formError();
      const form = el("form", {}, el("div", { class: "form-stack" }, field("内容类型", kind), field("发布标题", title, "如果选择小红书账号，标题最多 20 个字符。"), field("正文说明", description), el("div", { class: "field" }, el("span", { class: "field-label", text: "发布到哪些账号" }), accountsGroup), el("div", { class: "field" }, el("span", { class: "field-label", text: "使用哪些素材" }), materialWrap, el("small", { class: "field-help", text: "图文按勾选列表顺序发布；视频请选择一份。小红书图文最多 18 张图片。" })), coverField, error));
      const next = button("下一步，检查内容", null, "primary", "arrow", { type: "submit" });
      form.append(footer(button("取消", closeDialog), next));
      form.addEventListener("submit", (event) => {
        event.preventDefault(); error.hidden = true;
        const accountIds = selected(accountsGroup), materialIds = selected(materialsGroup);
        const targets = state.accounts.filter((a) => accountIds.includes(a.id));
        let message = "";
        if (!accountIds.length) message = "请至少选择一个发布账号。";
        else if (!materialIds.length) message = "请至少选择一份发布素材。";
        else if (!title.value.trim() || !description.value.trim()) message = "请填写标题和正文说明。";
        else if (kind.value === "video" && materialIds.length !== 1) message = "视频发布每次请选择一份视频素材。";
        else if (kind.value === "video" && targets.some((a) => a.platform === "douyin") && !cover.value) message = "抖音视频需要选择一张封面图片。";
        else if (targets.some((a) => a.platform === "xhs") && [...title.value.trim()].length > 20) message = "发布到小红书的标题最多为 20 个字符。";
        else if (kind.value === "image" && targets.some((a) => a.platform === "xhs") && materialIds.length > 18) message = "发布到小红书的图文最多包含 18 张图片。";
        if (message) { error.textContent = message; error.hidden = false; return; }
        const random = crypto.randomUUID ? crypto.randomUUID() : [...crypto.getRandomValues(new Uint8Array(16))].map((byte) => byte.toString(16).padStart(2, "0")).join("");
        const payload = { account_ids: accountIds, material_ids: materialIds, kind: kind.value, title: title.value.trim(), description: description.value.trim(), idempotency_key: `web-${random}` };
        if (kind.value === "video" && cover.value) payload.cover_material_id = cover.value;
        confirmPublish(payload, form);
      });
      body.append(form); title.focus();
    } catch (error) { if (!canceled && state.user) body.replaceChildren(el("p", { class: "form-error", role: "alert", text: error.message }), footer(button("关闭", closeDialog))); }
  }
  function confirmPublish(payload, originalForm) {
    $("dialog-title").textContent = "确认发布内容";
    $("dialog-description").textContent = "请仔细检查，确认后将立即进入真实发布流程。";
    const summary = el("dl", { class: "confirm-summary" });
    const entries = [["发布类型", payload.kind === "image" ? "图文" : "视频"], ["标题", payload.title], ["正文", payload.description], ["目标账号", payload.account_ids.map(accountName).join("、")], ["素材数量", `${payload.material_ids.length} 份`]];
    if (payload.cover_material_id) entries.push(["视频封面", state.materials.find((m) => m.id === payload.cover_material_id)?.name || "已选择"]);
    for (const [name, value] of entries) summary.append(el("dt", { text: name }), el("dd", { text: value }));
    const agree = el("input", { type: "checkbox", required: true });
    const checkLabel = el("label", { class: "checkbox-label" }, agree, el("span", { text: "我已检查内容与目标账号，确认立即向上述平台账号真实发布。" }));
    const error = formError();
    const confirm = button("确认，立即发布", null, "primary", "send", { type: "submit", disabled: true });
    agree.addEventListener("change", () => { confirm.disabled = !agree.checked; });
    const back = button("返回修改", () => { $("dialog-title").textContent = "新建发布"; $("dialog-description").textContent = "选择内容与目标账号，在下一步检查并确认。"; $("dialog-body").replaceChildren(originalForm); });
    const form = el("form", {}, el("div", { class: "notice warning", text: "此操作会向已选择的真实平台账号发布内容。请确认素材、文案和账号都已准备妥当。" }), summary, checkLabel, error, footer(back, confirm));
    form.addEventListener("submit", (event) => { event.preventDefault(); if (!agree.checked) return; busy(confirm, async () => {
      back.disabled = true;
      try {
        const session = state.sessionVersion;
        const task = unwrap(await api("/api/tasks", { method: "POST", body: payload }), "task");
        if (session !== state.sessionVersion) return;
        toast("发布任务已创建，可以在详情中查看进展。"); navigate("tasks"); openTask(task.id);
      } finally { back.disabled = false; }
    }, error); });
    $("dialog-body").replaceChildren(form); agree.focus();
  }
  async function openTask(id) {
    const body = openDialog("任务详情", "查看各账号的独立发布结果。", true);
    body.append(loading());
    let stopped = false, timer = null, fetching = false;
    const abort = new AbortController();
    modalCleanup = () => { stopped = true; clearTimeout(timer); abort.abort(); };
    const refresh = button("刷新进展", () => { clearTimeout(timer); fetchTask(); }, "secondary", "refresh");
    const content = el("div");
    async function fetchTask() {
      if (fetching || stopped) return;
      fetching = true; refresh.disabled = true;
      try {
        const task = unwrap(await api(`/api/tasks/${encodeURIComponent(id)}`, { signal: abort.signal }), "task");
        if (stopped) return;
        content.replaceChildren(el("div", { class: "task-summary" }, el("strong", { text: task.id }), statusBadge(task.status)));
        for (const job of task.jobs || []) {
          const details = el("div", { class: "job-card" }, el("div", { class: "job-header" }, el("strong", { text: accountName(job.account_id) }), statusBadge(job.status)));
          if (job.error) details.append(el("p", { class: "job-detail error", text: typeof job.error === "string" ? job.error : job.error.message || "平台未确认发布成功，请检查任务结果。" }));
          if (job.result) {
            const result = job.result;
            const message = typeof result === "string" ? result : result.content_id ? `平台内容 ID：${result.content_id}` : result.accepted ? "平台已接受发布。" : result.message || "已收到平台处理结果。";
            details.append(el("p", { class: "job-detail", text: message }));
          }
          if (job.status === "unknown") details.append(el("p", { class: "job-detail", text: "本次发布结果尚未确定，请先在平台核实内容是否发布成功。" }));
          details.append(el("p", { class: "job-time", text: `最近更新 · ${date(job.updated_at)}` })); content.append(details);
        }
        if (!(task.jobs || []).length) content.append(el("p", { class: "muted", text: "暂时没有账号任务记录。" }));
        body.replaceChildren(content, footer(button("关闭", closeDialog), refresh));
        if (["running", "queued"].includes(task.status)) timer = setTimeout(fetchTask, 3000);
      } catch (error) {
        if (stopped || error.name === "AbortError") return;
        content.replaceChildren(el("p", { class: "form-error", role: "alert", text: error.message })); body.replaceChildren(content, footer(button("关闭", closeDialog), refresh));
      } finally { fetching = false; refresh.disabled = false; }
    }
    fetchTask();
  }

  function openLogin() {
    const body = openDialog("连接平台账号", "使用对应平台 App 扫码，账号将连接到你的个人空间。");
    let platform = "douyin", login = null, timer = null, stopped = false, pending = false, generation = 0, qrValue = "", smsSent = false, verificationView = "";
    const abort = new AbortController();
    modalCleanup = () => { stopped = true; generation++; clearTimeout(timer); abort.abort(); login = null; qrValue = ""; };
    const platforms = el("div", { class: "choice-grid" });
    const frame = el("div", { class: "qr-frame" });
    const qrStatus = el("div", { class: "qr-status", role: "status" });
    const help = el("p", { class: "qr-help" });
    const fallback = el("p", { class: "qr-fallback", hidden: true });
    const verification = el("div", { class: "verification-box", hidden: true });
    const error = formError();
    const start = button("生成登录二维码", startLogin, "primary", "qr");
    const manualPoll = button("刷新状态", () => { clearTimeout(timer); poll(); }, "secondary", "refresh", { hidden: true });
    const smsInput = el("input", { inputMode: "numeric", pattern: "[0-9]{6}", maxLength: 6, autoComplete: "one-time-code", placeholder: "6 位验证码", required: true });
    const send = button("发送短信验证码", () => loginAction("send-code"), "secondary small");
    const verify = button("提交验证码", null, "primary small", "check", { type: "submit" });
    const smsForm = el("form", {}, field("短信验证码", smsInput, "验证码将发送至平台账号绑定的手机。"), el("div", { class: "sms-buttons" }, send, verify));
    smsForm.addEventListener("submit", (event) => { event.preventDefault(); loginAction("verify-code", smsInput.value); });
    for (const p of ["douyin", "xhs"]) {
      const choice = el("button", { type: "button", class: `platform-choice${p === platform ? " selected" : ""}`, "aria-pressed": p === platform ? "true" : "false", onclick: () => {
        if (p === platform || pending) return;
        platform = p; generation++; clearTimeout(timer); login = null; qrValue = ""; smsSent = false;
        platforms.querySelectorAll("button").forEach((b) => { b.classList.toggle("selected", b === choice); b.setAttribute("aria-pressed", b === choice ? "true" : "false"); });
        resetQr();
      } }, platformLogo(p), el("div", {}, el("strong", { text: platformName(p) }), el("small", { text: "App 扫码连接" })));
      platforms.append(choice);
    }
    function resetQr() {
      frame.replaceChildren(el("div", { class: "qr-placeholder" }, icon("qr"), "点击下方按钮生成二维码"));
      qrStatus.textContent = "准备连接"; help.textContent = `请准备好 ${platformName(platform)} App，扫码后在手机上确认。`;
      fallback.hidden = true; fallback.textContent = ""; verification.hidden = true; verificationView = ""; error.hidden = true; start.querySelector("span").textContent = "生成登录二维码"; manualPoll.hidden = true;
    }
    function setPending(value) { pending = value; start.disabled = value; manualPoll.disabled = value; send.disabled = value; verify.disabled = value || !smsSent; platforms.querySelectorAll("button").forEach((b) => { b.disabled = value; }); }
    function schedule() { clearTimeout(timer); if (login && !stopped && !["confirmed", "expired"].includes(login.status)) timer = setTimeout(poll, 2000); }
    function apply(data) {
      const previous = login; login = { ...login, ...data };
      if (data.qrcode && data.qrcode !== previous?.qrcode && !data.qrcode_image) delete login.qrcode_image;
      if (data.status === "verification_required" && previous?.status !== "verification_required") smsSent = false;
      const nextQr = login.qrcode_image || login.qrcode || "";
      if (nextQr && qrValue !== nextQr) {
        qrValue = nextQr;
        if (typeof login.qrcode_image === "string" && /^data:image\/(png|jpeg|webp|gif);base64,[a-z0-9+/=\s]+$/i.test(login.qrcode_image)) {
          const image = el("img", { src: login.qrcode_image, alt: `${platformName(platform)}${login.status === "verification_required" ? "安全验证" : "登录"}二维码`, width: 188, height: 188 });
          image.addEventListener("error", () => { frame.replaceChildren(el("div", { class: "qr-placeholder" }, icon("qr"), "二维码暂时无法显示")); showFallback(); });
          frame.replaceChildren(image); fallback.hidden = true;
        } else { frame.replaceChildren(el("div", { class: "qr-placeholder" }, icon("qr"), "请使用下方登录信息")); showFallback(); }
      }
      function showFallback() { if (login?.qrcode) { fallback.textContent = String(login.qrcode); fallback.hidden = false; } }
      qrStatus.replaceChildren(statusBadge(login.status));
      start.querySelector("span").textContent = login.status === "expired" ? "重新生成二维码" : "重新连接";
      manualPoll.hidden = ["confirmed", "expired"].includes(login.status);
      verification.hidden = login.status !== "verification_required";
      if (login.status === "verification_required") {
        const methods = Array.isArray(login.verification_methods) ? login.verification_methods : [];
        const supportsSms = methods.includes("mobile_sms_verify") || methods.includes("sms");
        const verificationKey = supportsSms ? "sms" : "app";
        if (verificationView !== verificationKey) {
          verificationView = verificationKey;
          verification.replaceChildren(el("p", { class: "notice warning", text: supportsSms ? "平台需要进一步验证身份。请主动发送短信，再输入手机收到的验证码。" : "平台需要进一步验证身份。请使用平台 App 扫描当前验证二维码，按手机提示完成验证。" }));
          if (supportsSms) { smsForm.style.marginTop = "17px"; verification.append(smsForm); }
        }
        help.textContent = "请完成当前安全验证，页面会自动更新连接结果。";
      } else if (login.status === "confirmed") {
        verificationView = "";
        help.textContent = `${login.account?.nickname || "平台账号"}已连接到你的个人空间。`;
        clearTimeout(timer); frame.replaceChildren(el("div", { class: "qr-placeholder" }, el("span", { class: "metric-icon green" }, icon("check")), "账号连接成功")); fallback.hidden = true;
        start.querySelector("span").textContent = "继续连接账号"; toast("平台账号已连接。"); navigate("accounts");
      } else if (login.status === "expired") help.textContent = "本次二维码已过期，请重新生成后扫码。";
      else if (login.status === "scanned") help.textContent = "已收到扫码，请在手机 App 中确认连接。";
      else if (login.status === "account_pending") help.textContent = "已确认登录，正在获取账号资料，请稍候。";
    }
    async function startLogin() {
      if (pending || stopped) return;
      const current = ++generation; clearTimeout(timer); error.hidden = true; login = null; qrValue = ""; smsSent = false;
      setPending(true); frame.replaceChildren(el("span", { class: "spinner" })); verification.hidden = true; verificationView = ""; fallback.hidden = true; qrStatus.textContent = "正在生成二维码…";
      try { const data = await api("/api/logins", { method: "POST", body: { platform }, signal: abort.signal }); if (!stopped && current === generation) { apply(data); schedule(); } }
      catch (e) { if (!stopped && e.name !== "AbortError") { error.textContent = e.message; error.hidden = false; qrStatus.textContent = "暂时未能生成二维码"; frame.replaceChildren(el("div", { class: "qr-placeholder" }, icon("alert"), "请稍后再试")); } }
      finally { if (!stopped) setPending(false); }
    }
    async function poll() {
      if (pending || !login || stopped || ["confirmed", "expired"].includes(login.status)) return;
      const current = generation; setPending(true);
      try { const data = await api(`/api/logins/${encodeURIComponent(login.login_id)}/poll`, { method: "POST", body: {}, signal: abort.signal }); if (!stopped && current === generation) { error.hidden = true; apply(data); schedule(); } }
      catch (e) { if (!stopped && e.name !== "AbortError") { error.textContent = e.message; error.hidden = false; if (e.code === "login_expired") apply({ status: "expired" }); else { qrStatus.textContent = "状态查询已暂停，可点击刷新重试"; } } }
      finally { if (!stopped) setPending(false); }
    }
    async function loginAction(action, code) {
      if (pending || !login || stopped) return;
      clearTimeout(timer); error.hidden = true; setPending(true);
      try {
        const data = await api(`/api/logins/${encodeURIComponent(login.login_id)}/${action}`, { method: "POST", body: action === "verify-code" ? { code } : {}, signal: abort.signal });
        if (stopped) return;
        if (action === "send-code") { smsSent = true; toast("验证码已发送，请查看手机短信。"); }
        else smsInput.value = "";
        apply(data); schedule();
      } catch (e) { if (!stopped && e.name !== "AbortError") { error.textContent = e.message; error.hidden = false; if (e.code === "login_expired") apply({ status: "expired" }); else schedule(); } }
      finally { if (!stopped) setPending(false); }
    }
    resetQr(); body.append(platforms, el("div", { class: "qr-area" }, frame, qrStatus, help, fallback), verification, error, footer(button("完成", closeDialog), manualPoll, start));
  }

  function configSnippet(token = "YOUR_API_KEY") {
    return JSON.stringify({ mcpServers: { CreatorBridge: { url: `${location.origin}/mcp`, headers: { Authorization: `Bearer ${token}` } } } }, null, 2);
  }
  function renderKeys() {
    let content;
    if (state.keys.length) content = table(["密钥名称", "状态", "创建时间", "最近使用", "操作"], byRecent(state.keys).map((key) => el("tr", {}, td(el("strong", { class: "row-primary", text: key.name }), el("span", { class: "row-secondary", text: key.id })), td(el("span", { class: `badge ${key.revoked_at ? "" : "success"}`, text: key.revoked_at ? "已撤销" : "使用中" })), td(el("span", { class: "muted", text: date(key.created_at) })), td(el("span", { class: "muted", text: key.last_used_at ? date(key.last_used_at) : "未记录" })), td(el("div", { class: "cell-actions" }, key.revoked_at ? el("span", { class: "muted", text: "已撤销" }) : textButton("撤销", () => revokeKey(key), "close"))))));
    else content = empty("连接你的第一个应用", "创建一枚密钥，授权 AI 助手访问你的创作空间。", "key", button("创建 API 密钥", openKey, "secondary small", "plus"), true);
    const keys = panel("我的 API 密钥", "每个应用使用独立密钥，方便管理与撤销", el("div", {}, content, el("div", { class: "panel-note" }, icon("shield"), "密钥仅在创建时显示一次，请妥善保存。")));
    const config = panel("连接到 MCP 应用", "在应用的 MCP 配置中添加以下内容", el("div", { class: "panel-body" }, el("pre", { class: "code-block", text: configSnippet() }), el("p", { class: "config-note" }, icon("info"), el("span", { text: "将 YOUR_API_KEY 替换为新建的密钥。此连接只会访问当前用户的创作空间。" }))));
    return el("div", { class: "keys-layout" }, keys, config);
  }
  async function copy(value, message = "已复制。") {
    try { await navigator.clipboard.writeText(value); toast(message); }
    catch { toast("暂时无法自动复制，请手动选择并复制内容。", true); }
  }
  function openKey() {
    const body = openDialog("创建 API 密钥", "为要连接的应用取一个容易识别的名称。");
    const currentModal = modalVersion;
    const name = el("input", { required: true, maxLength: 100, placeholder: "例如：我的 AI 创作助手", autoComplete: "off" });
    const error = formError();
    const save = button("创建密钥", null, "primary", "key", { type: "submit" });
    const form = el("form", {}, el("div", { class: "form-stack" }, field("密钥名称", name), el("p", { class: "notice", text: "此密钥可以代表你访问账号、素材与发布任务。请仅配置到你信任的应用中。" }), error), footer(button("取消", closeDialog), save));
    form.addEventListener("submit", (event) => { event.preventDefault(); busy(save, async () => {
      const session = state.sessionVersion;
      const raw = await api("/api/keys", { method: "POST", body: { name: name.value.trim() } });
      if (session !== state.sessionVersion) return;
      const key = unwrap(raw, "key");
      let token = key.token || raw.token;
      if (typeof token !== "string" || !token) throw new Error("密钥已创建，但没有收到密钥内容。请撤销这枚密钥后重新创建。");
      if (currentModal !== modalVersion || !$("app-dialog").open) {
        token = "";
        toast("密钥已创建，但保存窗口已关闭。请撤销这枚密钥后重新创建并保存。", true);
        navigate("keys");
        return;
      }
      $("dialog-title").textContent = "密钥已创建"; $("dialog-description").textContent = "请立即复制并保存，关闭后将无法再次查看。";
      const tokenBox = el("div", { class: "key-token", text: token, tabIndex: 0, "aria-label": "新建 API 密钥，仅显示一次" });
      modalCleanup = () => { token = ""; tokenBox.textContent = ""; };
      body.replaceChildren(el("p", { class: "notice warning", text: "这枚密钥仅显示一次。请存入安全的位置，避免与他人分享。" }), tokenBox, button("复制密钥", () => copy(token, "密钥已复制。"), "secondary wide", "copy"), footer(button("复制 MCP 配置", () => copy(configSnippet(token), "包含密钥的 MCP 配置已复制。"), "secondary", "copy"), button("我已保存，完成", () => { closeDialog(); navigate("keys"); }, "primary", "check")));
      navigate("keys");
    }, error); });
    body.append(form); name.focus();
  }
  function revokeKey(key) {
    const body = openDialog("撤销 API 密钥", "撤销后，使用这枚密钥的应用将无法继续访问。");
    const error = formError();
    const revoke = button("确认撤销", () => busy(revoke, async () => {
      const session = state.sessionVersion;
      await api(`/api/keys/${encodeURIComponent(key.id)}`, { method: "DELETE" });
      if (session !== state.sessionVersion) return;
      closeDialog(); toast("密钥已撤销。"); navigate("keys");
    }, error), "danger", "close");
    body.append(el("p", { class: "notice warning", text: `即将撤销「${key.name}」。需要继续使用的应用，请重新配置新的密钥。` }), error, footer(button("保留密钥", closeDialog), revoke));
  }

  function renderUsers() {
    const content = state.users.length ? table(["用户", "角色", "状态", "创建时间", "操作"], state.users.map((user) => {
      const self = user.id === state.user.id;
      return el("tr", {}, td(el("div", { class: "account-cell" }, el("span", { class: "avatar small", text: String(user.username).slice(0, 1).toUpperCase() }), el("div", {}, el("strong", { class: "row-primary", text: user.username }), self ? el("span", { class: "row-secondary", text: "当前登录用户" }) : null))), td(el("span", { class: `badge ${user.role === "admin" ? "purple" : ""}`, text: user.role === "admin" ? "管理员" : "创作者" })), td(el("span", { class: `badge ${user.active ? "success" : "danger"}`, text: user.active ? "使用中" : "已停用" })), td(el("span", { class: "muted", text: date(user.created_at) })), td(el("div", { class: "cell-actions" }, self ? el("span", { class: "muted", text: "当前账号" }) : textButton(user.active ? "停用用户" : "启用用户", () => setUserActive(user), user.active ? "lock" : "check"))));
    })) : empty("还没有其他用户", "创建用户后，对方即可登录自己的独立创作空间。", "users", button("创建用户", openUser, "primary", "plus"));
    return el("div", {}, el("div", { class: "info-strip" }, el("span", { class: "metric-icon" }, icon("shield")), el("div", {}, el("strong", { text: "每位创作者，都有自己的独立空间" }), el("p", { text: "你可以管理用户的访问权限。每位用户的账号、素材与发布任务均由其独立管理。" }))), panel("用户列表", "管理用户开通和停用", content));
  }
  function openUser() {
    const body = openDialog("创建用户", "为一位新创作者开通独立工作空间。");
    const username = el("input", { required: true, maxLength: 100, autoComplete: "off", placeholder: "填写登录用户名" });
    const password = el("input", { type: "password", required: true, minLength: 12, maxLength: 1024, autoComplete: "new-password", placeholder: "至少 12 个字符" });
    const role = makeSelect([["user", "创作者"], ["admin", "管理员"]]);
    const error = formError();
    const save = button("创建用户", null, "primary", "plus", { type: "submit" });
    const form = el("form", {}, el("div", { class: "form-stack" }, field("用户名", username), field("初始密码", password, "建议设置较长的独立密码，交付用户后可由其自行修改。"), field("角色", role, "管理员可以开通与停用用户。"), error), footer(button("取消", closeDialog), save));
    form.addEventListener("submit", (event) => { event.preventDefault(); busy(save, async () => {
      const session = state.sessionVersion;
      await api("/api/users", { method: "POST", body: { username: username.value.trim(), password: password.value, role: role.value } });
      password.value = "";
      if (session !== state.sessionVersion) return;
      closeDialog(); toast("用户已创建，可以登录创作空间。"); navigate("users");
    }, error); });
    modalCleanup = () => { password.value = ""; }; body.append(form); username.focus();
  }
  function setUserActive(user) {
    const active = !user.active;
    const body = openDialog(active ? "启用用户" : "停用用户", active ? "启用后，用户可以继续登录创作空间。" : "停用后，用户将无法继续访问创作空间。");
    const error = formError();
    const confirm = button(active ? "确认启用" : "确认停用", () => busy(confirm, async () => {
      const session = state.sessionVersion;
      await api(`/api/users/${encodeURIComponent(user.id)}`, { method: "PATCH", body: { active } });
      if (session !== state.sessionVersion) return;
      closeDialog(); toast(active ? "用户已启用。" : "用户已停用。"); navigate("users");
    }, error), active ? "primary" : "danger", active ? "check" : "lock");
    body.append(el("p", { class: `notice${active ? "" : " warning"}`, text: active ? `将恢复「${user.username}」的使用权限。` : `将停用「${user.username}」的使用权限，已保存的创作数据会保留。` }), error, footer(button("取消", closeDialog), confirm));
  }
  function openSettings() {
    const body = openDialog("账户设置", "管理你的个人登录账号。");
    body.append(el("div", { class: "settings-identity" }, el("span", { class: "avatar", text: String(state.user.username).slice(0, 1).toUpperCase() }), el("div", {}, el("strong", { text: state.user.username }), el("small", { text: state.user.role === "admin" ? "管理员" : "创作者" }))), el("div", { class: "settings-options" }, button("修改登录密码", openPassword, "secondary", "lock"), button("退出登录", logout, "danger-ghost", "logout")), footer(button("完成", closeDialog)));
  }
  function openPassword() {
    const body = openDialog("修改登录密码", "为你的创作空间设置一个安全的新密码。");
    const current = el("input", { type: "password", required: true, autoComplete: "current-password" });
    const next = el("input", { type: "password", required: true, minLength: 12, maxLength: 1024, autoComplete: "new-password", placeholder: "至少 12 个字符" });
    const repeat = el("input", { type: "password", required: true, autoComplete: "new-password" });
    const error = formError();
    const save = button("更新密码", null, "primary", "check", { type: "submit" });
    const form = el("form", {}, el("div", { class: "form-stack" }, field("当前密码", current), field("新密码", next), field("再次输入新密码", repeat), error), footer(button("取消", closeDialog), save));
    modalCleanup = () => { current.value = ""; next.value = ""; repeat.value = ""; };
    form.addEventListener("submit", (event) => { event.preventDefault(); busy(save, async () => {
      if (next.value !== repeat.value) throw new Error("两次填写的新密码不一致，请重新确认。");
      const session = state.sessionVersion;
      await api("/api/auth/password", { method: "POST", body: { current_password: current.value, new_password: next.value } });
      if (session !== state.sessionVersion) return;
      showLogin("密码已更新，请使用新密码重新登录。");
    }, error); });
    body.append(form); current.focus();
  }
  async function logout() {
    if (isLoggingOut) return;
    isLoggingOut = true;
    closeDialog();
    try { await api("/api/auth/logout", { method: "POST", body: {} }); showLogin(); }
    catch (error) { if (state.user) toast(error.message, true); }
    finally { isLoggingOut = false; }
  }
  function closeSidebar() { $("sidebar").classList.remove("open"); $("sidebar-backdrop").hidden = true; $("mobile-menu").setAttribute("aria-expanded", "false"); }

  document.querySelectorAll("[data-icon]").forEach((item) => item.append(icon(item.dataset.icon)));
  document.querySelectorAll("[data-view]").forEach((item) => item.addEventListener("click", () => navigate(item.dataset.view)));
  $("refresh-view").addEventListener("click", () => navigate(state.view));
  $("profile-menu").addEventListener("click", openSettings);
  $("dialog-close").addEventListener("click", closeDialog);
  $("app-dialog").addEventListener("cancel", (event) => { event.preventDefault(); closeDialog(); });
  $("app-dialog").addEventListener("click", (event) => { if (event.target === $("app-dialog")) { const rect = $("app-dialog").getBoundingClientRect(); if (event.clientX < rect.left || event.clientX > rect.right || event.clientY < rect.top || event.clientY > rect.bottom) closeDialog(); } });
  $("mobile-menu").addEventListener("click", () => { const open = !$("sidebar").classList.contains("open"); $("sidebar").classList.toggle("open", open); $("sidebar-backdrop").hidden = !open; $("mobile-menu").setAttribute("aria-expanded", String(open)); });
  $("sidebar-backdrop").addEventListener("click", closeSidebar);
  $("login-form").addEventListener("submit", (event) => {
    event.preventDefault(); $("login-error").hidden = true;
    const submit = $("login-form").querySelector("button[type=submit]");
    busy(submit, async () => {
      const password = $("login-password").value;
      const username = $("login-username").value.trim();
      const data = await api("/api/auth/login", { method: "POST", body: { username, password } });
      establishSession(data);
    }, $("login-error"));
  });
  window.addEventListener("pagehide", () => { if (modalCleanup) modalCleanup(); });
  api("/api/auth/me").then(establishSession).catch((error) => showLogin(error.status === 401 ? "" : error.message));
})();
