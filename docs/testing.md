# 验证范围与复现

验证日期：2026-10-28。自动回归使用生成的临时密钥、临时 SQLite、假 Cookie 和虚构平台响应；另行完成真实 MCP 登录验收，使用本次新生成的配置和独立数据库，没有修改此前抖音登录证据。

| 本次检查 | 实际结果 |
| --- | --- |
| CreatorBridge 完整回归 | 124 passed，无 skip；含真实 stdio、回环 HTTP、双用户 MCP 和三服务适配层测试 |
| 抖音完整回归 | 99 passed；一个既有 AnyIO 弃用警告 |
| 小红书完整回归 | 173 passed，原 18 路径加 5 条登录/身份路径；去除一项重复的源码文本断言 |
| Python 静态及依赖检查 | 三仓库 Ruff 和依赖兼容通过；CreatorBridge/小红书完整格式检查通过，抖音保留历史文件行尾 |
| CreatorBridge 0.2.0 安装包 | wheel、sdist 构建通过；19 个源文件/静态资源逐字节匹配，隔离加载 wheel 后网页、JS/CSS、登录及匿名拒绝验证通过；分发包无旧 Java 或私有运行数据 |

## CreatorBridge

在仓库目录执行 `uv sync --frozen --extra dev`，然后 `.venv\Scripts\python.exe -m pytest -q`。

- 存储和业务：凭证/登录上下文加密，账号业务失败不得落库，幂等键冲突，排队恢复和运行中任务转 unknown，独占数据库锁，取消及超时不重发。
- 官方 MCP 客户端：真实 stdio 子进程、真实回环 Uvicorn HTTP；initialize、13 个 tools/list、参数 schema、tools/call、Bearer 认证、错误脱敏、二维码与短信续登编排、任务查询。
- `test_review_regressions.py`：原始 HTTP/stdio 畸形信封、工具参数容器、初始化、通知、孤立响应和非法 JSON 的响应/日志/stdout/stderr 脱敏；真实 stdio 子进程在初始化前、响应前流水线、等待 initialized、ready 和重复握手时的合法 schema 输入与 DEBUG 日志检查（含 `_meta`/extra），各阶段 ping 仍可用；无状态 HTTP 合法通知的 DEBUG 日志检查；两平台缺失、无效和明确业务状态；发布 worker 的 unknown/failed 与不重试；扫码确认后的账号查询超时/拒绝、应用和数据库重开后恢复；账号失效时幂等回查、冲突与两个数据库连接并发提交。所有上游均为假响应。
- `test_three_services.py`：用两个平台各自 `.venv` 启动真实 FastAPI HTTP 适配层，MCP 通过真实 HTTP 调用；校验密码、账号/话题、图文/视频参数映射、空格、任务结果和封面。**平台业务方法被替换，未验证该测试中的真实签名、上传或平台接收。** 这不是线上发布验收。

三服务测试默认寻找同级仓库，可用 `FUX_TEST_DOUYIN_REPO`、`FUX_TEST_XHS_REPO` 覆盖。缺少平台解释器时该项 skip；本次在用户指定三个目录实际运行通过，不能把将来的 skip 记为联调通过。

## 同实例多用户与管理网页

- `test_identity.py`、`test_isolation.py`：密码哈希、个人 Key/会话撤销、停用用户、管理员权限、跨用户资源与幂等键、旧数据库迁移及故障回滚、后台 worker 并发恢复用户上下文、缺失身份在外部请求前拒绝。
- `test_multiuser_mcp.py`：两个官方 SDK 客户端并发连接同一实际 Uvicorn；账号、素材、扫码轮询/发码/验码、话题、发布资源和任务查找隔离；个人 Key 撤销以及配置值与个人 Key 相同的兼容情况。上游平台替身，不代表真实内容发布。
- `test_web.py`：网页登录、HttpOnly Cookie、CSRF、跨站登录拒绝、匿名/普通用户权限、网页与 MCP 共享归属检查和密钥撤销。`test_key_revocation.py` 使用原始 TCP 延迟提交请求体，证明已撤销 Key 无法在工具执行时继续使用。
- `test_cli.py` 从生产 CLI 启动实际 Uvicorn，验证伪造 X-Forwarded-For 不能绕过默认登录限流。stdio 官方子进程验证初始化后必须显式选择用户。
- 两个平台 `test_public_download.py` / `test_download_security.py`：拒绝内网、回环、IPv6 站点本地和混合 DNS；验证公网 IP 固定连接、TLS SNI/Host、每次重定向、安全下载隔离和所有图文/视频/封面入口。新增测试使用模拟 DNS/HTTP/TCP，不访问真实第三方平台。
- 浏览器实际登录管理员与普通验收用户，查看独立账号池，登记普通用户素材、注销并切换身份，确认素材不出现在管理员空间；停用验收用户后原会话返回登录页。浏览器日志无 error/warn。普通验收用户随后已停用。
- 真实数据库副本迁移核对全部原字段、原 ID 和密文不变，两个账号可解密；保留升级前备份，再对本地实例应用。真实 MCP 与网页均能读取迁移账号，三服务重启后抖音、小红书真实刷新成功。去敏证据见 `work/evidence/creatorbridge-migration.json`、`creatorbridge-live.json`、`creatorbridge-checks.json`，浏览器截图同目录。

独立评审发现的旧共享令牌残留、转发头信任、延迟请求密钥撤销、登录锁增长、下载 SSRF（包括 IPv6 站点本地地址）均已修复并复核。当前按用户隔离、单进程 SQLite，未验证多副本部署或完整商业 SaaS。

## 小红书

在 `E:\Program\CreatorBridge\CB_XHS` 执行其 README 的 pytest、Ruff 与 Node 签名检查。测试覆盖原 18 条路由、新增 5 条登录/身份路由、参数来源、multipart/URL、正文签名一致、分片与轮询、资源和生命周期。新增验证还覆盖匿名 Cookie 创建、471/124 二次扫码、缺失凭证拒绝、访客/未知身份标志拒绝和已确认凭证恢复。

## 真实 MCP 登录验收

官方 SDK 客户端通过本机 Bearer HTTP MCP 调用三个实际服务，未替换平台业务、签名器和网络。初始化及列举 13 个工具成功。小红书完成登录扫码、471/124 App 二次扫码、确认凭证保存、账号查询；实际 `creator_info` 无稳定 ID，故新增 `me_v2` 并用真实 `user_id/nickname/guest=false` 验证。抖音完成扫码、用户授权发码、短信验码续登与账号查询。两平台账号均保存为 active，并完成账号刷新和运行实例重启恢复检查。去敏记录见 `work/evidence/live-mcp-login.json`。

## 源码清理与发布结果回归

旧 Java/Maven、旧后台 CRUD 工具和旧接口验证页面已从当前源码移除。两个平台删除无运行引用的日志、框架空包、兼容别名及工具函数；保留现有接口、签名资源和抖音 Redis 上传任务存储。完整回归共 396 项通过。独立评审在临时目录按 Docker 的显式复制范围加载两个平台，核对全部路由和签名资源；CreatorBridge 静态页面也能独立加载。

小红书发布响应通过 `result` 判定成功，并兼容 `code`；两字段并存时都须成功。回归覆盖图文/视频、业务失败、未知结果、结果持久化、网页/MCP 查询、幂等和用户隔离。自动测试使用平台替身；用户先前发布后删除的历史笔记无法补回原响应，未将其状态改写成成功。

本机三个实际服务清理后重启，通过官方 MCP SDK 分别刷新抖音、小红书账号成功，用户、账号、素材、任务及子任务数量与清理前一致。没有执行真实平台发布。去敏证据见 `work/evidence/cleanup-live-checks.json`、`cleanup-package-checks.json`。

## 尚未验证

- 两个平台真实发布、上传、评论、点赞、关注与审核结果。
- Docker 构建和 Compose 启动：当前环境没有 Docker CLI。

这些边界不能用替身测试或静态配置检查改写为已通过。
