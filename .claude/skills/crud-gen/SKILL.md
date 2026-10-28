---
name: crud-gen
description: MySQL 数据库增删查改操作。当用户需要查询数据库数据、查看表结构、插入/修改/删除记录、执行 SQL 查询、统计数据时使用此 skill。适用场景：用户询问"查一下用户表"、"修改某某状态"、"统计订单数"、"看看有哪些表"、"执行一条SQL"、"插入一条记录"等任何涉及数据库数据操作的请求。
---

# 数据库 CRUD 操作技能

在 Spring Boot 项目中通过 Python 脚本直接操作 MySQL 数据库。

## 数据库连接

配置来自 `src/main/resources/application.yml`：

| 项       | 值                          |
| -------- | --------------------------- |
| Host     | `120.46.150.64`             |
| Port     | `6033`                      |
| Database | `new_ec`                    |
| User     | `new_ec`                    |
| Password | `zamhi9-xeghac-qibdIj`      |

## 操作流程

### 1. 了解表结构

**方式一：通过实体类（推荐）**
实体类位于 `src/main/java/cn/cqxy/newec/brand/entity/` 下，类名通常为 `RichBrandXxx`，对应数据表 `rich_brand_xxx`。`@TableField` 注解标明 Java 属性到数据库列的映射。

**方式二：通过脚本查看**
```bash
python scripts/db_crud.py show-tables          # 列出所有表
python scripts/db_crud.py describe <table>     # 查看表结构
```

### 2. 查询数据

```bash
# 查询前100条
python scripts/db_crud.py select <table>

# 带条件查询
python scripts/db_crud.py select <table> --where "id = %s" --params '["123"]'

# 带排序和限制
python scripts/db_crud.py select <table> --order "created_time DESC" --limit 10

# 自定义字段
python scripts/db_crud.py select <table> --columns "id,file_name,created_time"

# 统计行数
python scripts/db_crud.py count <table>
python scripts/db_crud.py count <table> --where "lib_type = %s" --params '["1"]'

# 执行原生查询SQL
python scripts/db_crud.py query "SELECT t.id, t.file_name FROM rich_brand_material_lib t WHERE t.lib_type = %s" --params '["1"]'
```

### 3. 插入数据

```bash
python scripts/db_crud.py insert <table> '{"col1": "val1", "col2": "val2"}'
```

注意：
- `id` 字段自增，不需要指定
- `created_time`/`updated_time` 数据库有默认值
- 用单引号包裹整个 JSON，内部用双引号

### 4. 更新数据

```bash
python scripts/db_crud.py update <table> '{"col1": "new_val"}' --where "id = %s" --params '["123"]'
```

### 5. 删除数据

```bash
python scripts/db_crud.py delete <table> --where "id = %s" --params '["123"]'
```

### 6. 执行任意 SQL

```bash
# 查询
python scripts/db_crud.py query "SELECT * FROM rich_brand_material_lib WHERE id IN (1,2,3)"

# 写操作（INSERT/UPDATE/DELETE/DDL）
python scripts/db_crud.py exec "UPDATE rich_brand_material_lib SET is_template = '0' WHERE lib_type = %s" --params '["2"]'
```

## 重要规则

### 命名映射

Java 实体类与数据库表的对应关系：
- 类名 → 表名：`RichBrandMaterialLib` → `rich_brand_material_lib`（驼峰转下划线）
- 属性 → 列：`@TableField("file_name")` 标注的列名，或自动驼峰转下划线
- 基类字段：所有继承 `BaseEntity` 的实体都有 `id`, `created_time`, `updated_time`, `created_id`, `updated_id`

### 安全规则

- **危险操作必须确认**：DELETE、DROP、TRUNCATE、不带 WHERE 的 UPDATE 在执行前必须向用户确认
- **先在查询中验证**：对不确定的条件，先用 SELECT 验证影响范围，再执行写操作
- **limit 默认 100**：`select` 命令默认限制 100 行，防止大数据量查询
- **参数化查询**：始终使用 `%s` 占位符 + `--params` 传参，不要拼接字符串，防止 SQL 注入

### 读实体类找表结构

当用户说"查一下用户表"时，不要猜测表名。按以下步骤操作：

1. 搜索 entity 目录中相关的实体文件
2. 读取实体类确认 `@TableField` 映射
3. 如有疑问，用 `describe` 命令查看实际表结构
4. 根据实际列名构造查询

## 注意事项

- 脚本文件路径：`C:\Users\95191\.claude\skills\crud-gen\scripts\db_crud.py`
- 首次使用需确保 `mysql-connector-python` 已安装：`pip install mysql-connector-python`
- JSON 参数在 PowerShell 中需要用单引号包裹，内部的字符串用双引号
- 返回结果是 JSON 格式，`query` 和 `select` 返回数组，`describe` 返回结构信息，`insert`/`update`/`delete` 返回影响行数
