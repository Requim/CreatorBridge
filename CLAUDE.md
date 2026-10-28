# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Build & Run

```bash
# 编译项目（跳过测试）
./mvnw clean package -DskipTests

# 运行开发服
./mvnw spring-boot:run

# 运行单个测试
./mvnw test -Dtest=XXXTest -pl <module>
```

- Java 21, Spring Boot 3.1.5, Maven Wrapper（`mvnw`）
- 编译参数包含 `--enable-preview`
- 项目端口 `8080`，无 context-path
- **项目没有测试模块** — `spring-boot-starter-test` 已在 pom 中但 `src/test` 目录不存在

## 架构概览

### 分层结构（自顶向下）

```
controller → service (接口) → service/impl (实现) → mapper → entity
     ↕              ↕
   bo/dto/vo    PlatformTypeBaseService（策略模式：抖音/快手/小红书）
```

### 泛型基类体系

核心继承链位于 `cn.cqxy.newec.brand` 下：

- **BaseEntity** (`entity/BaseEntity.java`) — 所有实体父类，含 `id`、`createdTime`、`updatedTime`、`createdId`、`updatedId`，主键为自增 Long 型，Jackson 序列化为 String
- **RichBaseMapper<T, VO>** — 统一 Mapper，继承 MyBatis-Plus `BaseMapper<T>`，提供 `selectPageByQuery` 自定义分页
- **BaseService<T, VO>** — 接口，继承 `IService<T>`，定义 `pageByQuery`
- **BaseServiceImpl<T, VO>** — 抽象实现，继承 `ServiceImpl<RichBaseMapper<T,VO>, T>`，实现通用分页 + 排序白名单校验 + VO 转换
- **BaseController<T, VO, S>** — 通用 CRUD Controller，提供 `POST /`、`DELETE /{id}`、`PUT /`、`GET /{id}`、`GET /listAll`、`POST /batch`、`POST /pageByQuery`

### 平台服务策略模式

`PlatformTypeBaseService` 接口定义多平台发布契约：
- `checkLoginState`、`publicImages`、`publicVideo`、`getTopic`、`publicOneVideoOneAccount`、`publicImagesOneAccount`

三个实现类分别处理抖音、快手、小红书：
- `DouYinServiceImpl` (implements `DouYinService, PlatformTypeBaseService`)
- `KuaiShouServiceImpl` (implements `KuaiShouService, PlatformTypeBaseService`)
- `XiaoHongShuServiceImpl` (implements `XiaoHongShuService, PlatformTypeBaseService`)

`PublicContentServiceImpl` 通过 `@Autowired List<PlatformTypeBaseService>` 注入所有实现，根据 `platformType` 匹配对应服务。

### 任务队列系统 (`brand/task/QueueTask/`)

基于内存 `LinkedBlockingQueue` 的异步任务执行器：

- **TaskQueueManager** — 核心管理器，维护有界队列（容量 20000）和消费者线程池（CPU 核数 / 2，最少 2），启动时注册监控线程每 20 秒检测消费者存活，支持优雅关闭
- **MyTaskExecutor** — 任务执行器接口，`execute(TaskInfo)`
- **TaskExecutorRegistrar** — 应用启动时注册任务类型到执行器的映射
- **TaskRecoveryRunner** — 启动恢复未执行任务（当前 if(true) return 已禁用）
- **TaskInfo** — 任务信息载体（id/name/type/data）
- 当前任务类型：`PublicContentTask`（发布内容）、`LoginStateTask`（登录状态）

### 安全与过滤器链

`SecurityConfig.java` 配置的过滤器顺序：
1. **ApiExistsFilter** — 先于安全过滤器，验证请求 URL 是否存在（不存在直接返回 404 JSON）
2. **JwtAuthenticationFilter** — JWT 验证，从 `Authorization: Bearer <token>` 头提取，校验黑名单（Redis `BLACKLIST:<token>`），存入 SecurityContext
3. 用户实体 `RichBrandSysUser` 直接实现 `UserDetails`，无角色权限控制
4. 白名单：`/brand/auth/**` 无需认证；OPTIONS 请求全部放行

### 公共模块 (`common/`)

- **R\<T\>** — 统一响应体，`status` + `resultCode` + `resultMessage` + `resultBody`
- **BaseEnums** — 响应状态码枚举（200 成功 / 400 业务异常 / 401 未登录 / 403 无权限）
- **PublicEnums** — 业务枚举（PlatformType: DY/KS/XHS、PublishRunStatus 等）
- **RequestPage\<T\>** / **Pagination** — 分页请求模型，`{ pagination: {page, size}, filter: {...}, sorter: {field: "ASC"/"DESC"} }`

### 关键配置

- 数据库：MySQL `120.46.150.64:6033/new_ec`
- Redis：`1.92.124.162:33796`，db=2
- 华为云 OBS：`obs.cn-north-4.myhuaweicloud.com`，bucket `fuxiaoyi-test`
- 三方 API：`moreapi.*` 配置了快手/抖音/小红书创作者接口地址 + 自有服务地址
- JWT：secret 在 `application.yml`，有效期 1 小时

### 外部依赖要点

- **Hutool 5.8.22** — JSON、HTTP 请求、文件下载、字符串处理广泛使用
- **MyBatis-Plus 3.5.8** — LambdaQueryWrapper / LambdaUpdateWrapper 模式
- **JJWT 0.11.5** — JWT 生成与验证
- **Lombok** — 实体和 DTO 大量使用 `@Data`
- **Google ZXing** — 二维码生成

## 注意事项

- `application.yml` 包含数据库、Redis、OBS 凭证和 JWT secret，**不要提交到公开仓库**
- 项目未配置 Spring profile 分离（无 dev/prod 配置），修改配置时注意环境区分
- 排序字段白名单在 `BaseServiceImpl` 静态块中维护，新增排序字段需同步更新
- `TaskRecoveryRunner.run()` 第一行 `if (1==1) return;` 硬编码跳过了任务恢复，如需启用记得删除
- `RichBrandSysUser` 的 `getAuthorities()` 返回空集合，系统暂未实现角色权限控制
