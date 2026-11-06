/* Actual DOM and production CSP; only remote platform responses/images are fixtures. */
const assert = require("node:assert/strict");
const fs = require("node:fs/promises");
const path = require("node:path");
const { execFileSync } = require("node:child_process");
const { chromium } = require(process.env.CREATORBRIDGE_PLAYWRIGHT || "playwright");

(async () => {
  const root = path.resolve(__dirname, "..");
  const policy = execFileSync(path.join(root, ".venv/Scripts/python.exe"), ["-c", `
import asyncio
from creatorbridge.web import WebSecurity
async def app(scope, receive, send):
    await send({"type":"http.response.start","status":200,"headers":[]})
async def send(message):
    print(dict(message["headers"])[b"content-security-policy"].decode())
asyncio.run(WebSecurity(app)({"type":"http"},None,send))
`], { cwd: root, encoding: "utf8" }).trim();
  const browser = await chromium.launch({ headless: true, ...(process.env.CREATORBRIDGE_BROWSER_EXECUTABLE ? { executablePath: process.env.CREATORBRIDGE_BROWSER_EXECUTABLE } : {}) });
  try {
    const page = await browser.newPage({ viewport: { width: 1400, height: 980 } });
    const errors = [];
    page.on("pageerror", error => errors.push(error.message));
    const accounts = [
      { id: "dy", platform: "douyin", nickname: "Douyin Creator", avatar_url: "https://avatars.test/dy.png" },
      { id: "xhs", platform: "xhs", nickname: "XHS Creator", avatar_url: "https://avatars.test/xhs.png" },
      { id: "empty", platform: "xhs", nickname: "No avatar", avatar_url: null },
      { id: "broken", platform: "douyin", nickname: "Broken avatar", avatar_url: "https://avatars.test/broken.png" },
      { id: "unsafe", platform: "xhs", nickname: "Unsafe avatar", avatar_url: "javascript:alert(1)" },
    ].map(account => ({ ...account, status: "active", external_id: account.id }));
    await page.route("https://avatars.test/**", route => route.request().url().endsWith("broken.png")
      ? route.fulfill({ status: 404, body: "missing" })
      : route.fulfill({ contentType: "image/png", body: Buffer.from("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+a1S8AAAAASUVORK5CYII=", "base64") }));
    await page.route("http://127.0.0.1:18998/**", async route => {
      const url = new URL(route.request().url());
      if (url.pathname === "/" || url.pathname.startsWith("/static/")) {
        const file = url.pathname === "/" ? "index.html" : url.pathname.slice(8);
        return route.fulfill({ contentType: file.endsWith(".js") ? "text/javascript" : file.endsWith(".css") ? "text/css" : "text/html", headers: { "Content-Security-Policy": policy }, body: await fs.readFile(path.join(root, "src/creatorbridge/static", file)) });
      }
      let data;
      if (url.pathname === "/api/auth/me") data = { user: { username: "Tester", role: "user" }, csrf_token: "csrf" };
      else if (url.pathname === "/api/accounts") data = { accounts };
      else if (url.pathname === "/api/accounts/dy/refresh") data = { account: { ...accounts[0], avatar_url: "https://avatars.test/updated.png" } };
      else if (["/api/materials", "/api/tasks"].includes(url.pathname)) data = { [url.pathname.slice(5)]: [] };
      else throw new Error("Unexpected API: " + url.pathname);
      return route.fulfill({ json: data });
    });
    await page.goto("http://127.0.0.1:18998/");
    await page.locator('[data-view="accounts"]').click();
    await page.waitForFunction(() => document.querySelectorAll(".account-avatar").length === 2 && [...document.querySelectorAll(".account-avatar")].every(image => image.complete && image.naturalWidth > 0), null, { timeout: 3000 });
    assert.equal(await page.locator(".account-cell .platform-logo").count(), 3);
    assert.equal(await page.getByAltText("XHS Creator的头像").getAttribute("referrerpolicy"), "no-referrer");
    await page.getByRole("row").filter({ hasText: "Douyin Creator" }).getByRole("button", { name: "刷新状态" }).click();
    await page.waitForFunction(() => document.querySelector('.account-avatar[src$="updated.png"]')?.naturalWidth > 0);
    await page.getByRole("searchbox").fill("XHS Creator");
    assert.equal(await page.locator(".account-avatar").count(), 1);
    await page.getByRole("searchbox").fill("");
    await page.setViewportSize({ width: 390, height: 844 });
    assert.equal(await page.evaluate(() => document.documentElement.scrollWidth > innerWidth), false);
    assert.deepEqual(errors, []);
    console.log(JSON.stringify({ passed: true, actual_dom: true, production_csp: true, avatar_loading: true, fallback: true, refresh: true, mobile: true }));
  } finally { await browser.close(); }
})().catch(error => { console.error(error); process.exitCode = 1; });
