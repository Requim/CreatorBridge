# MCP 与平台服务合同

CreatorBridge 不导入平台仓库。以下是新 MCP 实际使用的固定 HTTP 路径，平台自身保留的其他接口不自动成为 MCP 工具。

| 业务 | 抖音 :8009 | 小红书 :8010 |
| --- | --- | --- |
| 查询账号 | `/api/douyin/get_creator_info` | `/api/xhs/me_v2` |
| 话题 | `/api/douyin/search_hashtag` | `/api/xhs/get_suggest_topic` |
| 图文 | `/api/douyin/create_note` | `/api/xhs/create_images_note` |
| 视频 | `/api/douyin/create_vod` | `/api/xhs/create_note` |
| 二维码 | `/api/douyin/get_qrcode`、`check_qrcode` | `/api/xhs/login_qr_code`、`check_login` |
| App 二次扫码 | 不适用 | `/api/xhs/captcha_init`、`query_captcha`，当前支持 verifyType 124 |
| 短信验证 | `/api/douyin/send_verify_code`、`verify_code` | 不支持 |

全部使用 POST JSON。平台服务密码由服务端配置，在请求的 `pwd` 字段传递；需要更换字段名时，MCP 的 `CREATORBRIDGE_PLATFORM_PASSWORD_FIELD`（兼容旧 `FUX_PLATFORM_PASSWORD_FIELD`）与两平台 `PWD_NAME` 必须一致。Cookie 只由 MCP 解密后传给对应平台，不出现在正常工具输出。

两平台的外层响应为 `code/msg/data`。外层 HTTP 200 和 `code=200` 仅说明适配器执行完成，仍需检查 `data` 中的平台业务状态。抖音检查 `status_code=0`；小红书查询检查 `code=0`，发布接口使用 `result=0`，并兼容仅返回 `code` 的发布响应。若发布同时返回 `result` 和 `code`，两者都必须成功；`success` 不能为 false。明确的非零业务拒绝是失败，缺失或畸形状态的发布响应是 unknown；不能用响应结构异常断言未发布。

| MCP 参数 | 抖音请求 | 小红书请求 |
| --- | --- | --- |
| `title` | `title` | `title`，最多 20 字符 |
| `description` | `description` | `desc` |
| 图片素材 | `images: [URL, ...]` | `images: [URL, ...]`，最多 18 张 |
| 视频素材 | `video: URL` | `video: URL`，适配器转换为一个元素的列表 |
| 图片封面 | `upload_poster: URL`，必需 | `cover: URL`，可选 |

MCP 传的是素材库中登记的 HTTP(S) URL。平台服务下载、临时存储、签名、分片上传及发布；MCP 不接管平台上传协议。正文空格在传输中保留，平台签名器对实际发送的正文签名。

账号必须有业务成功状态及有效 ID/昵称才保存。抖音从 `user` 读取身份；小红书使用新增的 `me_v2` 查询稳定的 `user_id` 和 `nickname`，且必须明确 `guest=false`。真实验证发现原 `creator_info` 只返回 `name/red_num` 等创作者展示数据，故保留原接口兼容并单独补充身份路由，不把可变的展示号当账号主键。遇到未知结构返回错误，不能用 Cookie 的存在代替账号验证。

两平台确认扫码后，MCP 保存加密的待校验凭证，再查询账号；查询暂时失败时保留状态以便恢复。抖音短信验证只改变安全验证状态，仍须确认扫码和账号身份才能完成绑定。小红书 471/124 风控先创建官方二次验证二维码，由用户在 App 完成；`query_captcha` 状态 4 才续登原二维码。二次验证二维码约一分钟有效。

当前服务不包含旧 Java Controller/API，不连接旧基础设施。现有平台能力与服务职责见 [整合架构](three-service-integration.md)。
