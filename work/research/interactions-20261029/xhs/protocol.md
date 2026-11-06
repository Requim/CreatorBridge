# Xiaohongshu official web interaction evidence, 2026-10-29

This investigation downloaded public official static JavaScript and public `/explore` HTML without account cookies. No send, history, acknowledgment, read, login or account API was called. Production code was subsequently implemented only in the assigned `MoreCreator_By_xhs` repository, with mocked HTTP/signer resources. Current live acceptance remains unverified.

## Primary source files

All JavaScript comes from `https://fe-static.xhscdn.com/formula-static/xhs-pc-web/public/resource/js/`:

- `index.a9f61821.js` (parent directory: `xhs-web-index.js`).
- `vendor-dynamic.6e584070.js`, `vendor.45ae203e.js`.
- `bundler-runtime.4f15004d.js` and `async/IM.16f88554.js`.
- IM dependencies `async/2082.f16543f6.js`, `async/863.57d88d55.js`, `async/4887.20411905.js`.

`public-explore.html` identifies the current main/runtime/vendor asset URLs. Runtime chunk ID 4825 resolves to `IM.16f88554.js`; the main route imports IDs 2082, 863, 4887, 4825. `source-manifest.json` records hashes; `evidence.json` records exact 0-based character offsets and source excerpts. Extracted `web-module-N.js` files are conveniences; their minified-source offsets are in the manifest/index.

## HTTP/authentication/serialization

Main at offset 1099170 `useIMProvider.createHttpSender` dispatches IM through the same `P.dJ` HTTP facade as SNS, with `extractData:false`; it chooses GET/PUT/POST by SDK method. SDK module 65289 `reqUrl` chooses edith in PROD; live web initializes `env:'proxy'`, returning relative paths and using main global base URL `//edith.xiaohongshu.com` (main ~1031454). Global defaults have `transform:true`, `withCredentials:true` (~1034490). No per-endpoint IM bearer/app token is added by these wrappers.

Module 85456 (vendor-dynamic offset190837) runs request conversion and response conversion; module36757 converts object keys snake_case outbound and camelCase inbound recursively. Module562 repeats the SDK conversions. Therefore HTTP JSON and queries use snake_case, while SDK/UI code often shows camelCase. Main still uses the global web anti-bot/signing machinery. This research did not independently validate current X-S/X-T/X-S-Common acceptance. Assigned `XHSBase.http_client` signs exact URI including URL-encoded query, compact UTF-8 JSON body and Cookie, then sends exactly that body, with existing origin/referer/header set.

## Comments

Root list GET `/api/sns/web/v2/comment/page` wrapper: vendor-dynamic module25717, file offset8381. Actual main module22905 `requestComments` (~1619390) sends:

```
note_id: note ID string
cursor: previous data.cursor, or empty for first page
top_comment_id: optional store target (implementation uses empty)
image_formats: capabilities joined by comma (implementation requests jpg,webp)
xsec_token: note.xsecToken or route query xsec_token, default empty
```

The root callsite sends no `num`, `count` or `limit`. Do not invent that parameter. The service accepts bounded `count` as a compatibility hint but preserves the returned page unchanged; truncating a page would lose comments when advancing a server cursor.

Replies GET `/api/sns/web/v2/comment/sub/page`: module25717 wrapper; actual module22905 `fetchSubComments` at ~1620200 passes `note_id`, `root_comment_id:e.id`, `num:10`, `cursor:e.subCommentCursor||''`, `image_formats`, `top_comment_id`, `xsec_token`. Assigned generic count maps to num; service cap100 is a local limit, not proof of a server maximum.

Consumed native response envelope: `{code,success,msg,data:{comments,cursor,has_more,...}}`. The UI extracts data, converts keys, appends `comments`, uses `cursor` and `hasMore`. Comment items have `id`, `sub_comment_count`, `sub_comments`, `sub_comment_cursor`; these are directly consumed at module22905. Complete comment schema/nullability is not established by the UI alone.

Reply POST `/api/sns/web/v1/comment/post`: actual module22905 `submitComment`, main offset1622121, sends `{noteId:n,content:e,targetCommentId:i.id,atUsers:t}`; wire body is `{note_id,content,target_comment_id,at_users}`. The response consumed is `data.comment`. Replying to a subcomment targets its own ID, not the root ID. Existing `comment_user` correctly implements this. Exact mention item schema was not fully traced; plain replies use an empty array.

## Conversations

GET `/api/im/web/v3/chats`: module65289 wrapper at main2184912 merges `source:'pc'`; module8746 repository at main2326132 passes `{limit,complete,page,next_ts}`. Defaults repository100,true,0; manual UI `loadMore` in IM chunk ~6901 calls `fetchChatList(20,false,page,next_ts)`. UI initial fetch loads pages0..4 at100,true. The original service used the manual form with complete=false. On 2026-11-06, a signed read-only A/B probe proved all three rows omit info when false and include info.nickname when true. The service now uses complete=true, limit=count<=100, page0 initially, so standalone callers do not rely on a browser profile cache. Private raw responses and the sanitized schema comparison are in `.local/live-e2e/e2e-20261106-xhs-receipts`.

Native data is `{chats:[...]}`; each consumed row includes `chat_user_id`, `user_id`, `last_msg_content`, `last_msg_time`, `update_time`, `max_store_id`, `start_store_id`, and `info:{nickname,avatar,is_friend,is_mute,is_top,is_blocked,is_official,official_verify_type,follow_status,...}`. module70315 `ChatModel.beanToModel` identifies `chatId/localChatUserId` from chat_user_id, with separate userId potentially from row.user_id.

**peer identity must be `chat_user_id`.** Do not substitute profile/user_id. Service preserves raw rows and both IDs. SDK sender comes from authenticated SNS `userInfo.userId` passed to the IM provider; the existing `me_v2` route supplies this as native data.user_id. No separate IM profile request was required by observed code.

No static consumer of response `next_ts` / `has_more` was found, so their presence is not established by these assets. The service attaches local pagination only if native data.has_more actually is a boolean, carrying native numeric next_ts when present; otherwise it returns no invented pagination. Cursor is local bounded JSON `{page,next_ts?}`. Do not infer conversation has_more from row count.

## Message history

GET `/api/im/web/messages/history`: module65289 wrapper at main2211511 converts params to snake_case and extracts `data.outMessageList`. Actual `useMessageLoader._fetchFromApi` in IM chunk16090 sends `{chatUserId:sessionId,lastId,startId,limit}`; exact fields are **chat_user_id, last_id, start_id, limit**, with no direction.

The actual call is `{chatUserId:r,lastId:e,startId:t,limit:n}`. Initial `_loadLatest` calls `_fetchFromApi(conversation.maxStoreId,0,30)`; it starts with maxStoreId0 if missing. Older `_loadMoreUp` uses `last_id=min(returned store_id)-1,start_id=0,limit30`. Incremental uses `_fetchFromApi(newMax,oldMax,30)`. -1 as initial last_id is not present in this source. Server inclusivity beyond this observed cursor algorithm is not separately tested.

Native response `data.out_message_list` rows consumed include `uuid`, `id`, `store_id`, `created_at`, `sender_id`, `receiver_id`, `content`, `has_read`, `group_chat`, `command`, `ref_message`, `message_operation_status`, `message_group_attitude`, `msg_extra_info`. Message content is a JSON envelope. `MessageModel.beanToModel` and `getParsedContent` in module50033 parse `row.content`, taking `contentType ?? content_type` for the type. Ordinary text has type1. Module81720 `buildMsgContentBean` (main character2309375) constructs the exact ordinary-text envelope:

```json
{"content":"raw plain text","contentType":1,"nickname":"sender nickname","notFrontChain":false,"notUnreadCount":false,"frontChain":""}
```

`content` may also hold an object or a JSON-serialized object. The UI `getParsedContent` flattens that object and uses its `text`, falling back to its string `content`; an ordinary unparseable or scalar string stays plain text. Type should be checked before treating the nested value as a text message. On invalid outer JSON, the UI returns `{contentType,raw}`; do not assume malformed content is ordinary text. Outgoing protobuf content below is the raw text rather than this history envelope. The later authorized read below confirmed a snake_case envelope in real history.

No history fetch calls separate `/messages/read`, `/messages/ack`, or location read. The real UI calls read methods separately; the assigned service intentionally does not.

## Actual short-link text send

POST `/api/im/web/short_link/send_message`, module65289 sendMessage wrapper at main2210439. The service caller must supply an existing authorized peer and a sender matching the Cookie; the internal platform service has no persistent conversation allowlist. MCP must enforce selection of an existing conversation.

Module53033 (`863.57d88d55.js` offset2935) plain send passes `sender=myUserId`, `receiver=identity(chat_user_id)`, **content=raw text**, `contentType=1`, nickname, groupChat flag, optional refId and triggerSource1. Main module63973 establishes TYPE_TEXT=1. IM editor at chunk67493 caps JavaScript string length at1000, i.e. UTF-16 units, and disables whitespace-only sends.

Module57727 (`index` offset2339298) `MessageShortLinkService.send`:

1. Build ChatOneMessage `{version:1,chatSendMessage:{mid:stableClientId,ts:Date.now(),token:'',sender,receiver,content,contentType:1,nickname:'',groupChat:false,command:null,refId:'',triggerSource:1}}`.
2. Encode via protobufjs (module22306 at main728722). Explicit empty fields are encoded; null command omitted. Full reconstructed fields in `wire.proto`.
3. RSA public key in module57727 getPublicKey; key DER base64 begins MIGfMA0GCSqGSIb3 and ends WWp5a7QIDAQAB. RSAES-PKCS1-V1_5 encryption, split clear protobuf into117-byte chunks, encrypt each to128 bytes, concatenate ciphertext.
4. Convert each ciphertext byte with String.fromCharCode to a **Latin-1 binary JavaScript string**, not base64; POST JSON `{message:thatString}` with timeout6000. Normal JSON serialization escapes controls; characters128..255 encode as UTF-8 in JSON text. Existing exact-body signer must sign/send the identical serialized body.

Native response code must be0. data.message_id is an optional receipt. data.chat_ack is another Latin-1 binary string decoded as **ChatACK itself**, not ChatOneMessage. ChatACK fields: mid:string1, messageid:string2, ts:uint64=3, token:string4, code:int32=5, msg:string6, storeid:uint64=7. Official client success criterion is msg=='ok'; it handles data without ACK using message_id, and even code0 without data as success. Assigned service is stricter: never confirms without a message ID, rejects malformed acknowledgments and mismatching IDs, and validates code/msg if ACK exists. No automatic retry is implemented.

Service receipt inside outer HTTP envelope data: `{code:0,success:true,msg,data:{message_id,store_id,client_message_id,native}}`. Raw native/ACK is internal; MCP must expose only safe receipts. Native business/ACK failures return success:false; malformed/unconfirmed receipts HTTP502. HTTP outer code200 alone never proves a successful send.

## Authorized read-only verification (2026-10-29)

With explicit authorization, existing encrypted account credentials were loaded from a read-only SQLite connection; secrets and private message/comment text were not printed. No message/comment writes, read acknowledgments, verification completion or production database mutations occurred.

- Account note list: upstream HTTP200/business code0, three notes.
- Conversations: upstream HTTP200/business code0, three chats. Data fields were `chats,next_ts,page,total`; there was no `has_more`, so the service correctly left pagination unknown. Public-client consumed `info` fields were absent from these live rows.
- History: upstream HTTP200/business code0, 14 rows under `data.out_message_list`, with sibling `data.result`. Every observed row.content parsed as an envelope with keys `content,content_type,front_chain,not_front_chain,not_unread_count`. Type counts were text1:10, blank0:1, card3:2, hint4:1. No private text is included in this report.
- Comments: all three account note IDs returned upstream HTTP461. The note-list comment counts were2/0/0, so this cannot establish an empty-comments result. The inspected response had `verifytype=124` and `verifyuuid`; its JSON body misleadingly contained `{code:0,success:true,data:{},msg:""}`. HTTP461 remains a platform verification failure even with a code0 JSON body, and the service safely maps the upstream HTTP failure to502.
- A single-variable query encoding check on the first note changed only `image_formats=jpg%2Cwebp` to literal `image_formats=jpg,webp`, signing exactly the URI sent. It returned the same HTTP461/verification headers. Both probes confirmed signed URL equals transmitted URL. No endpoint/URL/signing defect was demonstrated, and no bypass was attempted.

Private evidence is under ignored `Fuxiaoyi_Back/.local/live-e2e/`: `interactions-xhs-{note_list,conversations,messages,comment_list}.json`, `xhs-comments-debug-summary.json`, `xhs-comments-debug-native-{0,1,2}.json`, and `xhs-comments-debug-literal-comma-{summary,native-0}.json`. The last native file retains response headers; it must remain private. The investigation helper is `xhs-comments-debug.py`. No production logic changed for this investigation.

## Limits and remaining evidence gaps

- Authorized reads established note/conversation/history access for one account/session only. No live writes were performed. Comment access was blocked by platform verification; account eligibility, platform business/rate limits, send endpoint acceptance and actual message delivery remain unverified.
- Root comment count control is not in observed request. Only replies' num10, history limit30, and conversation limits20/100 are directly observed. Service count cap100 is a conservative local API constraint.
- One live conversation response omitted `has_more`; cursor exhaustion cannot be inferred from its row count. Response schemas here list consumed fields, not complete server schemas.
- Reconstructed RSA/PB wire bytes are independently decrypted/decoded in offline tests with a test RSA key; no platform private key or secret is involved.
