"""
MySQL 数据库 CRUD 工具脚本
用于本项目 new_ec 数据库的增删查改操作。
"""

import sys
import json
import argparse
import re

try:
    import mysql.connector
except ImportError:
    print(json.dumps({"error": "mysql-connector-python 未安装，请运行: pip install mysql-connector-python"}))
    sys.exit(1)

# 数据库连接配置（与 application.yml 保持一致）
DB_CONFIG = {
    "host": "120.46.150.64",
    "port": 6033,
    "user": "new_ec",
    "password": "zamhi9-xeghac-qibdIj",
    "database": "new_ec",
    "charset": "utf8mb4",
}


def get_connection():
    """获取数据库连接"""
    return mysql.connector.connect(**DB_CONFIG)


def dict_rows(cursor, rows):
    """将查询结果转为字典列表"""
    columns = [desc[0] for desc in cursor.description]
    return [dict(zip(columns, row)) for row in rows]


def show_tables():
    """列出所有表"""
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("SHOW TABLES")
        tables = [row[0] for row in cursor.fetchall()]
        return tables
    finally:
        conn.close()


def describe_table(table_name):
    """查看表结构"""
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute(f"DESCRIBE `{table_name}`")
        return dict_rows(cursor, cursor.fetchall())
    finally:
        conn.close()


def query(sql, params=None):
    """执行查询SQL，返回行列表"""
    conn = get_connection()
    try:
        cursor = conn.cursor(dictionary=True)
        cursor.execute(sql, params or ())
        return cursor.fetchall()
    finally:
        conn.close()


def execute(sql, params=None):
    """执行写操作SQL，返回影响行数"""
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute(sql, params or ())
        conn.commit()
        return cursor.rowcount
    except Exception:
        conn.rollback()
        raise
    finally:
        conn.close()


def count(table_name, where_clause="", params=None):
    """统计行数"""
    sql = f"SELECT COUNT(*) AS cnt FROM `{table_name}`"
    if where_clause:
        sql += f" WHERE {where_clause}"
    result = query(sql, params)
    return result[0]["cnt"] if result else 0


def insert(table_name, data: dict):
    """插入一行数据"""
    columns = ",".join(f"`{k}`" for k in data.keys())
    placeholders = ",".join(["%s"] * len(data))
    values = list(data.values())
    sql = f"INSERT INTO `{table_name}` ({columns}) VALUES ({placeholders})"
    return execute(sql, values)


def update(table_name, data: dict, where_clause: str, where_params=None):
    """更新数据"""
    set_clause = ",".join(f"`{k}`=%s" for k in data.keys())
    values = list(data.values())
    if where_params:
        values.extend(where_params if isinstance(where_params, list) else [where_params])
    sql = f"UPDATE `{table_name}` SET {set_clause} WHERE {where_clause}"
    return execute(sql, values)


def delete(table_name, where_clause: str, where_params=None):
    """删除数据"""
    sql = f"DELETE FROM `{table_name}` WHERE {where_clause}"
    return execute(sql, where_params)


def main():
    parser = argparse.ArgumentParser(description="MySQL 数据库 CRUD 工具")
    subparsers = parser.add_subparsers(dest="action", help="操作类型")

    # show-tables
    subparsers.add_parser("show-tables", help="列出所有表")

    # describe
    desc_parser = subparsers.add_parser("describe", help="查看表结构")
    desc_parser.add_argument("table", help="表名")

    # query (raw SQL)
    query_parser = subparsers.add_parser("query", help="执行查询SQL")
    query_parser.add_argument("sql", help="SQL语句")
    query_parser.add_argument("--params", help="SQL参数 (JSON数组)", default="[]")

    # count
    count_parser = subparsers.add_parser("count", help="统计行数")
    count_parser.add_argument("table", help="表名")
    count_parser.add_argument("--where", help="WHERE条件", default="")
    count_parser.add_argument("--params", help="条件参数 (JSON数组)", default="[]")

    # select (快捷查询)
    select_parser = subparsers.add_parser("select", help="查询表数据")
    select_parser.add_argument("table", help="表名")
    select_parser.add_argument("--columns", help="查询字段,逗号分隔", default="*")
    select_parser.add_argument("--where", help="WHERE条件", default="")
    select_parser.add_argument("--params", help="条件参数 (JSON数组)", default="[]")
    select_parser.add_argument("--order", help="排序", default="")
    select_parser.add_argument("--limit", type=int, help="限制行数", default=100)

    # insert
    insert_parser = subparsers.add_parser("insert", help="插入数据")
    insert_parser.add_argument("table", help="表名")
    insert_parser.add_argument("data", help="数据 (JSON对象)")

    # update
    update_parser = subparsers.add_parser("update", help="更新数据")
    update_parser.add_argument("table", help="表名")
    update_parser.add_argument("data", help="更新数据 (JSON对象)")
    update_parser.add_argument("--where", help="WHERE条件", required=True)
    update_parser.add_argument("--params", help="条件参数 (JSON数组)", default="[]")

    # delete
    delete_parser = subparsers.add_parser("delete", help="删除数据")
    delete_parser.add_argument("table", help="表名")
    delete_parser.add_argument("--where", help="WHERE条件", required=True)
    delete_parser.add_argument("--params", help="条件参数 (JSON数组)", default="[]")

    # execute (raw DML)
    exec_parser = subparsers.add_parser("exec", help="执行写操作SQL")
    exec_parser.add_argument("sql", help="SQL语句")
    exec_parser.add_argument("--params", help="SQL参数 (JSON数组)", default="[]")

    args = parser.parse_args()

    if not args.action:
        parser.print_help()
        sys.exit(1)

    try:
        if args.action == "show-tables":
            result = show_tables()
        elif args.action == "describe":
            result = describe_table(args.table)
        elif args.action == "query":
            params = json.loads(args.params)
            result = query(args.sql, params)
        elif args.action == "count":
            params = json.loads(args.params)
            result = count(args.table, args.where, params)
        elif args.action == "select":
            params = json.loads(args.params)
            where = f"WHERE {args.where}" if args.where else ""
            order = f"ORDER BY {args.order}" if args.order else ""
            sql = f"SELECT {args.columns} FROM `{args.table}` {where} {order} LIMIT {args.limit}"
            result = query(sql, params)
        elif args.action == "insert":
            data = json.loads(args.data)
            result = insert(args.table, data)
        elif args.action == "update":
            data = json.loads(args.data)
            params = json.loads(args.params)
            result = update(args.table, data, args.where, params)
        elif args.action == "delete":
            params = json.loads(args.params)
            result = delete(args.table, args.where, params)
        elif args.action == "exec":
            params = json.loads(args.params)
            result = execute(args.sql, params)
        else:
            result = {"error": f"未知操作: {args.action}"}

        print(json.dumps(result, ensure_ascii=False, default=str, indent=2))
    except Exception as e:
        print(json.dumps({"error": str(e)}, ensure_ascii=False, indent=2))
        sys.exit(1)


if __name__ == "__main__":
    main()
