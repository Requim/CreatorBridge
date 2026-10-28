# 三服务重构实施计划

> 使用 subagent-driven-development 执行独立任务并复核。此文件为静态实施说明；唯一完成状态在 `work/task-progress/multiplatform-mcp.md`，不在此另维护进度。

**Goal:** 小红书完成与抖音相同的 FastAPI/Pydantic 解耦；CreatorBridge 以 Python MCP 重写并编排两个平台。

**Architecture:** 两个平台作为独立 HTTP 服务；MCP 只导入自己的应用服务与有类型的 HTTP 适配器。SQLite 持久化业务状态，Fernet 加密平台凭证。stdio 和 Streamable HTTP 共用同一工具及应用层。

**Tech Stack:** Python 3.12、FastAPI、Pydantic 2、官方 mcp Python SDK、httpx、SQLite、cryptography、pytest、Ruff、Node.js。

**Spec:** `docs/architecture/three-service-integration.md`

## 全局约束

- 代码位于用户指定的 `E:/Program/MoreCreator_By_xhs`、`E:/Program/Fuxiaoyi_Back`，使用已建立的 codex 分支；原抖音重构及认证证据保持原样。
- 不提交、推送或部署；不使用旧 Java 配置中的线上数据库、Redis、OBS 或 JWT 凭证。
- 不执行真实平台发布/点赞/评论。测试用替身验证平台上游，真实本地 MCP 初始化和工具调用另行验收。
- 缺失的旧平台接口不通过空实现或假成功补齐；平台能力、网络错误、业务失败和未知外部结果分别表达。

## Task 1：源码基线、能力表和设计

产物：本设计、`work/evidence/repository-baseline.json`、权威进度。核对两个 clone 的 HEAD 与当前路由表；比较旧 `PublicMoreApiConfig.java`，保留原配置引用 11/15 路径、本地覆盖 4/10 的证据。用户选择 Python 重写作为架构决定，后续实现不再依赖 Java。

## Task 2：小红书 18 接口解耦

要求与文件边界完整列于 `work/briefs/xhs-refactor.md`。先新增协议和接口回归，复现 Sanic/请求对象耦合，再实现 Settings、Pydantic、HTTP 适配、XhsService、注入协议/签名/文件依赖。运行全量测试、Ruff、编译、真实本地 Node 假 Cookie 签名。报告由独立 reviewer 检查规格和质量。

输入合同：现有 `/api/xhs/*`。输出合同：`POST /api/xhs/creator_info`、`get_suggest_topic`、`create_images_note`、`create_note` 等仍返回 `code/msg/data`，MCP 通过 HTTP 使用，不导入 `applications`。

## Task 3：MCP 的存储、平台合同与应用服务

文件：新建 `src/creatorbridge/{config,models,errors,storage,platforms,service,worker}.py` 及相应 tests。新建 Python pyproject；旧 Java 代码只作流程参考，不加入新构建。

Settings 使用 `FUX_` 前缀，数据库默认 `.local/fuxiaoyi.sqlite3`，平台默认 `http://127.0.0.1:8009` 和 `http://127.0.0.1:8010`，平台密码只在服务端配置。凭证密钥由 `FUX_SECRET_KEY` 提供；HTTP Token 由 `FUX_HTTP_TOKEN` 提供。首版为单操作者实例。

应用服务明确区分账号、素材、登录、发布。平台适配器消费 cookie，输出标准化账号 ID/昵称；对抖音校验 `status_code=0` 和 user，对小红书校验其真实 creator_info 成功字段及非空账号身份。未知响应结构返回错误，不存假账号。HTTP 外层 code=200 不等于平台业务成功。

测试先行示例：

```python
async def test_business_failure_does_not_bind_account(service, platform):
    platform.account_error = True
    with pytest.raises(PlatformError):
        await service.bind_account(platform="douyin", cookie="fake-cookie")
    assert service.list_accounts() == []
```

扫码会话和账号凭证加密存储，公开结果不得包含 cookie/token/std_verify_token。抖音验码成功后继续使用原二维码和 biz_params/std_verify_way 查询，只有 confirmed + 有效账号信息才完成绑定。XHS 的二维码登录明确 unsupported。

发布记录幂等键、请求摘要和账号子任务；同键同请求返回原任务，同键异请求返回冲突。排队任务持久化；启动时把遗留 running 转 unknown，queued 可继续。实际发送超时不自动重试。测试覆盖加密、重启、同键冲突、MFA、响应成功码及错误分层。

## Task 4：MCP 工具与两个传输

文件：`server.py`、`cli.py`、`__main__.py`、`tests/test_mcp*.py`。使用官方 SDK 提供 initialize、tools/list、tools/call；每个工具有明确 schema 和读写属性，不实现通用任意 URL 调用工具。

工具覆盖平台能力、账号列表/绑定/刷新、抖音登录开始/查询/短信发码/验码、素材登记/查询、话题、发布和状态。工具绑定应用服务；stdio 不往 stdout 打日志；HTTP 无 Token 或错误 Token 都拒绝执行，非本机监听时也不得绕过认证。启动/退出要关闭 worker、HTTP 和数据库资源。

真实协议测试使用官方 `ClientSession`，例如：

```python
async with ClientSession(read, write) as client:
    await client.initialize()
    tools = await client.list_tools()
    assert any(t.name == "platform_capabilities" for t in tools.tools)
    result = await client.call_tool("platform_capabilities", {})
    assert not result.isError
```

## Task 5：整合运行与交付

文件：CreatorBridge `Dockerfile`、`compose.yaml`、`.env.example`、`README.md`、MCP 客户端配置示例、`tests/test_integration*.py`。Compose 按同级目录构建三个服务；平台进程彼此隔离。SQLite 数据和密钥持久化说明明确，重启测试使用临时数据库。

验证真实回环 HTTP/MCP，平台外部上游使用替身。至少核对两个平台的账号和发布载荷映射、MFA 续登、工具异常、任务状态和重复提交。记录 stdout 原始证据及去敏结果；最终复核覆盖本地运行、测试、依赖检查、差异检查和旧秘密不会进入 MCP 输出。Docker 缺失时静态核对并明确未构建，不声称已部署。
