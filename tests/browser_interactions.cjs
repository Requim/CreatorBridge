/* Real DOM regression with only remote HTTP replaced. Run with Playwright installed. */
const assert = require("node:assert/strict");
const fs = require("node:fs/promises");
const path = require("node:path");
const { chromium } = require(process.env.CREATORBRIDGE_PLAYWRIGHT || "playwright");

(async () => {
  const browser = await chromium.launch({ headless: true, ...(process.env.CREATORBRIDGE_BROWSER_EXECUTABLE ? { executablePath: process.env.CREATORBRIDGE_BROWSER_EXECUTABLE } : {}) });
  try {
    const page = await browser.newPage({ viewport: { width: 1400, height: 980 } });
    const errors = [];
    page.on("pageerror", error => errors.push(error.message));
    let sends = 0, emptyAccounts = false;
    await page.route("http://127.0.0.1:18999/**", async route => {
      const request = route.request(), url = new URL(request.url());
      if (url.pathname === "/" || url.pathname.startsWith("/static/")) {
        const file = url.pathname === "/" ? "index.html" : url.pathname.slice(8);
        return route.fulfill({ status: 200, contentType: file.endsWith(".js") ? "text/javascript" : file.endsWith(".css") ? "text/css" : "text/html", body: await fs.readFile(path.join(__dirname, "../src/creatorbridge/static", file)) });
      }
      let data;
      if (url.pathname === "/api/auth/me") data = { user: { id: "u1", username: "Tester", role: "user" }, csrf_token: "csrf" };
      else if (url.pathname === "/api/accounts") data = { accounts: emptyAccounts ? [] : [{ id: "account-1", platform: "douyin", nickname: "My account", status: "active" }] };
      else if (["/api/materials", "/api/tasks"].includes(url.pathname)) data = { [url.pathname.slice(5)]: [] };
      else if (url.pathname === "/api/interactions/content") data = { items: [{ id: "work-1", title: "My work", comment_count: 1 }], has_more: false, next_cursor: null };
      else if (url.pathname === "/api/interactions/comments") data = { items: [{ id: "comment-1", content_id: "work-1", text: "<img src=x onerror=alert(1)>", author: { nickname: "Reader" }, reply_count: 0 }], has_more: false, next_cursor: null };
      else if (url.pathname === "/api/interactions/conversations") data = { items: [{ id: "chat-1", peer_name: "Reader" }], has_more: null, next_cursor: "probe" };
      else if (url.pathname === "/api/interactions/messages") data = { items: [{ id: "msg-1", sender_id: "Reader", text: "Hello!", type: "text" }], has_more: false, next_cursor: null };
      else if (url.pathname === "/api/interactions/reply-message") {
        sends++;
        assert.equal(request.headers()["x-csrf-token"], "csrf");
        assert.equal(request.postDataJSON().conversation_id, "chat-1");
        assert.equal(request.postDataJSON().text, "DM reply");
        data = { id: "dm-1", status: "succeeded" };
      }
      else if (url.pathname === "/api/interactions/reply-comment") {
        sends++;
        assert.equal(request.headers()["x-csrf-token"], "csrf");
        const body = request.postDataJSON();
        assert.equal(body.comment_id, "comment-1");
        assert.equal(body.text, "Thanks!");
        assert.ok(body.idempotency_key);
        data = { id: "reply-1", status: "unknown", error: { message: "发送结果未知" } };
      } else if (url.pathname === "/api/interactions/replies/reply-1") data = { id: "reply-1", status: "succeeded" };
      else return route.fulfill({ status: 404, json: { error: { message: "Missing fixture " + url.pathname } } });
      return route.fulfill({ status: 200, json: data });
    });
    await page.goto("http://127.0.0.1:18999/");
    await page.getByRole("button", { name: "评论与私信", exact: true }).click({ timeout: 2500 });
    await page.getByRole("button", { name: "读取作品", exact: true }).click();
    await page.getByRole("button", { name: "My work", exact: true }).click();
    await page.getByText("<img src=x onerror=alert(1)>", { exact: true }).waitFor();
    assert.equal(await page.locator("#view-content img").count(), 0);
    await page.getByRole("button", { name: "回复", exact: true }).click();
    await page.getByLabel("回复内容", { exact: true }).fill("Thanks!");
    await page.getByRole("button", { name: "发送回复", exact: true }).click();
    await page.getByText("结果待确认，可查询回复状态；此记录不会自动重发。", { exact: true }).waitFor();
    assert.equal(sends, 1);
    await page.getByRole("button", { name: "查询回复状态", exact: true }).click();
    await page.getByText("回复已发送", { exact: true }).waitFor();
    assert.equal(sends, 1);
    await page.locator("#interaction-mode").selectOption("messages");
    await page.getByRole("button", { name: "读取会话", exact: true }).click();
    await page.getByRole("button", { name: "Reader", exact: true }).click();
    await page.getByText("Hello!", { exact: true }).waitFor();
    await page.getByRole("button", { name: "回复此会话", exact: true }).click();
    await page.getByLabel("回复内容", { exact: true }).fill("DM reply");
    await page.getByRole("button", { name: "发送回复", exact: true }).click();
    await page.getByText("回复已发送", { exact: true }).waitFor();
    assert.equal(sends, 2);
    await page.screenshot({ path: path.join(__dirname, "../work/evidence/interactions-browser.png"), fullPage: true });
    await page.setViewportSize({ width: 390, height: 844 });
    assert.equal(await page.evaluate(() => document.documentElement.scrollWidth > innerWidth), false);
    await page.setViewportSize({ width: 1400, height: 980 });
    emptyAccounts = true;
    await page.reload();
    await page.getByRole("button", { name: "评论与私信", exact: true }).click();
    await page.getByRole("button", { name: "连接账号", exact: true }).click();
    await page.getByRole("dialog").waitFor();
    assert.deepEqual(errors, []);
    console.log(JSON.stringify({ passed: true, actual_dom: true, real_platform_send: false, sends, errors }));
  } finally { await browser.close(); }
})().catch(error => { console.error(error); process.exitCode = 1; });
