"""Platform interaction contracts and public data normalization."""

import json

from .errors import PlatformError
from .platforms import check_success


def invalid():
    return PlatformError(
        "invalid_platform_response", "互动数据结构不完整，未确认查询或发送结果", uncertain=True
    )


def string_id(value):
    if isinstance(value, bool) or not isinstance(value, (str, int)) or not str(value).strip():
        raise invalid()
    return str(value)


def integer(value, default=0):
    try:
        return int(value) if not isinstance(value, bool) else default
    except (ValueError, TypeError):
        return default


def author(value):
    if not isinstance(value, dict):
        return {"id": None, "nickname": ""}
    uid = value.get("uid") or value.get("user_id") or value.get("id")
    return {
        "id": str(uid) if uid is not None else None,
        "nickname": str(value.get("screen_name") or value.get("nickname") or ""),
    }


def comments(platform, response, content_id, parent_id=None):
    check_success(platform, response)
    data = response if platform == "douyin" else response.get("data")
    if not isinstance(data, dict):
        raise invalid()
    rows = data.get("comment_info_list" if platform == "douyin" else "comments")
    if not isinstance(rows, list):
        raise invalid()
    more = data.get("has_more")
    if type(more) not in (int, bool) or more not in (0, 1):
        raise invalid()
    cursor = data.get("cursor", "")
    if more and (not isinstance(cursor, (str, int)) or isinstance(cursor, bool) or str(cursor) == ""):
        raise invalid()
    items = []
    for row in rows:
        if not isinstance(row, dict):
            raise invalid()
        text = row.get("text" if platform == "douyin" else "content")
        if not isinstance(text, str):
            raise invalid()
        items.append(
            {
                "id": string_id(row.get("comment_id") if platform == "douyin" else row.get("id")),
                "content_id": content_id,
                "parent_id": parent_id,
                "text": text,
                "author": author(row.get("user_info")),
                "created_at": row.get("create_time"),
                "reply_count": integer(
                    row.get("reply_count") if platform == "douyin" else row.get("sub_comment_count")
                ),
            }
        )
    return {"items": items, "has_more": bool(more), "next_cursor": str(cursor) if more else None}


def comment_sent(platform, response):
    check_success(platform, response)
    data = response if platform == "douyin" else response.get("data", {})
    comment = (
        data.get("comment_info" if platform == "douyin" else "comment", {}) if isinstance(data, dict) else {}
    )
    comment_id = comment.get("comment_id") or comment.get("id")
    return {"accepted": True, "comment_id": str(comment_id) if comment_id else None}


def content(platform, response, cursor):
    check_success(platform, response)
    data = response if platform == "douyin" else response.get("data")
    if not isinstance(data, dict):
        raise invalid()
    rows = data.get("item_info_list" if platform == "douyin" else "notes")
    if not isinstance(rows, list):
        raise invalid()
    items = []
    for row in rows:
        if not isinstance(row, dict):
            raise invalid()
        item = {
            "id": string_id(row.get("item_id") if platform == "douyin" else row.get("id")),
            "title": str(row.get("title") if platform == "douyin" else row.get("display_title") or ""),
            "comment_count": integer(
                row.get("comment_count") if platform == "douyin" else row.get("comments_count")
            ),
        }
        if platform == "xhs":
            item["xsec_token"] = str(row.get("xsec_token") or "")
        items.append(item)
    if platform == "douyin":
        more = data.get("has_more")
        if type(more) not in (int, bool) or more not in (0, 1):
            raise invalid()
        next_cursor = string_id(data.get("cursor")) if more else None
        more = bool(more)
    else:
        # Creator's note list exposes a page index but no has_more flag.
        # Advertise an explicit page probe, never invent an end-of-list signal.
        more = None
        next_cursor = str(int(cursor or "0") + 1)
    return {"items": items, "next_cursor": next_cursor, "has_more": more}


def page_info(data, *, unknown=False, protobuf=False):
    more = data.get("has_more", False if protobuf else None)
    if more is None and unknown:
        return None, None
    if type(more) not in (bool, int) or more not in (0, 1):
        raise invalid()
    return bool(more), string_id(data.get("next_cursor")) if more else None


def conversations(platform, response, self_id, cursor):
    check_success(platform, response)
    if platform == "douyin":
        data = response.get("body", {}).get("get_conversation_list_body")
    else:
        data = response.get("data")
    if not isinstance(data, dict):
        raise invalid()
    rows = data.get("list" if platform == "douyin" else "chats", [] if platform == "douyin" else None)
    if not isinstance(rows, list):
        raise invalid()
    items, contexts = [], []
    for row in rows:
        if not isinstance(row, dict):
            raise invalid()
        if platform == "douyin":
            if row.get("conversation_type") != 1:
                continue
            cid = string_id(row.get("conversation_id"))
            short_id = string_id(row.get("conversation_short_id"))
            participants = row.get("first_page_participants", {}).get("participants", [])
            peer = next(
                (p for p in participants if isinstance(p, dict) and str(p.get("user_id")) != self_id), {}
            )
            peer_id = str(peer["user_id"]) if peer.get("user_id") is not None else None
            name = str(peer.get("alias") or row.get("conversation_core_info", {}).get("name") or "")
            context = {
                "conversation_id": cid,
                "conversation_short_id": short_id,
                "conversation_type": 1,
                "ticket": str(row.get("ticket") or ""),
            }
            last = ""
        else:
            if row.get("group_chat"):
                continue
            cid = string_id(row.get("chat_user_id"))
            peer_id, name = cid, str(row.get("info", {}).get("nickname") or "")
            context = {"peer_id": cid, "max_store_id": string_id(row.get("max_store_id", "0"))}
            last = str(row.get("last_msg_content") or "")
        contexts.append((cid, context))
        items.append({"id": cid, "peer_id": peer_id, "peer_name": name, "last_message": last})
    if platform == "douyin":
        more, following = page_info(data, protobuf=True)
    elif isinstance(response.get("pagination"), dict):
        more, following = page_info(response["pagination"])
    else:
        more = None
        current = json.loads(cursor) if cursor else {"page": 0}
        current["page"] += 1
        if type(data.get("next_ts")) is int:
            current["next_ts"] = data["next_ts"]
        following = json.dumps(current, separators=(",", ":"))
    return {"items": items, "has_more": more, "next_cursor": following}, contexts


def message_text(value, platform):
    if not isinstance(value, str):
        return "", "unknown"
    try:
        parsed = json.loads(value)
    except ValueError:
        return value, "text" if platform == "xhs" else "unknown"
    if isinstance(parsed, dict):
        if platform == "xhs":
            kind = parsed.get("contentType", parsed.get("content_type"))
            if kind != 1:
                return "", str(kind) if type(kind) is int else "unsupported"
            nested = parsed.get("content")
            if isinstance(nested, str):
                try:
                    decoded = json.loads(nested)
                except ValueError:
                    return nested, "text"
                if not isinstance(decoded, dict):
                    return nested, "text"
                nested = decoded
            if isinstance(nested, dict):
                for key in ("text", "content"):
                    if isinstance(nested.get(key), str):
                        return nested[key], "text"
            return "", "unsupported"
        for key in ("text", "content"):
            if isinstance(parsed.get(key), str):
                return parsed[key], "text"
    return "", "unsupported"


def messages(platform, response):
    check_success(platform, response)
    data = (
        response.get("body", {}).get("messages_in_conversation_body")
        if platform == "douyin"
        else response.get("data")
    )
    if not isinstance(data, dict):
        raise invalid()
    rows = data.get("messages", []) if platform == "douyin" else data.get("out_message_list")
    if not isinstance(rows, list):
        raise invalid()
    items, store_ids = [], []
    for row in rows:
        if not isinstance(row, dict) or row.get("group_chat"):
            raise invalid()
        text, kind = message_text(row.get("content"), platform)
        items.append(
            {
                "id": string_id(row.get("server_message_id") if platform == "douyin" else row.get("id")),
                "sender_id": string_id(row.get("sender") if platform == "douyin" else row.get("sender_id")),
                "text": text,
                "type": kind,
                "created_at": row.get("create_time" if platform == "douyin" else "created_at"),
            }
        )
        if platform == "xhs":
            sid = string_id(row.get("store_id"))
            if not sid.isascii() or not sid.isdecimal():
                raise invalid()
            store_ids.append(int(sid))
    if platform == "douyin":
        more, following = page_info(data, protobuf=True)
    else:
        more = data.get("has_more") if type(data.get("has_more")) is bool else None
        following = (
            str(min(store_ids) - 1) if store_ids and min(store_ids) > 1 and more is not False else None
        )
    return {"items": items, "has_more": more, "next_cursor": following}


def message_sent(platform, response):
    check_success(platform, response)
    data = response.get("body", {}).get("send_message_body") if platform == "douyin" else response.get("data")
    if not isinstance(data, dict):
        raise invalid()
    if platform == "douyin":
        status = data.get("status", 0)  # protobuf's omitted int32 default is zero
        if type(status) is not int:
            raise invalid()
        if status != 0:
            raise PlatformError("message_rejected", "抖音未接受此私信")
    return {
        "accepted": True,
        "message_id": string_id(
            data.get("server_message_id") if platform == "douyin" else data.get("message_id")
        ),
    }


def confirmed_xhs_message(response, client_id, sender, receiver, text, created_since):
    """An exact client UUID in native history proves application after a lost receipt."""
    check_success("xhs", response)
    data = response.get("data")
    if not isinstance(data, dict) or not isinstance(data.get("out_message_list"), list):
        raise invalid()
    candidates = [
        row for row in data["out_message_list"] if isinstance(row, dict) and row.get("uuid") == client_id
    ]
    if len(candidates) != 1:
        return None
    row = candidates[0]
    content, kind = message_text(row.get("content"), "xhs")
    if (
        row.get("sender_id") != sender
        or row.get("receiver_id") != receiver
        or row.get("group_chat") is not False
        or row.get("command") is not None
        or kind != "text"
        or content != text
        or type(row.get("created_at")) is not int
        or row["created_at"] < created_since - 5000
    ):
        return None
    return {"accepted": True, "message_id": string_id(row.get("id")), "confirmed_by": "message_history"}
