# 小红书 FastAPI 与 Fuxiaoyi MCP 重构整合

- 任务标识：`multiplatform-mcp`
- 修订版本：`16`
- 最近更新：`2026-10-28T08:54:40.167206+00:00`
- 目标：在 E:/Program 同级重构小红书平台并以 Python 重写 Fuxiaoyi MCP，整合已重构的抖音服务，交付实际协议验证、测试及部署文档。 继续从 MCP 入口完成真实平台扫码登录和账号查询验收。 将 MCP 产品更名 CreatorBridge，增加同实例用户隔离和共用应用服务的管理网页。

## 当前状态

整体状态：已完成

## 约束

- 唯一权威计划与状态为本记录，静态设计与实施说明只作为产物。
- 两个新仓库使用用户指定目录和 codex 分支；抖音现有工作及私密登录证据保持原样。
- 本轮用户已授权提交和推送；不部署，不使用 Java 旧配置中的线上数据库/Redis/OBS/JWT 凭证。
- 不执行真实平台发布、评论、点赞或关注；外部平台替身与真实本地 MCP/HTTP 验证明确区分。
- 用户明确选择舍弃 Java 运行代码，以 Python MCP 重写，只提取必要账号/素材/登录/发布流程。

## 输入基线

- `MoreCreator_By_xhs/applications/src/xhs/__init__.py`：18 条 Sanic POST 路由，基线 6618134。
- `Fuxiaoyi_Back/src/main/java/cn/cqxy/newec/config/PublicMoreApiConfig.java`：旧 Java 服务平台调用配置，基线 4ec0dff；仅作流程参考。
- `MoreCreator_by_douyin_v260418/work/task-progress/fastapi-decoupling.md`：已完成的 FastAPI 重构及真实登录验收模式。

## 验收项

- `AC-1`：两个仓库在 E:/Program 同级完整拉取，基线和功能差异可复核。
- `AC-2`：小红书 18 条 POST 路径以 FastAPI/Pydantic 保持兼容，业务与协议无 Web 耦合。
- `AC-3`：新 Python MCP 完成官方协议初始化、工具列举/调用、参数和错误合同，stdio/HTTP 可运行。
- `AC-4`：账号/素材/抖音登录/发布任务通过类型化平台适配器编排，秘密加密与幂等/恢复行为正确。
- `AC-5`：三个服务的运行、配置、契约联调、测试及独立评审通过，未验证范围明确。
- `AC-6`：整合架构与必要业务范围有源码依据，并符合用户选择的 Python MCP 重写方向。
- `AC-7`：恢复旧 Fux 的小红书扫码登录流程；协议在平台服务、状态编排在 MCP，凭证不外泄。
- `AC-8`：通过官方 MCP 客户端连接实际服务，验证真实平台扫码登录、账号查询与持久化，明确未通过和未执行范围。
- `AC-9`：Python 产品名称、入口及部署说明统一更名且原数据可恢复。
- `AC-10`：经认证的用户身份贯穿账号、素材、登录会话、任务与后台执行；两用户越权测试通过。
- `AC-11`：管理网页完成用户登录及主要管理流程，与 MCP 共用应用服务；真实浏览器和协议验收有证据。
- `AC-12`：修复小红书发布结果识别并以只读证据核对历史未知任务，不重复发布
- `AC-13`：清理当前三个仓库中旧Java/Maven、旧后台工具和确认无用的代码/配置，明确管理页源码位置；保留现有应用、接口、账号和数据，通过回归与打包核验。

## 交付单元

| 单元 | 必需 | 状态 | 依赖 | 产物 | 验收 |
| --- | --- | --- | --- | --- | --- |
| `U-1` 仓库拉取与源码能力基线 | 是 | 已完成 | 无 | Fuxiaoyi_Back/work/evidence/repository-baseline.json | AC-1=通过 |
| `U-2` 整合架构与实施契约 | 是 | 已完成 | U-1 | Fuxiaoyi_Back/docs/architecture/three-service-integration.md, Fuxiaoyi_Back/docs/architecture/platform-contracts.md | AC-6=通过 |
| `U-3` 小红书 18 接口 FastAPI 解耦 | 是 | 已完成 | U-2 | MoreCreator_By_xhs/applications/src/xhs/models.py, MoreCreator_By_xhs/applications/src/xhs/service.py, Fuxiaoyi_Back/work/evidence/xhs-implementation-report.md | AC-2=通过 |
| `U-4` 新 MCP 协议及传输层 | 是 | 已完成 | U-2 | Fuxiaoyi_Back/src/creatorbridge/server.py, Fuxiaoyi_Back/tests/test_mcp.py, Fuxiaoyi_Back/work/evidence/mcp-review-fixes.md, Fuxiaoyi_Back/src/creatorbridge/protocol.py | AC-3=通过 |
| `U-5` MCP 应用服务与持久化编排 | 是 | 已完成 | U-2 | Fuxiaoyi_Back/src/creatorbridge/service.py, Fuxiaoyi_Back/src/creatorbridge/storage.py, Fuxiaoyi_Back/tests/test_service.py, Fuxiaoyi_Back/work/evidence/mcp-review-fixes.md, Fuxiaoyi_Back/src/creatorbridge/login.py, Fuxiaoyi_Back/tests/test_review_regressions.py | AC-4=通过 |
| `U-6` 三服务整合验证与交付 | 是 | 已完成 | U-3, U-4, U-5 | Fuxiaoyi_Back/README.md, Fuxiaoyi_Back/compose.yaml, Fuxiaoyi_Back/tests/test_three_services.py, Fuxiaoyi_Back/work/evidence/final-checks.json, Fuxiaoyi_Back/docs/testing.md, Fuxiaoyi_Back/work/evidence/independent-review.md, Fuxiaoyi_Back/work/evidence/package-check.txt, Fuxiaoyi_Back/work/task-evaluations/multiplatform-mcp.json | AC-5=通过 |
| `U-7` 小红书扫码能力溯源与恢复 | 是 | 已完成 | U-3, U-5 | MoreCreator_By_xhs/applications/src/xhs/client/login.py, MoreCreator_By_xhs/tests/test_qr_login.py, Fuxiaoyi_Back/src/creatorbridge/login.py, Fuxiaoyi_Back/tests/test_xhs_login.py, Fuxiaoyi_Back/work/evidence/live-mcp-login.json | AC-7=通过 |
| `U-8` 从 MCP 入口进行真实登录与只读验收 | 是 | 已完成 | U-6 | Fuxiaoyi_Back/work/evidence/live-mcp-login.json, Fuxiaoyi_Back/docs/testing.md | AC-8=通过 |
| `U-9` CreatorBridge 命名与兼容配置 | 是 | 已完成 | U-6 | Fuxiaoyi_Back/pyproject.toml, Fuxiaoyi_Back/src/creatorbridge/config.py, Fuxiaoyi_Back/README.md | AC-9=通过 |
| `U-10` 同实例用户隔离 | 是 | 已完成 | U-6 | Fuxiaoyi_Back/src/creatorbridge/identity.py, Fuxiaoyi_Back/src/creatorbridge/storage.py, Fuxiaoyi_Back/tests/test_multiuser_mcp.py, Fuxiaoyi_Back/work/evidence/creatorbridge-review.md, Fuxiaoyi_Back/work/evidence/creatorbridge-migration.json | AC-10=通过 |
| `U-11` 管理网页与共享权限验收 | 是 | 已完成 | U-10 | Fuxiaoyi_Back/src/creatorbridge/web.py, Fuxiaoyi_Back/src/creatorbridge/static/app.js, Fuxiaoyi_Back/work/evidence/creatorbridge-dashboard.png, Fuxiaoyi_Back/work/evidence/creatorbridge-user.png, Fuxiaoyi_Back/work/evidence/creatorbridge-live.json, Fuxiaoyi_Back/work/evidence/creatorbridge-checks.json | AC-11=通过 |
| `U-12` 小红书发布结果识别与历史任务核对 | 是 | 已完成 | 无 | Fuxiaoyi_Back/src/creatorbridge/platforms.py, Fuxiaoyi_Back/tests/conftest.py, Fuxiaoyi_Back/tests/test_platforms.py, Fuxiaoyi_Back/tests/test_review_regressions.py, Fuxiaoyi_Back/tests/test_mcp.py, Fuxiaoyi_Back/tests/test_web.py, Fuxiaoyi_Back/work/evidence/xhs-publish-result-fix.json | AC-12=通过 |
| `U-13` 删除旧Java及全项目冗余代码 | 是 | 已完成 | 无 | Fuxiaoyi_Back/README.md, Fuxiaoyi_Back/.gitignore, Fuxiaoyi_Back/docs/architecture/three-service-integration.md, Fuxiaoyi_Back/docs/architecture/platform-contracts.md, Fuxiaoyi_Back/docs/testing.md, Fuxiaoyi_Back/work/evidence/cleanup-baseline.json, Fuxiaoyi_Back/work/evidence/cleanup-checks.json, Fuxiaoyi_Back/work/evidence/cleanup-package-checks.json, Fuxiaoyi_Back/work/evidence/cleanup-live-checks.json, MoreCreator_By_xhs/Dockerfile, MoreCreator_By_xhs/.dockerignore, MoreCreator_By_xhs/README.md, MoreCreator_By_xhs/applications/src/xhs/client/sign.py, MoreCreator_By_xhs/tests/test_contract.py, MoreCreator_by_douyin_v260418/Dockerfile, MoreCreator_by_douyin_v260418/README.md, MoreCreator_by_douyin_v260418/applications/src/douyin/core/common.py, MoreCreator_by_douyin_v260418/applications/src/douyin/core/bd.py, MoreCreator_by_douyin_v260418/libs/redis_client.py | AC-13=通过 |

## 阻塞与未决事项

- 无

## 下一步

- 无

## 关键决策

- `2026-10-28T14:02:57.321687+08:00` 采用全新 Python MCP 业务编排服务，舍弃 Java 运行架构。：用户明确选择 Python 重写；不再需要 Java/JDK 和旧线上数据服务。
- `2026-10-28T14:02:57.321687+08:00` 直接在指定同级 clone 的 codex 分支执行，复用一份权威进度。：用户明确指定 E:/Program 同级目录；两个 clone 本身与原抖音独立，避免额外 worktree 路径改变整合布局。
- `2026-10-28T14:02:57.321687+08:00` 共享学习保持 pending，不迁移或写入旧目录。：summarize 发现 legacy data，继续本地任务记录。
- `2026-10-28T14:45:47.722068+08:00` Remaining credential-leak P1 was repaired in the original fix unit and received a minimal independent re-review.：The same protocol boundary issue remained reproducible after the first scoped review; it was necessary to close it before accepting the delivery.
- `2026-10-28T14:55:02.072777+08:00` 继续真实 MCP 验收，并纠正小红书扫码能力判断。：旧 Java Fux 有扫码编排，调用的四条下层扫码路径未包含在小红书仓库；用户要求保留扫码流程并实际验证。
- `2026-10-28T15:22:25.443454+08:00` 小红书身份查询改用 me_v2，保留 creator_info 展示接口兼容。：真实返回的 creator_info 没有稳定账号 ID；me_v2 真实提供 user_id/nickname/guest，严格要求 guest=false。
- `2026-10-28T07:42:21.293701+00:00` 产品名 CreatorBridge；按用户隔离，管理员创建用户，保留单进程 SQLite。：用户授权命名和实现隔离及管理网页；沿用既有三服务边界。已授权设计继续执行，不重复审批，不自动提交或发布。
- `2026-10-28T08:13:07.726930+00:00` 完成 CreatorBridge；代码仓库路径保留原 Fuxiaoyi_Back，业务归属按用户。更新源路径与摘要，并以本轮完整回归及独立评审重新验证受影响旧单元。：用户授权产品更名、同实例隔离及管理网页；保留现有未提交工作和真实加密凭据。所有新功能本地完成，无自动提交、推送或公网部署。
- `2026-10-28T08:18:09.463110+00:00` 用户明确要求将三个服务的修改提交并推送，授权覆盖此前不提交/推送的约束。：本轮用户原文：将这几个服务的修改提交并推送。沿用现有 codex 开发分支，排除私密配置、账号数据库、临时脚本和进度提案，不修改远程默认分支。
- `2026-10-28T08:24:35.651050+00:00` 收到真实发布结果显示异常，新增U-12；历史发布结果未知时只查询，禁止重发。：用户确认App已能看到，但管理网页任务状态为unknown；该链路以前未真实发布验收。
- `2026-10-28T08:32:01.184738+00:00` 用户确认历史笔记已删除，因此保留原始unknown任务；修复未来发布响应解析，不重发、不伪造历史成功。：只读笔记列表未找到目标且用户已删除；原始响应已丢失，真实发布回归不可据模拟验证冒称。
- `2026-10-28T08:43:23.215576+00:00` 用户明确要求移除旧Java和全项目冗余；覆盖同级三个仓库。删除范围以无运行/测试/部署引用为证据，不删除真实数据或仍有用途的签名、任务存储、接口。：当前服务为Python MCP/FastAPI，旧Java/Maven和旧后台辅助工具已不参与构建运行；历史原文保留在Git提交中。已有提交推送授权继续有效。
- `2026-10-28T08:54:40.167206+00:00` 旧Java与两份过时实施计划从当前树移除，原始内容可从基线提交8281257及更早Git历史恢复；当前架构文档和本记录保留。：用户明确要求清理整个项目；已核对删除项无当前运行依赖。保留同级目录、实际数据/密钥、迁移逻辑、仍在使用的签名与任务存储。

## 外部操作账目

- 无

<!-- goal-delivery-progress:authoritative-json:v1 -->
```json
{
  "acceptance_criteria": [
    {
      "description": "两个仓库在 E:/Program 同级完整拉取，基线和功能差异可复核。",
      "id": "AC-1"
    },
    {
      "description": "小红书 18 条 POST 路径以 FastAPI/Pydantic 保持兼容，业务与协议无 Web 耦合。",
      "id": "AC-2"
    },
    {
      "description": "新 Python MCP 完成官方协议初始化、工具列举/调用、参数和错误合同，stdio/HTTP 可运行。",
      "id": "AC-3"
    },
    {
      "description": "账号/素材/抖音登录/发布任务通过类型化平台适配器编排，秘密加密与幂等/恢复行为正确。",
      "id": "AC-4"
    },
    {
      "description": "三个服务的运行、配置、契约联调、测试及独立评审通过，未验证范围明确。",
      "id": "AC-5"
    },
    {
      "description": "整合架构与必要业务范围有源码依据，并符合用户选择的 Python MCP 重写方向。",
      "id": "AC-6"
    },
    {
      "description": "恢复旧 Fux 的小红书扫码登录流程；协议在平台服务、状态编排在 MCP，凭证不外泄。",
      "id": "AC-7"
    },
    {
      "description": "通过官方 MCP 客户端连接实际服务，验证真实平台扫码登录、账号查询与持久化，明确未通过和未执行范围。",
      "id": "AC-8"
    },
    {
      "description": "Python 产品名称、入口及部署说明统一更名且原数据可恢复。",
      "id": "AC-9"
    },
    {
      "description": "经认证的用户身份贯穿账号、素材、登录会话、任务与后台执行；两用户越权测试通过。",
      "id": "AC-10"
    },
    {
      "description": "管理网页完成用户登录及主要管理流程，与 MCP 共用应用服务；真实浏览器和协议验收有证据。",
      "id": "AC-11"
    },
    {
      "description": "修复小红书发布结果识别并以只读证据核对历史未知任务，不重复发布",
      "id": "AC-12"
    },
    {
      "description": "清理当前三个仓库中旧Java/Maven、旧后台工具和确认无用的代码/配置，明确管理页源码位置；保留现有应用、接口、账号和数据，通过回归与打包核验。",
      "id": "AC-13"
    }
  ],
  "baseline_inputs": [
    {
      "path": "MoreCreator_By_xhs/applications/src/xhs/__init__.py",
      "summary": "18 条 Sanic POST 路由，基线 6618134。"
    },
    {
      "path": "Fuxiaoyi_Back/src/main/java/cn/cqxy/newec/config/PublicMoreApiConfig.java",
      "summary": "旧 Java 服务平台调用配置，基线 4ec0dff；仅作流程参考。"
    },
    {
      "path": "MoreCreator_by_douyin_v260418/work/task-progress/fastapi-decoupling.md",
      "summary": "已完成的 FastAPI 重构及真实登录验收模式。"
    }
  ],
  "blockers": [],
  "constraints": [
    "唯一权威计划与状态为本记录，静态设计与实施说明只作为产物。",
    "两个新仓库使用用户指定目录和 codex 分支；抖音现有工作及私密登录证据保持原样。",
    "本轮用户已授权提交和推送；不部署，不使用 Java 旧配置中的线上数据库/Redis/OBS/JWT 凭证。",
    "不执行真实平台发布、评论、点赞或关注；外部平台替身与真实本地 MCP/HTTP 验证明确区分。",
    "用户明确选择舍弃 Java 运行代码，以 Python MCP 重写，只提取必要账号/素材/登录/发布流程。"
  ],
  "decisions": [
    {
      "affected_units": [
        "U-2",
        "U-4",
        "U-5",
        "U-6"
      ],
      "reason": "用户明确选择 Python 重写；不再需要 Java/JDK 和旧线上数据服务。",
      "summary": "采用全新 Python MCP 业务编排服务，舍弃 Java 运行架构。",
      "timestamp": "2026-10-28T14:02:57.321687+08:00"
    },
    {
      "affected_units": [
        "U-1",
        "U-3",
        "U-4",
        "U-5"
      ],
      "reason": "用户明确指定 E:/Program 同级目录；两个 clone 本身与原抖音独立，避免额外 worktree 路径改变整合布局。",
      "summary": "直接在指定同级 clone 的 codex 分支执行，复用一份权威进度。",
      "timestamp": "2026-10-28T14:02:57.321687+08:00"
    },
    {
      "affected_units": [
        "U-6"
      ],
      "reason": "summarize 发现 legacy data，继续本地任务记录。",
      "summary": "共享学习保持 pending，不迁移或写入旧目录。",
      "timestamp": "2026-10-28T14:02:57.321687+08:00"
    },
    {
      "affected_units": [
        "U-4",
        "U-6"
      ],
      "reason": "The same protocol boundary issue remained reproducible after the first scoped review; it was necessary to close it before accepting the delivery.",
      "summary": "Remaining credential-leak P1 was repaired in the original fix unit and received a minimal independent re-review.",
      "timestamp": "2026-10-28T14:45:47.722068+08:00"
    },
    {
      "affected_units": [
        "U-7",
        "U-8"
      ],
      "reason": "旧 Java Fux 有扫码编排，调用的四条下层扫码路径未包含在小红书仓库；用户要求保留扫码流程并实际验证。",
      "summary": "继续真实 MCP 验收，并纠正小红书扫码能力判断。",
      "timestamp": "2026-10-28T14:55:02.072777+08:00"
    },
    {
      "affected_units": [
        "U-7",
        "U-8"
      ],
      "reason": "真实返回的 creator_info 没有稳定账号 ID；me_v2 真实提供 user_id/nickname/guest，严格要求 guest=false。",
      "summary": "小红书身份查询改用 me_v2，保留 creator_info 展示接口兼容。",
      "timestamp": "2026-10-28T15:22:25.443454+08:00"
    },
    {
      "affected_units": [
        "U-9",
        "U-10",
        "U-11"
      ],
      "reason": "用户授权命名和实现隔离及管理网页；沿用既有三服务边界。已授权设计继续执行，不重复审批，不自动提交或发布。",
      "summary": "产品名 CreatorBridge；按用户隔离，管理员创建用户，保留单进程 SQLite。",
      "timestamp": "2026-10-28T07:42:21.293701+00:00"
    },
    {
      "affected_units": [
        "U-2",
        "U-4",
        "U-5",
        "U-6",
        "U-7",
        "U-9",
        "U-10",
        "U-11"
      ],
      "reason": "用户授权产品更名、同实例隔离及管理网页；保留现有未提交工作和真实加密凭据。所有新功能本地完成，无自动提交、推送或公网部署。",
      "summary": "完成 CreatorBridge；代码仓库路径保留原 Fuxiaoyi_Back，业务归属按用户。更新源路径与摘要，并以本轮完整回归及独立评审重新验证受影响旧单元。",
      "timestamp": "2026-10-28T08:13:07.726930+00:00"
    },
    {
      "affected_units": [],
      "reason": "本轮用户原文：将这几个服务的修改提交并推送。沿用现有 codex 开发分支，排除私密配置、账号数据库、临时脚本和进度提案，不修改远程默认分支。",
      "summary": "用户明确要求将三个服务的修改提交并推送，授权覆盖此前不提交/推送的约束。",
      "timestamp": "2026-10-28T08:18:09.463110+00:00"
    },
    {
      "affected_units": [
        "U-12"
      ],
      "reason": "用户确认App已能看到，但管理网页任务状态为unknown；该链路以前未真实发布验收。",
      "summary": "收到真实发布结果显示异常，新增U-12；历史发布结果未知时只查询，禁止重发。",
      "timestamp": "2026-10-28T08:24:35.651050+00:00"
    },
    {
      "affected_units": [
        "U-12"
      ],
      "reason": "只读笔记列表未找到目标且用户已删除；原始响应已丢失，真实发布回归不可据模拟验证冒称。",
      "summary": "用户确认历史笔记已删除，因此保留原始unknown任务；修复未来发布响应解析，不重发、不伪造历史成功。",
      "timestamp": "2026-10-28T08:32:01.184738+00:00"
    },
    {
      "affected_units": [
        "U-13"
      ],
      "reason": "当前服务为Python MCP/FastAPI，旧Java/Maven和旧后台辅助工具已不参与构建运行；历史原文保留在Git提交中。已有提交推送授权继续有效。",
      "summary": "用户明确要求移除旧Java和全项目冗余；覆盖同级三个仓库。删除范围以无运行/测试/部署引用为证据，不删除真实数据或仍有用途的签名、任务存储、接口。",
      "timestamp": "2026-10-28T08:43:23.215576+00:00"
    },
    {
      "affected_units": [
        "U-2",
        "U-13"
      ],
      "reason": "用户明确要求清理整个项目；已核对删除项无当前运行依赖。保留同级目录、实际数据/密钥、迁移逻辑、仍在使用的签名与任务存储。",
      "summary": "旧Java与两份过时实施计划从当前树移除，原始内容可从基线提交8281257及更早Git历史恢复；当前架构文档和本记录保留。",
      "timestamp": "2026-10-28T08:54:40.167206+00:00"
    }
  ],
  "goal": "在 E:/Program 同级重构小红书平台并以 Python 重写 Fuxiaoyi MCP，整合已重构的抖音服务，交付实际协议验证、测试及部署文档。 继续从 MCP 入口完成真实平台扫码登录和账号查询验收。 将 MCP 产品更名 CreatorBridge，增加同实例用户隔离和共用应用服务的管理网页。",
  "next_steps": [],
  "operations": [],
  "overall_status": "completed",
  "revision": 16,
  "schema_version": 1,
  "task_id": "multiplatform-mcp",
  "title": "小红书 FastAPI 与 Fuxiaoyi MCP 重构整合",
  "units": [
    {
      "acceptance_results": [
        {
          "criterion_id": "AC-1",
          "evidence": [
            "Git fetch/clone 成功；XHS HEAD 6618134，Fux HEAD 4ec0dff。",
            "已核对小红书 18 条路由、旧 Fux 的 11/15 平台路径与 4/10 本地覆盖。"
          ],
          "status": "passed",
          "summary": "两个私有仓库均已拉取到指定同级目录并建立 codex 分支。"
        }
      ],
      "artifacts": [
        {
          "path": "Fuxiaoyi_Back/work/evidence/repository-baseline.json",
          "sha256": "e330d4acd0817c17e2342220eca33df45d048e5bc4cc8ce5032f66d98c3bfee4",
          "summary": "拉取、基线与能力对比去敏记录"
        }
      ],
      "depends_on": [],
      "id": "U-1",
      "required": true,
      "status": "completed",
      "title": "仓库拉取与源码能力基线"
    },
    {
      "acceptance_results": [
        {
          "criterion_id": "AC-6",
          "evidence": [
            "用户回复：可以摒弃现在的 fuxiaoyi 代码，只保留可能会用到的逻辑流程，重写为 MCP 服务。",
            "设计明确源码缺失能力、登录判据、加密、幂等及验证边界。"
          ],
          "status": "passed",
          "summary": "用户已选择 Python MCP 重写；两平台独立 HTTP 服务，MCP 负责业务编排。"
        }
      ],
      "artifacts": [
        {
          "path": "Fuxiaoyi_Back/docs/architecture/three-service-integration.md",
          "sha256": "7f5cda8a7d034fd6358c9decc91ccf61723107f60fcc5919650cb8f5545ff2fb",
          "summary": "用户选择后的三服务架构"
        },
        {
          "path": "Fuxiaoyi_Back/docs/architecture/platform-contracts.md",
          "sha256": "ae803d6322b7c718c5d329df31448ea033a16f9df9c16b1082e6cea5fa6937b4",
          "summary": "Exact fixed platform routes, field mapping and result contract"
        }
      ],
      "depends_on": [
        "U-1"
      ],
      "id": "U-2",
      "required": true,
      "status": "completed",
      "title": "整合架构与实施契约"
    },
    {
      "acceptance_results": [
        {
          "criterion_id": "AC-2",
          "evidence": [
            "Parent independently ran 120 XHS tests, Ruff and dependency checks successfully.",
            "Independent reviewer: initial four issues (query credential logs, video goods ID, proxy lifetime, malformed URLs) all ADDRESSED; 28 targeted tests passed.",
            "Implementer verified actual local Node signer with fake Cookie and main/signer process startup. No live platform writes."
          ],
          "status": "passed",
          "summary": "18 routes refactored and independently reviewed; four findings fixed and scoped re-review passed."
        }
      ],
      "artifacts": [
        {
          "path": "MoreCreator_By_xhs/applications/src/xhs/models.py",
          "sha256": "18453b1e2ce3a55305c32af481737f1e037f2941adb6185a74a3b20068464b32",
          "summary": "18 platform request models"
        },
        {
          "path": "MoreCreator_By_xhs/applications/src/xhs/service.py",
          "sha256": "ffbd64bc17e1955e233e04c1fa2fcdad927172c5f3aa4006d2dbd0a8c15184e7",
          "summary": "Framework-independent business service"
        },
        {
          "path": "Fuxiaoyi_Back/work/evidence/xhs-implementation-report.md",
          "sha256": "115901073877ae16552e572f12b70c86528ff0420ae95fe60fbd36aff4953939",
          "summary": "Implementation and 93-test evidence"
        }
      ],
      "depends_on": [
        "U-2"
      ],
      "id": "U-3",
      "required": true,
      "status": "completed",
      "title": "小红书 18 接口 FastAPI 解耦"
    },
    {
      "acceptance_results": [
        {
          "criterion_id": "AC-3",
          "evidence": [
            "Parent final suite 72 passed in 11.64s, no skips; actual official clients initialize/list/call on both transports.",
            "Protocol raw-input, Host/Origin/Bearer, schema, notification/handshake lifecycle and stdout/stderr/DEBUG regressions passed.",
            "Final independent scoped reviewer: P1 ADDRESSED; 7 targeted passed, 43 deselected, no new material findings."
          ],
          "status": "passed",
          "summary": "Official MCP stdio and authenticated HTTP validated; protocol schema and lifecycle secret leaks fixed and independently re-reviewed."
        }
      ],
      "artifacts": [
        {
          "path": "Fuxiaoyi_Back/src/creatorbridge/server.py",
          "sha256": "0bf2598dc4b10646e808a74107189b7627f2a9524bd2da496954afe83accb288",
          "summary": "Official MCP tools and authenticated transports"
        },
        {
          "path": "Fuxiaoyi_Back/tests/test_mcp.py",
          "sha256": "bf8e0ad86efb07813f81ebc16764d63f1fe242b8ad142089ce9871c934615922",
          "summary": "Actual stdio and loopback HTTP official client tests"
        },
        {
          "path": "Fuxiaoyi_Back/work/evidence/mcp-review-fixes.md",
          "sha256": "d40dae0b568d2f5530551f2cf0ab5a643eb740dd962567edcbdd52f87523546e",
          "summary": "Four final findings and 45 regression fixes"
        },
        {
          "path": "Fuxiaoyi_Back/src/creatorbridge/protocol.py",
          "sha256": "f719b8cf6c8b02c136fc517822426422c456c7497b8d3c653ada91cb5d08331d",
          "summary": "Schema, handshake and notification boundary for safe stdio and HTTP"
        }
      ],
      "depends_on": [
        "U-2"
      ],
      "id": "U-4",
      "required": true,
      "status": "completed",
      "title": "新 MCP 协议及传输层"
    },
    {
      "acceptance_results": [
        {
          "criterion_id": "AC-4",
          "evidence": [
            "Independent reviewer marked all three state/idempotency P2 findings ADDRESSED after 48 targeted tests.",
            "72-test final suite includes confirmed-account query recovery across reopened Store, atomic concurrent idempotency, unknown-vs-failed and no automatic publish retry.",
            "No real platform publishing or authentication performed by the new MCP."
          ],
          "status": "passed",
          "summary": "Account/material/MFA/publishing orchestration, encryption, idempotency and uncertain-result recovery validated."
        }
      ],
      "artifacts": [
        {
          "path": "Fuxiaoyi_Back/src/creatorbridge/service.py",
          "sha256": "c9b1a08ca379d7ffa14b2b8e26f61566784572ad0e3979fa3f7e4e9c14aab205",
          "summary": "Application orchestration"
        },
        {
          "path": "Fuxiaoyi_Back/src/creatorbridge/storage.py",
          "sha256": "b242578c50f2fc559e3fe368aa3b1959aac9c24bffaf793e9deb9f9dd43b8225",
          "summary": "Encrypted SQLite and durable task state"
        },
        {
          "path": "Fuxiaoyi_Back/tests/test_service.py",
          "sha256": "f2b7d3720bc10433878acf631f3299c6f986ddc786f3a4fcd85f2a85ea55fe8d",
          "summary": "MFA, idempotency, unknown outcomes and lifecycle regressions"
        },
        {
          "path": "Fuxiaoyi_Back/work/evidence/mcp-review-fixes.md",
          "sha256": "d40dae0b568d2f5530551f2cf0ab5a643eb740dd962567edcbdd52f87523546e",
          "summary": "Four final findings and 45 regression fixes"
        },
        {
          "path": "Fuxiaoyi_Back/src/creatorbridge/login.py",
          "sha256": "c7ffacbbc350bed7fa37eb3f8360470f0e3559e3234602f370d4507a94e90be3",
          "summary": "Encrypted confirmed credentials and recovery before binding"
        },
        {
          "path": "Fuxiaoyi_Back/tests/test_review_regressions.py",
          "sha256": "0ff40904482140a4241431440dfe0bac91da70647e3f23b0b2ae11e3676a247d",
          "summary": "47 regression cases for protocol and durable business state"
        }
      ],
      "depends_on": [
        "U-2"
      ],
      "id": "U-5",
      "required": true,
      "status": "completed",
      "title": "MCP 应用服务与持久化编排"
    },
    {
      "acceptance_results": [
        {
          "criterion_id": "AC-5",
          "evidence": [
            "Actual MCP HTTP -> two actual FastAPI HTTP adapters passed account/topics/image/video mapping; platform business methods substituted.",
            "XHS 120 full tests and MCP 72 full tests passed; lint/compile/dependency/lock checks passed.",
            "Wheel built and inspected: 18 entries, new Python package only, final protocol matches source.",
            "Docker CLI unavailable; container build/deployment and live platform acceptance explicitly excluded from success claims."
          ],
          "status": "passed",
          "summary": "Three isolated service integration, documentation, packaging and independent review complete within declared local scope."
        }
      ],
      "artifacts": [
        {
          "path": "Fuxiaoyi_Back/README.md",
          "sha256": "95aa587031cf05bd66f996e2594a57639de8b3c2a69fb2697fe454827b853034",
          "summary": "Run instructions and actual limits"
        },
        {
          "path": "Fuxiaoyi_Back/compose.yaml",
          "sha256": "b73c566966904d19244b7702b3e90a672757bbbb4a4ed2651d86d1509fe52d47",
          "summary": "Sibling three-service orchestration plus Redis"
        },
        {
          "path": "Fuxiaoyi_Back/tests/test_three_services.py",
          "sha256": "cfac45f6f958424ad09b41cd4649c855082c1075fd785bf403b7c212f2127a50",
          "summary": "Actual MCP to real FastAPI adapters with substituted business"
        },
        {
          "path": "Fuxiaoyi_Back/work/evidence/final-checks.json",
          "sha256": "c36e4bce0191fad99fd972aa15cc9a3c48f43eb4d6cba99c06adad5e7eafb7d6",
          "summary": "Captured Fux final checks and XHS verification observations"
        },
        {
          "path": "Fuxiaoyi_Back/docs/testing.md",
          "sha256": "b9ee49b164d27044a3837d47e17a47dfdba800ed9c20fb2ab1a0c15d7bc07382",
          "summary": "Actual validation results and unverified live/Docker scope"
        },
        {
          "path": "Fuxiaoyi_Back/work/evidence/independent-review.md",
          "sha256": "b55aa979a14fc5ce9e2cb5241572f8a5957db9757a72eb0992489947e58b2505",
          "summary": "Independent reviews, fixes and scoped re-reviews"
        },
        {
          "path": "Fuxiaoyi_Back/work/evidence/package-check.txt",
          "sha256": "7f36c7480473c24c33d44db952858b592901009b3b27bd2003869074ea24582f",
          "summary": "Built wheel contents and final source identity"
        },
        {
          "path": "Fuxiaoyi_Back/work/task-evaluations/multiplatform-mcp.json",
          "sha256": "6802765616b982801b8c924a1c5cf035c392dc366dc9fd34ebb2a52393786f2b",
          "summary": "Local evaluation with unavailable cost metrics"
        }
      ],
      "depends_on": [
        "U-3",
        "U-4",
        "U-5"
      ],
      "id": "U-6",
      "required": true,
      "status": "completed",
      "title": "三服务整合验证与交付"
    },
    {
      "acceptance_results": [
        {
          "criterion_id": "AC-7",
          "evidence": [
            "XHS full suite 128 passed; MCP 74 passed, no skips; lint, compile and dependencies passed.",
            "Official MCP client completed XHS login and 471/124 secondary App QR, recovered account_pending after process restart and queried stable identity.",
            "Independent QR/recovery review passed; identity guest validation P2 fixed and minimum re-review passed."
          ],
          "status": "passed",
          "summary": "Restored QR and official App verification; added stable me_v2 identity contract and strict non-guest validation."
        }
      ],
      "artifacts": [
        {
          "path": "MoreCreator_By_xhs/applications/src/xhs/client/login.py",
          "sha256": "68f8e8064ddd23818cc1cbb192d200b5c318afcab8e9d05b8f71cc2797b3d2ed",
          "summary": "Framework independent real QR and official App verification protocol"
        },
        {
          "path": "MoreCreator_By_xhs/tests/test_qr_login.py",
          "sha256": "d3bdca06de9c6feeb9db93258adf0165106f846cc1d1f7f241d489efa4d4cac7",
          "summary": "Eight new QR, verification and stable identity regressions"
        },
        {
          "path": "Fuxiaoyi_Back/src/creatorbridge/login.py",
          "sha256": "c7ffacbbc350bed7fa37eb3f8360470f0e3559e3234602f370d4507a94e90be3",
          "summary": "Encrypted XHS state orchestration and confirmed credential recovery"
        },
        {
          "path": "Fuxiaoyi_Back/tests/test_xhs_login.py",
          "sha256": "329aa71e81917654957276ae716d86331ef5d63966d262d0b660a46f77b9d08f",
          "summary": "QR/MFA/profile recovery and strict guest identity regressions"
        },
        {
          "path": "Fuxiaoyi_Back/work/evidence/live-mcp-login.json",
          "sha256": "7988fd69ec08b9e65112c5f3ee493c6969177c6495f9b699e157c8b1b71699b4",
          "summary": "Redacted live and offline acceptance evidence"
        }
      ],
      "depends_on": [
        "U-3",
        "U-5"
      ],
      "id": "U-7",
      "required": true,
      "status": "completed",
      "title": "小红书扫码能力溯源与恢复"
    },
    {
      "acceptance_results": [
        {
          "criterion_id": "AC-8",
          "evidence": [
            "Official MCP initialize and list 13 tools succeeded; actual three processes with actual signers and upstream network, no business substitution.",
            "XHS nickname 🍐🦀🐴: QR + official secondary App QR + me_v2 profile + encrypted persistence + restart recovery passed.",
            "Douyin nickname leetionm: QR + explicitly authorized SMS send + verification + profile + encrypted persistence passed.",
            "Both account refreshes after final runtime restart succeeded; no publishing or other content mutations performed."
          ],
          "status": "passed",
          "summary": "Both real platform QR login and account reads passed through the official MCP client; both accounts active and refreshable after restart."
        }
      ],
      "artifacts": [
        {
          "path": "Fuxiaoyi_Back/work/evidence/live-mcp-login.json",
          "sha256": "7988fd69ec08b9e65112c5f3ee493c6969177c6495f9b699e157c8b1b71699b4",
          "summary": "Actual official MCP-to-platform login acceptance"
        },
        {
          "path": "Fuxiaoyi_Back/docs/testing.md",
          "sha256": "b9ee49b164d27044a3837d47e17a47dfdba800ed9c20fb2ab1a0c15d7bc07382",
          "summary": "Real login acceptance and remaining unverified writes"
        }
      ],
      "depends_on": [
        "U-6"
      ],
      "id": "U-8",
      "required": true,
      "status": "completed",
      "title": "从 MCP 入口进行真实登录与只读验收"
    },
    {
      "acceptance_results": [
        {
          "criterion_id": "AC-9",
          "evidence": [
            "Full suites: CreatorBridge 102 + Douyin 99 + XHS 174 = 375 passed, no skips.",
            "Real MCP + HTTP + browser checks passed; existing two real accounts refreshed after all-service restart.",
            "Migration preserved old IDs/fields/ciphertext; tested on copy before live application, backup retained.",
            "Independent auth and SSRF findings fixed and scoped re-review passed."
          ],
          "status": "passed",
          "summary": "已完成并实际验证，详见证据。"
        }
      ],
      "artifacts": [
        {
          "path": "Fuxiaoyi_Back/pyproject.toml",
          "sha256": "187496ff9b73b64ae653b6d658f3daf4644e4523056e734e0548cb64478d99c8",
          "summary": "CreatorBridge 0.2.0 package and CLI"
        },
        {
          "path": "Fuxiaoyi_Back/src/creatorbridge/config.py",
          "sha256": "5350fe744ef469eb247a4e08757b86096e8b995d076c74bb3efb8f07905ee8a0",
          "summary": "Modern and legacy configuration compatibility"
        },
        {
          "path": "Fuxiaoyi_Back/README.md",
          "sha256": "95aa587031cf05bd66f996e2594a57639de8b3c2a69fb2697fe454827b853034",
          "summary": "Bootstrap, management and MCP instructions"
        }
      ],
      "depends_on": [
        "U-6"
      ],
      "id": "U-9",
      "required": true,
      "status": "completed",
      "title": "CreatorBridge 命名与兼容配置"
    },
    {
      "acceptance_results": [
        {
          "criterion_id": "AC-10",
          "evidence": [
            "Full suites: CreatorBridge 102 + Douyin 99 + XHS 174 = 375 passed, no skips.",
            "Real MCP + HTTP + browser checks passed; existing two real accounts refreshed after all-service restart.",
            "Migration preserved old IDs/fields/ciphertext; tested on copy before live application, backup retained.",
            "Independent auth and SSRF findings fixed and scoped re-review passed."
          ],
          "status": "passed",
          "summary": "all reported findings resolved and re-reviewed"
        }
      ],
      "artifacts": [
        {
          "path": "Fuxiaoyi_Back/src/creatorbridge/identity.py",
          "sha256": "79e55375fa9060fde2b1da730957be883e716f8ed66a73056d234d925ccbc376",
          "summary": "Identity and personal credential lifecycle"
        },
        {
          "path": "Fuxiaoyi_Back/src/creatorbridge/storage.py",
          "sha256": "b242578c50f2fc559e3fe368aa3b1959aac9c24bffaf793e9deb9f9dd43b8225",
          "summary": "Owner-scoped transactional repository"
        },
        {
          "path": "Fuxiaoyi_Back/tests/test_multiuser_mcp.py",
          "sha256": "ef035ce9e1609f8bb03a95ffb81a7764b00a2b497991d72a62f8d781a38f636c",
          "summary": "Two official clients and ownership checks"
        },
        {
          "path": "Fuxiaoyi_Back/work/evidence/creatorbridge-review.md",
          "sha256": "f2a744d9039fcea1dddf89dca976af6b901906214084e7946ac717a7cbd9c872",
          "summary": "Independent findings and closure"
        },
        {
          "path": "Fuxiaoyi_Back/work/evidence/creatorbridge-migration.json",
          "sha256": "3d14e9de9eaf5b02c5c9473cd7e91e8ed0fb85bd2d7a231b3e73b0841a6477f5",
          "summary": "Real data copy migration and retained backup"
        }
      ],
      "depends_on": [
        "U-6"
      ],
      "id": "U-10",
      "required": true,
      "status": "completed",
      "title": "同实例用户隔离"
    },
    {
      "acceptance_results": [
        {
          "criterion_id": "AC-11",
          "evidence": [
            "Full suites: CreatorBridge 102 + Douyin 99 + XHS 174 = 375 passed, no skips.",
            "Real MCP + HTTP + browser checks passed; existing two real accounts refreshed after all-service restart.",
            "Migration preserved old IDs/fields/ciphertext; tested on copy before live application, backup retained.",
            "Independent auth and SSRF findings fixed and scoped re-review passed."
          ],
          "status": "passed",
          "summary": "已完成并实际验证，详见证据。"
        }
      ],
      "artifacts": [
        {
          "path": "Fuxiaoyi_Back/src/creatorbridge/web.py",
          "sha256": "703cc1f655488e8fc8cfc1e455173cbfb5d47eec0512d0c7a98089e0a43d2d23",
          "summary": "Management adapter shares application services"
        },
        {
          "path": "Fuxiaoyi_Back/src/creatorbridge/static/app.js",
          "sha256": "21341ef3f76219dac014f43e03b528fc5781bb15a18b4d7ff3ab96d7f1d5c733",
          "summary": "Functional management UI"
        },
        {
          "path": "Fuxiaoyi_Back/work/evidence/creatorbridge-dashboard.png",
          "sha256": "3265b6b970729bd7aa96c15f4328e8667601e319d40cf1e7af1799bfa4c17a54",
          "summary": "Actual final administrator browser screenshot"
        },
        {
          "path": "Fuxiaoyi_Back/work/evidence/creatorbridge-user.png",
          "sha256": "def778bf4bf05be834f096766f92f52a9d092f330f5f97b73be79f1b9eea091d",
          "summary": "Ordinary user independent space screenshot"
        },
        {
          "path": "Fuxiaoyi_Back/work/evidence/creatorbridge-live.json",
          "sha256": "5e632d24292ac4d1bc0e940a0743190d9f039ba3a091e8d742ec843c5f4e1cdf",
          "summary": "Real account refresh, web isolation and restart"
        },
        {
          "path": "Fuxiaoyi_Back/work/evidence/creatorbridge-checks.json",
          "sha256": "1f21ef4b0cbe73aa231a79075bbc18cf0b08b9027b08ff5e13b5af34109287fb",
          "summary": "375 passing tests and installed wheel validation"
        }
      ],
      "depends_on": [
        "U-10"
      ],
      "id": "U-11",
      "required": true,
      "status": "completed",
      "title": "管理网页与共享权限验收"
    },
    {
      "acceptance_results": [
        {
          "criterion_id": "AC-12",
          "evidence": [
            "先写回归：旧代码10失败/61通过；修复后针对集71通过。",
            "完整pytest 124通过；Ruff/format/diff check通过；独立评审无阻塞，102项相关测试及临时数据库重开隔离核验通过。",
            "仅重启CreatorBridge；真实网页API与官方MCP SDK查询同一历史任务一致，原job仍仅1条，无任何新增真实发布。",
            "用户确认原笔记已删除；原始发布响应未保存，无法还原笔记ID。本次未进行真实发布回归，平台响应由测试替身提供。"
          ],
          "status": "passed",
          "summary": "发布操作兼容 result/code 且不忽略任何显式失败；MCP、管理 HTTP API 和工作队列完整回归通过。用户已删除历史笔记，保留原任务unknown，不伪造成功或补发。"
        }
      ],
      "artifacts": [
        {
          "path": "Fuxiaoyi_Back/src/creatorbridge/platforms.py",
          "sha256": "2340c8afa09f6307a3788d70d44cb89b635b6ed9a04b5305dbff8156598709f8",
          "summary": "小红书发布 result 状态兼容、回归及本地只读核验"
        },
        {
          "path": "Fuxiaoyi_Back/tests/conftest.py",
          "sha256": "70f1b8bcf4fc3d68468e7019314af26fdef0987e2200dab1dac52b069c100bdf",
          "summary": "小红书发布 result 状态兼容、回归及本地只读核验"
        },
        {
          "path": "Fuxiaoyi_Back/tests/test_platforms.py",
          "sha256": "2c670b88749f8c50d10a8f775d844e0b807edcb56dcf4a68add851dc619a6354",
          "summary": "小红书发布 result 状态兼容、回归及本地只读核验"
        },
        {
          "path": "Fuxiaoyi_Back/tests/test_review_regressions.py",
          "sha256": "0ff40904482140a4241431440dfe0bac91da70647e3f23b0b2ae11e3676a247d",
          "summary": "小红书发布 result 状态兼容、回归及本地只读核验"
        },
        {
          "path": "Fuxiaoyi_Back/tests/test_mcp.py",
          "sha256": "bf8e0ad86efb07813f81ebc16764d63f1fe242b8ad142089ce9871c934615922",
          "summary": "小红书发布 result 状态兼容、回归及本地只读核验"
        },
        {
          "path": "Fuxiaoyi_Back/tests/test_web.py",
          "sha256": "3cae85acb04b99f084a4ea5f13c4891701fb0d835619144c5b30474b2c66dedf",
          "summary": "小红书发布 result 状态兼容、回归及本地只读核验"
        },
        {
          "path": "Fuxiaoyi_Back/work/evidence/xhs-publish-result-fix.json",
          "sha256": "2a88f4db4283416562a70b0f2a6fe46d741652cd2509ad946920a350408bb935",
          "summary": "小红书发布 result 状态兼容、回归及本地只读核验"
        }
      ],
      "depends_on": [],
      "id": "U-12",
      "required": true,
      "status": "completed",
      "title": "小红书发布结果识别与历史任务核对"
    },
    {
      "acceptance_results": [
        {
          "criterion_id": "AC-13",
          "evidence": [
            "CreatorBridge 124、抖音99、小红书173项通过，无skip。删除1项重复源码文本断言，保留实际运行验证。",
            "三仓库Ruff及依赖兼容通过；CreatorBridge/小红书完整format通过；抖音保留历史CRLF并通过相应diff检查。",
            "wheel/sdist构建，19个运行源码/资源逐字节匹配；隔离wheel的网页、JS/CSS、登录、匿名拒绝通过。包内无旧Java或私密运行数据。",
            "独立评审无阻塞：临时Docker复制范围内小红书23/抖音19条路由及签名资源完整；未运行真实Docker构建。",
            "本机三个服务重启，官方MCP SDK刷新抖音、小红书账号成功；users=2/accounts=2/materials=2/tasks=1/jobs=1不变；没有真实发布。"
          ],
          "status": "passed",
          "summary": "移除215个冗余跟踪文件（含184个Java）、无调用代码和重复旧文档，明确管理页位置；三个服务完整回归396项、打包、重启后真实只读账号刷新及数据数量核对通过。"
        }
      ],
      "artifacts": [
        {
          "path": "Fuxiaoyi_Back/README.md",
          "sha256": "95aa587031cf05bd66f996e2594a57639de8b3c2a69fb2697fe454827b853034",
          "summary": "当前运行源码、清理说明及回归证据"
        },
        {
          "path": "Fuxiaoyi_Back/.gitignore",
          "sha256": "61a9bbeb057d45928ad689a5ee618a9a5a8d8871ea436ddf888b7e913f63161e",
          "summary": "当前运行源码、清理说明及回归证据"
        },
        {
          "path": "Fuxiaoyi_Back/docs/architecture/three-service-integration.md",
          "sha256": "7f5cda8a7d034fd6358c9decc91ccf61723107f60fcc5919650cb8f5545ff2fb",
          "summary": "当前运行源码、清理说明及回归证据"
        },
        {
          "path": "Fuxiaoyi_Back/docs/architecture/platform-contracts.md",
          "sha256": "ae803d6322b7c718c5d329df31448ea033a16f9df9c16b1082e6cea5fa6937b4",
          "summary": "当前运行源码、清理说明及回归证据"
        },
        {
          "path": "Fuxiaoyi_Back/docs/testing.md",
          "sha256": "b9ee49b164d27044a3837d47e17a47dfdba800ed9c20fb2ab1a0c15d7bc07382",
          "summary": "当前运行源码、清理说明及回归证据"
        },
        {
          "path": "Fuxiaoyi_Back/work/evidence/cleanup-baseline.json",
          "sha256": "3f3c896f81401d812f016ef42a491e5ec42650f7b567c9170a54db308e87727c",
          "summary": "当前运行源码、清理说明及回归证据"
        },
        {
          "path": "Fuxiaoyi_Back/work/evidence/cleanup-checks.json",
          "sha256": "36bd4f989e66e1897f3c60ba228b69806708aeb70ed9768fa866d7aba549aa9e",
          "summary": "当前运行源码、清理说明及回归证据"
        },
        {
          "path": "Fuxiaoyi_Back/work/evidence/cleanup-package-checks.json",
          "sha256": "63881abf923a748381e8af8cb2800d8f58a67feda6a8f73455a9e44347d8d849",
          "summary": "当前运行源码、清理说明及回归证据"
        },
        {
          "path": "Fuxiaoyi_Back/work/evidence/cleanup-live-checks.json",
          "sha256": "b596834e0bba1df3619bc3b2edaf978481d08581740cf8667c3f795582caf465",
          "summary": "当前运行源码、清理说明及回归证据"
        },
        {
          "path": "MoreCreator_By_xhs/Dockerfile",
          "sha256": "ce5ed8f2536610b7e0bc3a10025a915e10d09d2bba72370c0b75803a701e068c",
          "summary": "当前运行源码、清理说明及回归证据"
        },
        {
          "path": "MoreCreator_By_xhs/.dockerignore",
          "sha256": "996dc390d715507107cf11577a03be0fe5f1431ec12caa567917d82ec67daae1",
          "summary": "当前运行源码、清理说明及回归证据"
        },
        {
          "path": "MoreCreator_By_xhs/README.md",
          "sha256": "522f68dce2c88d6e25d5a59f7200bedba7381f4ee6c3b0546b2fe2ffc9b0cf70",
          "summary": "当前运行源码、清理说明及回归证据"
        },
        {
          "path": "MoreCreator_By_xhs/applications/src/xhs/client/sign.py",
          "sha256": "401b867c34ee34d178d60acc841ff8a8884dca500343b7deabec223f2d2a5e24",
          "summary": "当前运行源码、清理说明及回归证据"
        },
        {
          "path": "MoreCreator_By_xhs/tests/test_contract.py",
          "sha256": "e1af089ed832954cefad8802a88de689a78b86899a9ba4e087be1607431bceb2",
          "summary": "当前运行源码、清理说明及回归证据"
        },
        {
          "path": "MoreCreator_by_douyin_v260418/Dockerfile",
          "sha256": "6377bab9dbb3c7d12ab5bef51445a0a9193984506ec0b809b9bd1b2844e3a843",
          "summary": "当前运行源码、清理说明及回归证据"
        },
        {
          "path": "MoreCreator_by_douyin_v260418/README.md",
          "sha256": "737ea0f28a3e156fe2ead1310e263b0483a758e1410f6175f8fcc8b22db88ba2",
          "summary": "当前运行源码、清理说明及回归证据"
        },
        {
          "path": "MoreCreator_by_douyin_v260418/applications/src/douyin/core/common.py",
          "sha256": "5fa4547f2c1a15dcba61da1d9c7f3572c518ae650f3979626f1325c89cc7ffdb",
          "summary": "当前运行源码、清理说明及回归证据"
        },
        {
          "path": "MoreCreator_by_douyin_v260418/applications/src/douyin/core/bd.py",
          "sha256": "fd21e3a8b4198f63394ec4dda85bc9466f6da18ed4477855c124bc68343e3630",
          "summary": "当前运行源码、清理说明及回归证据"
        },
        {
          "path": "MoreCreator_by_douyin_v260418/libs/redis_client.py",
          "sha256": "2106a813a4e24bc51cbb2ad1391d48b6cb4d2b56f4522fa67d02f1fb40fdbf86",
          "summary": "当前运行源码、清理说明及回归证据"
        }
      ],
      "depends_on": [],
      "id": "U-13",
      "required": true,
      "status": "completed",
      "title": "删除旧Java及全项目冗余代码"
    }
  ],
  "updated_at": "2026-10-28T08:54:40.167206+00:00"
}
```
