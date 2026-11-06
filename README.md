# CreatorBridge

多用户创作者工作台与 MCP 服务，统一编排抖音、小红书的账号、登录、素材、发布任务与评论／私信互动。提供管理网页及官方 MCP SDK 的 **Streamable HTTP / stdio** 入口，两种入口复用应用服务与权限检查。

每位用户拥有独立账号池、素材、扫码会话和任务。管理员负责开通/停用用户，也只能操作自己的业务数据。网页以密码和会话 Cookie 登录；AI 客户端使用用户在网页创建的个人 API Key。

```mermaid
flowchart LR
    A[AI / MCP 客户端] --> M[CreatorBridge MCP :8080]
    M --> S[(SQLite / 加密凭证 / 持久任务)]
    M --> D[抖音 FastAPI :8009]
    M --> X[小红书 FastAPI :8010]
    D --> DP[抖音平台]
    X --> XP[小红书平台]
```

三个仓库独立运行，MCP 通过 HTTP 调用平台服务。平台业务不依赖 MCP，MCP 应用层不依赖传输；两个同名 `applications` 包不会装入同一进程。详见 [架构与范围](docs/architecture/three-service-integration.md)。

## 本地启动

要求 Python 3.12+，推荐 uv。平台仓库各自还需要 Node.js，按其 README 安装依赖并分别启动。

```powershell
cd E:\Program\CreatorBridge\CB_MCP
uv sync --frozen --extra dev
Copy-Item .env.example .env
.venv\Scripts\creatorbridge.exe keygen
```

把生成的密钥填入 `.env` 的 `CREATORBRIDGE_SECRET_KEY`，设置数据库路径、平台地址及密码。密钥必须与数据库一起保管并跨重启保持不变；新密钥不能解密旧账号。然后创建初始管理员，交互输入至少 12 字符的密码：

```powershell
.venv\Scripts\creatorbridge.exe bootstrap --username admin
```

已有部署继续使用原数据库与密钥。首次升级会在事务中将原账号、素材、登录及任务归属初始管理员（固定内部 ID `local`），保留原资源 ID 和加密内容；升级前停服务并用 SQLite backup 保存完整数据库。迁移失败回滚，不清空或自动重建数据。三个独立仓库统一放在 `E:\Program\CreatorBridge` 下：`CB_MCP`、`CB_DY`、`CB_XHS`。移动已有环境后，执行 `uv sync --frozen --extra dev` 修复本地包安装与命令入口，并核对外部客户端配置中的绝对路径。

```powershell
# 在本仓库目录启动，加载当前目录 .env
.venv\Scripts\creatorbridge.exe http
# http://127.0.0.1:8080/mcp
# 管理网页：http://127.0.0.1:8080/
```

登录管理网页后，可创建用户、扫码连接账号、登记素材、创建和查看发布任务、管理自己的 MCP 密钥。密钥仅创建时显示一次，撤销立即生效；停用用户会撤销该用户所有会话与密钥，重新启用后需重新登录并创建密钥。修改密码同样撤销现有会话与个人密钥。

配置示例见 [HTTP](examples/mcp-http.json) 与 [stdio](examples/mcp-stdio.json)。HTTP 使用网页创建的个人 API Key，不需要共享安装 Token。stdio 面向持有数据库和加密密钥的可信本机操作员，初始化后必须显式设置 `CREATORBRIDGE_STDIO_USER_ID`，通常多个用户都应连接 HTTP。Linux 使用 `.venv/bin/creatorbridge`。

同一数据库只允许一个运行实例。多个客户端请连接同一 HTTP 服务；不要同时让 HTTP 和 stdio 实例共享数据库。当前按用户隔离，尚无团队共享工作空间、计费或多进程扩容能力。

配置优先级为：显式参数、`CREATORBRIDGE_` 环境变量、旧 `FUX_` 环境变量、新前缀 `.env`、旧前缀 `.env`。保留旧默认数据库路径 `.local/fuxiaoyi.sqlite3`，避免静默丢失已保存账号。旧 `FUX_HTTP_TOKEN` 仅在管理员尚未初始化时兼容原单人实例；完成 bootstrap 后该入口永久关闭，须使用个人 Key。默认不信任转发头；部署 HTTPS 反向代理时显式设置 `CREATORBRIDGE_TRUSTED_PROXY_IPS`，并由代理清理客户端伪造的转发头。

## 工具与流程

| 工具 | 用途 |
| --- | --- |
| `platform_capabilities` | 查看支持能力和限制 |
| `bind_account` / `list_accounts` / `refresh_account` | 有效 Cookie 校验绑定、查询和刷新账号 |
| `login_start` / `login_poll` | 抖音、小红书二维码登录；小红书额外安全扫码也通过轮询返回 |
| `login_send_code` / `login_verify_code` | 用户要求发码后发送短信，再提交用户提供的验证码并续登 |
| `register_material` / `list_materials` | 登记、列出平台可下载的 HTTP(S) 素材 URL |
| `search_topics` | 按账号查询平台话题 |
| `publish_content` / `get_task` | 创建持久发布批次、查询各账号结果 |
| `list_content` / `list_comments` / `list_comment_replies` | 查自己的作品、评论及楼中楼 |
| `reply_comment` | 按账号、作品及评论 ID 回复文本 |
| `list_conversations` / `list_messages` | 查已有单人私信会话和历史；不标已读 |
| `reply_message` / `get_reply` | 回复已有会话、查询持久化回复状态 |

管理页“评论与私信”与 MCP 共用互动服务。回复参数为 `request` 对象，评论使用 `account_id, content_id, comment_id, text, idempotency_key`，私信使用 `account_id, conversation_id, text, idempotency_key`。私信目标必须先通过 `list_conversations` 取得；Cookie、会话票据及安全令牌由服务端保存，Agent 只使用账号和会话 ID。抖音私信最多 500 个 UTF-16 字符，小红书最多 1000 个。

发送前保存记录；同键同参数返回原结果，同键不同参数拒绝。结果为 `sending/succeeded/failed/unknown`；超时、取消、回执不完整或发送中重启归为 `unknown`，不会自动重发。用 `get_reply` 查记录，并先在平台核对未知结果。互动功能不会定时读取或自动生成回复。

2026-10-29 只读联调：抖音作品／评论／会话查询及私信安全令牌获取成功，但账号没有私信会话，历史缺少真实样本；小红书初次成功读取 3 个会话、14 条历史消息，随后评论请求触发 HTTP 461、验证类型 124，需要在官方平台完成安全验证。两个平台的真实回复尚未发送，不能以离线测试代替线上发送验收。详见 [互动协议与边界](docs/architecture/interactions.md) 和 [当前任务进度](work/task-progress/multiplatform-mcp.md)。

`login_start(platform="xhs")` 返回 `qrcode_format="url"` 的二维码内容，客户端可将 `qrcode` 编码成图片供用户扫描。若 `login_poll` 返回 `verification_required` 和新的 `qrcode`，需要同一个已登录的小红书 App 完成安全验证（当前支持官方 `verifyType=124`），之后继续轮询。这种安全验证二维码约一分钟失效，应及时展示并持续轮询。抖音仍返回原二维码图像数据。两平台确认扫码后先加密保存凭证，账号查询暂时失败时保留 `account_pending` 状态；再次轮询会直接重试账号查询，重启和二维码过期也不会丢失已确认凭证。只有账号查询成功才保存有效账号并公开 `confirmed`；完成扫码或验证本身不代表账号查询成功。其他风控类型明确失败，不自动跳过验证。

图文发布参数示例（账号和素材先通过工具登记；下方为 `tools/call` 的 arguments）：

```json
{
  "request": {
    "account_ids": ["account_..."],
    "kind": "image",
    "material_ids": ["material_..."],
    "title": "标题",
    "description": "正文中的空格会保留",
    "idempotency_key": "one-publication-20261028-001"
  }
}
```

视频使用 `kind=video` 和一个视频素材；抖音还须指定图片 `cover_material_id`。含小红书账号时，标题最多 20 字符、图文最多 18 张。整个批次校验后再入队，按账号分别执行。`publish_content` 会触发真实发布，只应在用户明确授权发布具体内容后调用。

相同幂等键与参数返回原任务，即使账号后来需要重新登录；同键不同参数会拒绝。仅新任务要求账号当前有效。状态为 `queued/running/succeeded/partial/failed/unknown`。超时、无法判定的业务状态、进程中断时已开始的任务记为 `unknown`，不会自动重发；先在平台核对，不要换幂等键重复提交。明确非零业务状态才是确定拒绝。排队任务会在重启后继续。`succeeded` 表示平台接口已接受，不能替代审核结果。

Cookie、签名密钥和扫码上下文用 Fernet 加密保存；工具输出和错误不返回这些内容，短信码不持久化。素材 URL、标题、正文、昵称与账号 ID 是普通业务记录，并非全库加密。有时效的素材 URL 应保证在排队及执行期间持续有效。

HTTP 与 stdio 在原始协议入口预校验 JSON-RPC 信封和具体客户端请求/通知；畸形输入仅返回固定协议错误或丢弃无效通知，不把原输入交给 SDK 的验证日志。当前工具不发起 sampling、elicitation 或 roots 请求，孤立的客户端 result/error 会在入口拒绝。传输及会话处理仍使用官方 MCP SDK（最低 1.30）。

stdio 还在入口约束握手顺序：首次 initialize 成功响应并收到 initialized 通知后才接收业务请求，ping 可在所有阶段使用。早到/重复的 initialized 不改变状态，重复 initialize 返回固定错误。服务只消费初始化和取消通知的必要字段，不转发取消原因、额外字段，以及无消费者的 roots、客户端 progress、task-status 通知，避免 SDK 的运行时拒绝与 DEBUG 日志带出秘密。HTTP 使用官方无状态会话规则，各客户端不共享 stdio 握手状态。

## 三服务 Compose

当前项目位于 `E:\Program\CreatorBridge\CB_MCP`，同级须存在 `CB_DY` 和 `CB_XHS` 的重构代码。

在 `.env` 配置 `CREATORBRIDGE_SECRET_KEY` 和 `PLATFORM_API_PASSWORD` 后：

```powershell
docker compose config --quiet
docker compose run --rm --no-deps mcp creatorbridge bootstrap --username admin
docker compose up --build -d
docker compose logs --tail 100 mcp
```

Compose 运行三个应用与抖音所需 Redis；仅将 MCP 8080 绑定到本机。平台 API 在内部网络访问，均启用密码。数据及临时素材使用独立卷。外部接入需配置 TLS 代理，并修改 Compose 内的 `CREATORBRIDGE_ALLOWED_HOSTS/CREATORBRIDGE_ALLOWED_ORIGINS`；当前示例没有开放公网。备份时停服务后保存完整数据卷及原加密密钥，避免只复制仍在 WAL 写入中的数据库主文件。

当前环境没有 Docker CLI，**镜像构建与 Compose 启动未执行**。

## 验证与源码

```powershell
.venv\Scripts\python.exe -m pytest -q
.venv\Scripts\python.exe -m ruff check src/creatorbridge tests
.venv\Scripts\python.exe -m ruff format --check src/creatorbridge tests
uv pip check --python .venv\Scripts\python.exe
```

[测试说明](docs/testing.md) 区分真实协议／本地 HTTP、平台替身和未完成的真实平台验收。没有以真实账号发布、点赞、评论或关注。

管理页面与后端位于同一仓库，无需单独启动前端项目：

```text
src/creatorbridge/
├── static/
│   ├── index.html    # 管理页面结构
│   ├── app.js        # 登录、账号、素材、发布任务及用户管理
│   └── style.css     # 页面样式
├── web.py            # 网页 HTTP API、会话和参数校验
├── service.py        # 网页与 MCP 共用的应用服务
├── identity.py       # 身份及权限
└── storage.py        # 按用户隔离的 SQLite 存储
```

素材库当前登记 HTTP(S) 文件链接，数据库保存名称、类型和 URL；发布时由平台服务下载并上传。页面尚未提供本地文件上传，也没有配置对象存储。

| 模块（`src/creatorbridge/`） | 职责 |
| --- | --- |
| `server.py`、`cli.py` | MCP schema、工具、传输、认证与生命周期 |
| `web.py`、`static/` | 管理网页及 Pydantic HTTP 参数适配，调用相同 Application |
| `identity.py` | 用户、scrypt 密码、会话、CSRF 与个人 API Key 生命周期 |
| `service.py`、`login.py`、`worker.py` | 应用编排、扫码状态机、发布执行 |
| `platforms.py` | 固定平台接口及响应适配，无通用 HTTP 代理工具 |
| `storage.py`、`runtime.py` | SQLite、加密、幂等任务、单实例锁 |

当前仓库只维护 Python 服务、管理页面、测试和部署配置。旧 Java/Maven、旧后台工具及验证页面已删除；历史实现可在 Git 历史中查询。后续按全新环境独立部署，不复用旧 MySQL、Redis 或 OBS。三服务 Compose 中的 Redis 是为抖音上传任务新建的独立实例。
