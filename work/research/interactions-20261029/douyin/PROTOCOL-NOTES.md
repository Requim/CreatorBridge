# Creator interactions protocol evidence — 2026-10-29

This note records public first-party JavaScript evidence. Source files and the URL manifest are in this directory. Offsets are zero-based character positions in the saved UTF-8 text, not line numbers. No personal content or account credentials are included here.

## Sources

Creator pages:

- `https://creator.douyin.com/goofy/douyin_creator_pc/mono/douyin_creator_data/`
- `https://creator.douyin.com/goofy/douyin_creator_pc/mono/interactive/main/index.html`

The principal assets use the CDN prefix:

`https://lf-fe-creator.douyinstatic.com/obj/douyn-creator-scm-cdn/douyin-creator-mono-pc-data/static/js/async/`

Important saved assets:

- `data-pages-following-comment.d664f58d.js`
- `data-pages-chat.9f4b7c46.js`
- `data-7940.c0596be5.js`
- `data-douyin-im-pc-sdk.e599e1c7.js`

See `assets.json` for complete requested URLs. `protobuf-schema.json` and `protobuf-schema.txt` contain the extracted SDK schema (233 messages); production intentionally implements only the relevant subset.

## Comments

The following-comment bundle at offsets 49891/50063 uses `/aweme/v1/creator/item/list/`, response `item_info_list`, `has_more`, `cursor`, `total_count`. Rows at offset 32896 consume `item_id`, `anchor_user_id`, `cover_image_url`, `title`, `create_time`, `comment_count`.

The same bundle at offset 47940 defines:

- `/aweme/v1/creator/comment/list/`: `cursor,count,item_id,sort`.
- `/aweme/v1/creator/comment/reply/list/`: `cursor,count,comment_id,sort` (no upstream item_id).
- `/aweme/v1/creator/comment/reply/`: POST `{comment_Id,item_id,text}`. The capital `I` in `comment_Id` is intentional.

List response rows are directly in `comment_info_list` (no `comment_info` wrapper). Rows consume `comment_id`, `text`, `user_info.avatar_url/screen_name`, `create_time`, `is_author`, `followed`, `following`, `level`, `status`, `image_list`, `reply_to_user_info.screen_name`, `reply_list`, `reply_count`. Children use the same row shape. Pagination is `cursor/has_more`; `sort` is `HOT` or `TIME`. Child rendering near offset 5800 confirms this structure. Existing comment reply success includes `status_code,status_msg,comment_info`.

## Session-authenticated IM

The chat bundle at offset 18809 initializes appId 2906, fpId 9, service 5, inboxType 1, authType 1, apiUrl `https://imapi.douyin.com`, token empty, withCredentials true, biz `douyin_creator`. The creator plugin near 18400 overrides device ID to `0`, platform to `douyin_creator`, and request headers to `aid_new=2906/app_name=douyin_creator`. **Auth type 1 means SESSION_AUTH**, not certificate auth. The `creator/im/user_token` endpoint is used to obtain user_id while token remains empty (41132/21000).

In the 7940 bundle:

- Request schema: 1084435. Response schema: 1118607.
- SDK version/build: near 1239329, `1.3.0` and `f1e96de:master`.
- Path mapping: 1259279. Protobuf HTTP transport: near 1419600.
- HTTP adapter module 5669 near 30273 uses cookies and application/x-protobuf.
- Online conversation list method: near 1498338.

Operations:

| Command | Fixed path on imapi.douyin.com | RequestBody field |
| --- | --- | --- |
| 2006 | `/v1/conversation/list` | `get_conversation_list_body` |
| 301 | `/v1/message/get_by_conversation` | `messages_in_conversation_body` |
| 610 | `/v2/conversation/get_info_list` | `get_conversation_info_list_v2_body` |
| 100 | `/v1/message/send` | `send_message_body` |

The production schema is `applications/src/douyin/core/im_schema.py` in the Douyin repo. Int64 values remain decimal strings at its JSON boundary. Unknown fields are skipped; this is a bounded operation subset rather than the full SDK.

Conversation list response: `body.get_conversation_list_body.{list,has_more,next_cursor}`. List row `ConversationInfoV2` contains conversation_id, conversation_short_id, conversation_type, ticket, participant and core/settings information.

History response: `body.messages_in_conversation_body.{messages,has_more,next_cursor}`. MessageBody contains conversation_id, conversation_type, server_message_id, index_in_conversation, conversation_short_id, message_type, sender, content, ext, create_time, version, status, order_in_conversation, sec_sender, index_in_conversation_v2. Text type is 7; content is JSON `{text,aweType:774}` (chat bundle 63608).

Send response: `body.send_message_body.{server_message_id,extra_info,status,client_message_id,check_code,check_message}`. HTTP 200 alone is insufficient to establish delivery. Callers must check envelope/native status and the returned message identifier; timeout is ambiguous and must not cause blind retries. Client UUID is supplied by the caller and kept stable for one action.

Reading history and marking a conversation read are separate SDK operations. This implementation requests only command 301, does not initialize the SDK/WebSocket, and does not issue read or acknowledgment operations. Only existing single chats are supported; stranger-box and group commands are outside scope.

## Identity security token

The chat bundle at 19842 wraps sendMessageWithAuth with IdentitySecurityToken scene `im_send_msg` and sends three protobuf header map entries:

```
identity_security_token = JSON.stringify({token: native_identity_token})
identity_security_device_id = real_device_id
identity_security_aid = "2906"
```

In the 7940 bundle, module 80164 near 1845000 defines GET `/passport/safe/get_identity_security_token/` and params `scene=im_send_msg,auto_retry_req=0,skip_verify=false,identity_token_force_get_tag=0`. The request constructor adds aid 2906 and id_token_version 2.1.5. Module 4715 at 20670 adds passport_jssdk_version 5.1.4, passport_jssdk_type lite, is_from_ttaccountsdk 1, language zh, account_app_language, and passport CSRF header. A success envelope is `message="success",data={identity_security_token,device_id}`. The wrapper emits token JSON and real_device_id.

`x-tt-verify-passport-decision` signals interactive secondary verification; `x-tt-identity-zt-err` signals a zero-trust timeout. Production returns an explicit safe 409 on these conditions and does not execute verification or retry a send.

SecureSDK module 75279 starts near 1710703. IdentitySecurityToken config is `scene=web_protect,certType=cookie,signVersion=2,consumerPathList=[identity endpoint]`. Request processing at 1804700 signs using cookie-bound private key/ticket/ts_sign. Signature content at 1808134 is exactly `ticket=<ticket>&path=/passport/safe/get_identity_security_token/&timestamp=<unix seconds>` and req_content `ticket,path,timestamp`. Crypto at 1761600 is **SHA256withECDSA**, producing DER signature subsequently base64 encoded (hex-to-base64 helper 1716562). The existing publishing `core/bd.py` HMAC/ECDH routine is a different path and cannot be reused for this token.

CSR subject is `/C=CN/CN=bd_ticket_guard`, P-256 public key, SHA256withECDSA, subjectAltName DNS creator.douyin.com. CSR PEM text is base64 encoded (helpers 1716407; getCSR 1761873; b64Csr construction near 1795293). Requests use `bd-ticket-guard-version:2`, `bd-ticket-guard-iteration-version:1`, client-csr and client-data headers (1806491).

The added `/api/douyin/im_security` route accepts current cookie and the saved login `security_sdk` tuple `ec_privateKey,ticket,ts_sign`; these values must belong to the same account/session. Its output contains only the two needed identity fields. The login tuple's ticket and a conversation's ticket have distinct uses. Credentials are server-side account state and should never become model tool parameters or outputs.

## Verification and remaining boundaries

Local tests independently inspect protobuf bytes, check >53-bit IDs, verify ECDSA signatures using the public key, validate CSR SAN and signature, ensure reads never submit read receipts, preserve UUID, resolve command 610 ticket correctly, and ensure no send after missing/mismatched ticket or missing identity context. Upstream transport is mocked for these tests.

Authenticated read-only verification on 2026-10-29 used the existing active account through the local HTTP service. Command 2006 returned HTTP 200, native status_code 0, error_desc OK, inbox_type 1, body.get_conversation_list_body with has_more false and next_cursor; the repeated list field was omitted (zero rows). The MCP normalizer accepted it as an empty page. Therefore history could not be tested against a real existing conversation. IdentitySecurityToken returned HTTP 200 with both identity token and real device ID present, confirming the saved login tuple and ECDSA/CSR chain are accepted for this session.

Private raw responses and the safe metadata summary are in MCP repo `.local/live-e2e/douyin-interaction-readonly-{raw,summary}.json`. The raw response includes a live identity token and must not be published. Only safe status/field/count evidence was reported. No real message or comment has been sent, and no read-marking request was made. Token acquisition does not establish live message delivery support. Creator comment list/replies and nonempty IM history remain outside this particular live check.
