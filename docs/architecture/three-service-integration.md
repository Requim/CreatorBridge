# 三个平台服务的整合设计

用户已选择：舍弃旧 Java 运行架构，只提取必要业务流程，以 Python 重写 CreatorBridge MCP 服务；小红书沿用已验收的抖音 FastAPI + Pydantic + 独立业务层模式。

## 服务职责

```mermaid
flowchart TB
    Agent[AI / MCP 客户端] -->|stdio 或 Streamable HTTP| MCP[CreatorBridge MCP\n账号 / 素材 / 登录会话 / 发布任务]
    MCP --> DB[(SQLite 持久化\n加密保存平台凭证)]
    MCP -->|内部 HTTP / Pydantic 合同| DY[抖音 FastAPI :8009]
    MCP -->|内部 HTTP / Pydantic 合同| XHS[小红书 FastAPI :8010]
    DY --> Douyin[抖音创作者平台]
    XHS --> Xiaohongshu[小红书平台]
```

三个仓库分别部署、分别管理依赖。两个平台仓库都使用 `applications` 等顶级包名，因此不把它们直接导入同一 Python 解释器。CreatorBridge 仅通过内部 HTTP 访问平台服务，持有平台地址和服务密码；平台服务不连接 CreatorBridge 的数据库。第一版无需服务发现、Kubernetes 或独立消息队列。

新 MCP 实际调用的路径、字段及成功/未知判据见 [平台合同](platform-contracts.md)。

CreatorBridge 不再运行旧 Spring Boot，不沿用旧数据库、Redis、OBS 或 JWT 的真实配置。原 Java 实现用于提取流程，旧设备、种草、营销和通用 CRUD 不自动变成 MCP 工具。新运行入口、依赖与测试完全属于 Python 项目。

## 接口与业务边界

小红书保留现有 `/api/xhs/*` 的 18 条 POST 路径及 `code/msg/data` 响应，继续接收 JSON、表单、文件与 URL 素材。FastAPI 只负责输入和输出；Pydantic 模型、XhsService、协议客户端、文件存储和签名器均可在没有 Web 请求上下文时调用。优先提供本地 Node 签名器，保留可配置 HTTP 签名适配，不让业务依赖签名 Web 框架。

CreatorBridge 使用官方 Python MCP SDK，提供有明确参数模型的业务工具：查看平台能力、绑定及查询账号、两平台二维码登录、抖音短信及小红书二次扫码验证、登记及查询素材、按账号提交图文/视频发布任务、查询任务结果、搜索话题。工具直接调用应用服务，不用通用 HTTP 代理工具，也不把每个旧 Controller 自动暴露出去。

MCP 的账号输出不含 Cookie、验证令牌或加密后的秘密。Cookie 和扫码上下文在服务端以 Fernet 加密保存，密钥来自环境配置。当前 CreatorBridge 已增加同实例用户隔离：网页会话及 MCP 个人 API Key 解析为同一 Principal，应用服务与 Store 校验用户归属；账号、素材、登录、任务和幂等键均按用户隔离。管理员管理用户访问权限，不绕过业务归属。后台队列按原用户恢复上下文。

管理网页和 MCP 共享一个进程、数据库与应用生命周期。stdio 仅供可信本机操作员，初始化后必须显式指定用户；共享服务采用 HTTP。具体设计见 [CreatorBridge 多用户设计](creatorbridge-multiuser.md)。

多用户提供的素材 URL 在两套平台下载层实行公网地址策略：所有 DNS 结果必须安全，连接固定已验证 IP，HTTPS 保留原 Host/SNI 和证书验证；逐次检查重定向，禁用环境代理，下载请求不携带平台 Cookie。内网、回环及链路本地素材地址不能使用。

## 已核对的能力差异

| 源码 | CreatorBridge 原配置引用 | 当前本地仓库覆盖 | 尚未包含 |
| --- | --- | --- | --- |
| 小红书 | 11 个不同路径 | 4 个：发布图文、发布视频、话题、笔记列表 | 7 个：`captcha_init`、`check_login`、`login_qr_code`、`me`、`me_v2`、`query_captcha`、`user_detail` |
| 抖音 | 15 个不同路径 | 10 个：登录、短信验证、发布及部分创作者查询 | 5 个：`multiple_aweme_detail`、`user_data_by_short`、`user_data_by_uid`、`user_data_v4`、`user_post_v3` |

以上表格是初始拉取基线，不等于最终覆盖率。真实验收阶段已补齐小红书 `login_qr_code`、`check_login`、`captcha_init`、`query_captcha`、`me_v2` 五条路径，当前小红书共 23 条 POST 路径。小红书 `creator_info` 的展示信息与身份字段不同，MCP 改用 `me_v2` 的稳定用户 ID；每个平台有独立适配器。原系统的快手、通用采集和旧设备管理不属于这三个仓库组成的首版运行能力。

## 登录与发布流程

抖音：创建服务端登录会话 → 返回二维码与会话 ID → 查询扫码状态 → 必要时发送/提交短信验证码 → 将 `biz_params`、`std_verify_way` 等安全上下文附回同一二维码查询 → 仅在 `confirmed` 且账号查询成功后保存账号。二维码过期、需要验证和登录成功是不同状态；验码成功本身不代表登录成功。短信调用失败或结果未知不自动重发。

小红书：创建匿名扫码会话 → 用户扫码确认 → 如遇 471/124，初始化官方 App 二次验证二维码并持续查询 → 二次验证状态 4 后续登原二维码 → 先保存加密登录凭证 → 调用 `me_v2` 并要求 `guest=false`、有效用户 ID 和昵称 → 保存账号。也保留有效 Cookie 校验绑定；未知风控类型明确报错。二维码只向客户端公开必要的扫码内容，Cookie 与验证上下文保留在服务端。

发布：登记 HTTP/HTTPS 素材 URL → 校验账号、内容和平台能力 → 按幂等键写入任务 → 后台执行对应平台发布 → 持久化结果 → 通过 MCP 查询。工具不传输大块二进制素材，不向客户端返回平台凭证。跨平台批量发布由同一任务编排层拆成账号任务，各子任务独立记录结果。

SQLite 保存账号、素材、扫码会话、任务及幂等键。重启后可以继续未执行的排队任务；中途已开始发送的发布任务记为结果未知，不自动重发。网络超时与明确业务失败分开，防止重复发布。平台服务仍管理自己的临时素材和底层上传任务。

## 验证与部署

每个仓库独立 `.venv` 和测试；通过测试替身验证上游协议，禁止测试操作真实账号或发布内容。运行官方 MCP 客户端执行 initialize、tools/list 和 tools/call，验证 schema、错误结果、认证和任务恢复。整合验证区分真实回环 HTTP/MCP 与被替换的平台上游；不将替身成功写成真实平台通过。

CreatorBridge 提供 Dockerfile、三服务 Compose、环境示例、stdio 和 HTTP 客户端配置。Compose 构建上下文按三个仓库在 `E:/Program` 同级布局配置。真实扫码、真实账号和发布验收须分别记录；已有抖音登录实测可作为原平台服务证据，不能替代新 MCP 的运行验证。

## 方案取舍

用户选择全新 Python MCP 后，原先“Java 内新增 MCP 入口”和“Python 代理旧 Java REST”两种方案不再实施。新方案统一运行语言、去掉旧 Java 的启动依赖；代价是新 MCP 仅承接上述经过明确选择的业务流程，旧管理后台的全部功能和历史数据不会自动迁移。
