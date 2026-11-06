# 评论与私信交互

首期范围为管理页面逐条回复和 MCP 按需调用。账号来自当前用户已经绑定的抖音或小红书账号；文本发送面向指定评论及已有单聊会话。应用不自动生成或调度回复。

平台协议由两个独立 FastAPI 服务负责。CreatorBridge 负责用户身份、账号凭据、分页结果归一化、回复记录和工具发现。管理页与 MCP 调用同一 `InteractionService`，只传 `account_id`，不向 Agent 返回平台 Cookie、签名或 IM 令牌。

## 调用契约

- `list_content(account_id, cursor="", count=20)`：发现自己的作品／笔记。
- `list_comments(account_id, content_id, cursor="", count=20)`：读取作品评论。
- `list_comment_replies(account_id, content_id, comment_id, cursor="", count=20)`：读取指定评论的楼中楼。
- `reply_comment(request)`：`account_id, content_id, comment_id, text, idempotency_key`。
- `list_conversations(account_id, cursor="", count=20)`：读取已有单聊会话并保存发送所需的会话上下文。
- `list_messages(account_id, conversation_id, cursor="", count=20)`：读取指定会话的历史消息。
- `reply_message(request)`：`account_id, conversation_id, text, idempotency_key`。仅使用当前账号读取到的已有单聊上下文。
- `get_reply(reply_id)`：查询当前用户的回复记录及外部结果。

分页返回 `{account_id, platform, items, next_cursor, has_more}`。作品、评论、会话和消息 ID 均使用字符串，避免 JavaScript 大整数精度损失。评论保留作品 ID、父评论 ID、作者、正文、时间和回复数量；消息保留发送者、正文、时间和类型。游标保留平台语义，不通过页内条数猜测下一页。

列表只映射已确认的结构。平台明确失败、缺少成功状态或列表结构损坏时返回错误，不转换为空列表。平台正文属于外部数据，页面用 `textContent` 显示；MCP 的工具说明提醒 Agent 将评论和私信视为待处理内容。

## 回复结果与恢复

本地回复记录使用当前用户范围内的幂等键，并绑定账号、类型、接收目标和原始正文摘要。相同键与相同参数返回已有记录；更换参数返回冲突。同一键并发只允许一次取得发送资格。

发送前持久化 `sending`。平台明确接受后为 `succeeded`，明确业务拒绝为 `failed`。超时、断线、缺失成功状态、取消、进程中断均为 `unknown`。重启仅将遗留 `sending` 标记为 `unknown`，不重新发送。管理页在结果未知时保留查询入口与原幂等键。

小红书私信即时回执不确定时，共用应用服务会刷新最多 100 个最近会话的 `max_store_id`，读取目标最新最多 100 条历史，再匹配本次持久化回复派生的客户端 UUID、发送者、接收者、文本类型、正文和发送时间下界。只有唯一匹配才通过条件更新将 `unknown` 补确认为 `succeeded`，返回平台消息 ID 及 `confirmed_by=message_history`。`get_reply` 同样可补确认已有未知记录；不会重新发送或标记已读。目标不在本次会话页、消息超过历史窗口、查询失败或证据不一致时保留 `unknown`。确认表示平台历史中已存在消息，不表示对方已读。

回复正文和原生会话上下文使用既有加密器保存；成功结果只保留必要的公开标识。持久化接口检查当前有效用户和账号归属，管理页沿用会话认证及 CSRF，MCP 沿用个人 API Key 和调用时重新认证。

## 实施与验收映射

唯一执行状态为 `work/task-progress/multiplatform-mcp.md` 的 U-14 至 U-17；本文描述接口，不另存任务状态。

1. 协议证据：从官方网页脚本提取 URL、请求方法、签名、参数及响应解析；研究文件保存在 `work/research/interactions-20261029`。私信协议未确认的部分继续调查，不注册猜测接口。
2. 平台测试先行：各平台 `tests/test_interactions.py` 覆盖分页 URL、参数校验和发送载荷；在对应 `models.py/service.py/views.py` 及必要协议模块实现。
3. CreatorBridge 测试先行：`tests/test_interactions.py` 覆盖账号归属、跨用户访问、分页、上游业务错误、幂等键冲突、并发、取消和重启未知结果；`interactions.py` 实现共用服务，`interaction_storage.py` 管持久化，`interaction_models.py` 管输入，`interaction_platforms.py` 管平台归一化。
4. MCP／网页边界测试：实际 MCP 客户端验证工具列举和调用；HTTP 测试验证 CSRF 和归属；管理页新增互动入口、作品及评论选择、会话及消息选择、逐条回复和结果查询。
5. 三服务回归与真实联调：隔离测试不发送真实内容。只读联调与具体目标／正文已授权的真实发送分别记录；本地签名运行和替身测试不能作为真实平台通过证据。

每个实施单元按“新增行为测试失败 → 最小实现 → 测试通过 → 复核边界”推进。使用既有 `codex/` 分支和同级服务目录；不移动运行数据，不自动提交或推送。

## 当前实现和验证边界（2026-10-29）

已注册 8 个互动工具，MCP 总计 21 个工具。平台新增路由：抖音 `comment_replies/conversations/messages/reply_message/im_security`；小红书 `comment_list/comment_replies/conversations/messages/reply_message`。原有评论回复接口继续复用。

抖音 IM 采用创作者 SDK 的 session-auth protobuf；int64 保留为字符串，protobuf 省略的分页布尔值按协议默认 false。私信发送前由 MCP 内部取出扫码登录保存的 `security_sdk`，调用独立 ECDSA／CSR 身份令牌接口；这一步失败时尚未发送私信。仅 Cookie 绑定而没有完整安全凭据的抖音账号需要重新扫码登录。发送最多 500 个 UTF-16 字符。

小红书私信使用官方 protobuf／RSA 加密格式。平台层检查 ACK、可用的客户端 ID 和消息 ID；无回执且无原生消息 ID 时返回未知错误。历史正文按 `contentType/content_type` 提取文本，其他消息类型保留类型占位；未暴露 ACK 或原生票据。发送最多 1000 个 UTF-16 字符。作品和会话的 `has_more=null` 表示平台未确认分页终点；页面显示“尝试下一页”。

2026-11-06 补充：小红书会话查询固定使用 `complete=true`。真实对照确认 `false` 返回的行缺少 `info`，`true` 才返回 `info.nickname`；独立 Agent 服务没有网页已有的资料缓存，因此必须请求完整资料。`chat_user_id` 仍用于会话路由，与资料 `user_id` 保持区分。发送诊断日志区分“未取得响应”和“回执未确认”，仅输出固定原因，不记录 Cookie、正文或原生 ACK。已在真实 MCP／HTTP／浏览器验证 3 个昵称及原 TEST 的历史补确认，新增发送 0 次；详见当天验证报告。以下为 10 月 29 日历史基线。

真实只读结果：抖音作品 4 条、选中作品评论 0 条、会话 0 条，安全令牌和设备 ID 获取成功；无会话，因此历史读取没有真实样本。小红书初次平台查询得到会话 3 条、历史消息 14 条，包含 10 条文字；数据归一化通过。随后评论接口对本账号全部 3 篇笔记返回 HTTP 461，响应头要求验证类型 124；即使响应正文业务码为 0，也不视为查询成功。后续从 MCP 调用的小红书查询仍出现平台拒绝，不能宣称当前账号完整在线可用。完成官方安全验证后需重验受影响查询。

真实 MCP 验证使用官方客户端和临时个人密钥，完成工具发现、抖音只读调用及错误传播；测试密钥已撤销。管理页与 MCP 的真实发送均只在隔离 HTTP 替身环境中验证；未向真实评论或私信目标发送消息，也未标记已读。真实发送验收需要用户提供明确目标与正文。

源码协议证据见 `work/research/interactions-20261029/douyin/PROTOCOL-NOTES.md` 和 `xhs/protocol.md`；去敏检查摘要见 `work/evidence/interactions-validation.md`。包含原始个人内容和安全令牌的证据仅保存在被 Git 忽略的 `.local/live-e2e`，不写入公开报告。
