# CreatorBridge Implementation Plan

**Goal:** Rename the active MCP product, isolate each user's resources, and deliver a management web app using shared application services.

**Architecture:** Authenticated Principal context scopes every repository operation. MCP and FastAPI management routes enter that context and invoke the same Application; the worker restores the job owner's context. Keep the current single-process encrypted SQLite deployment.

**Tech Stack:** Python 3.12+, official MCP SDK, FastAPI/Pydantic, SQLite, cryptography, native HTML/CSS/JS.

**Spec:** docs/architecture/creatorbridge-multiuser.md

**Authority:** work/task-progress/multiplatform-mcp.md remains the sole status record. This file describes implementation, not a competing completion ledger. Existing branch contains the uncommitted prior delivery; work in place to preserve it. User already authorized execution, so proceed without redundant approval gates or automatic commits.

## Task 1: Scoped storage and identity

Files: storage.py, identity.py, service.py, worker.py, tests/test_identity.py, tests/test_isolation.py.

- [ ] Write failing tests for missing identity and cross-user account/material/login/task access, including the same external account and idempotency key in different users.
- [ ] Run the targeted tests to confirm failures before implementation.
- [ ] Add transaction-safe migration from legacy schema, scoped unique constraints and lookups. Preserve encrypted values and IDs. Add explicit Principal context and fail-closed ownership.
- [ ] Implement password/session/API Key lifecycle and admin user creation/deactivation; store token digests, never plaintext secrets.
- [ ] Restore worker owner context; reuse the same Application operations for MCP and web lists, lookup and publishing.
- [ ] Test migration/reopen, disabled users and queue execution. Review storage and identity before integration.

## Task 2: MCP, management API and webpage

Files: server.py, web.py, static/index.html, static/app.js, static/style.css, cli.py, tests/test_web.py, tests/test_multiuser_mcp.py.

- [ ] Write failing API tests for password login, Cookie/CSRF, two-user isolation, own Key management, revocation and administrator restrictions.
- [ ] Implement authenticated HTTP MCP requests with Principal derived from the key; attach management routes and static assets on the same server/lifespan.
- [ ] Implement Pydantic management endpoints invoking Application and identity operations; sanitize validation/errors and enforce same-origin security.
- [ ] Deliver responsive management screens: overview, QR login, accounts, materials, publishing/task history, keys and users. Render untrusted strings as text.
- [ ] Run official MCP clients concurrently using two users and test guessed foreign resource IDs across all operations.
- [ ] Open the actual browser, perform account/session/key/user operations, and capture UI evidence.

## Task 3: Rename and delivery

Files: package directory, pyproject.toml, config.py, README, Dockerfile, compose, examples and tests.

- [ ] Rename the active package to creatorbridge and CLI/package to creatorbridge; retain deliberate legacy env compatibility.
- [ ] Update dependencies/lockfiles, include webpage assets in the wheel and verify installed artifact behavior.
- [ ] Validate legacy database migration against a copy; back up before applying to actual local state. No real publish operation.
- [ ] Run full tests, lint, compile and browser checks. Request an independent security/authorization review, fix findings and recheck affected behavior.
- [ ] Record evidence, limitations and launch instructions in the authoritative progress record and final response.
