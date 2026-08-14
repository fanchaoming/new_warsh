# 后端数据流转详解：从数据库到前端 JSON

> 以本项目的公告列表和用户列表两个接口为例，逐层拆解数据是如何从数据库查询出来、经过 Service、Controller，最终变成前端收到的 JSON 的。

---

## 一、公告列表 — GET /api/notices

### 1.1 整体链路图

```
浏览器请求 GET /api/notices
        │
        ▼
NoticeController.list()
        │
        ▼
NoticeServiceImpl.listPublished()
        │
        ▼
NoticeMapper.selectList(wrapper)   ← MyBatis-Plus 自动生成代理
        │
        ▼
MySQL: SELECT * FROM notice ORDER BY publish_time DESC
        │
        ▼
MyBatis 将 ResultSet 映射为 List<Notice>
        │
        ▼
返回到 Controller → ApiResponse.success(list) 包装
        │
        ▼
Spring Jackson 序列化为 JSON → 返回给前端
```

### 1.2 逐层源码拆解

#### Controller 层

```java
// NoticeController.java
@RestController
@RequestMapping("/api/notices")
public class NoticeController {

    private final NoticeService noticeService;

    @GetMapping
    public ApiResponse<List<Notice>> list() {
        return ApiResponse.success(noticeService.listPublished());
        //     ↑ ①                    ↑ ②
    }
}
```

① `noticeService.listPublished()` — 调用 Service，得到 `List<Notice>`
② `ApiResponse.success(...)` — 包装成统一响应格式 `{ code: 200, message: "success", data: ... }`

#### Service 层

```java
// NoticeServiceImpl.java
@Service
public class NoticeServiceImpl extends ServiceImpl<NoticeMapper, Notice> implements NoticeService {

    @Override
    public List<Notice> listPublished() {
        return list(new LambdaQueryWrapper<Notice>().orderByDesc(Notice::getPublishTime));
        //     ↑ ③   ↑ ④                                    ↑ ⑤
    }
}
```

③ `list()` — 继承自 MyBatis-Plus 的 `ServiceImpl`，等价于 `this.baseMapper.selectList(wrapper)`
④ `new LambdaQueryWrapper<Notice>()` — 创建类型安全的查询构造器
⑤ `.orderByDesc(Notice::getPublishTime)` — 按 `publish_time` 字段降序排列

> **知识点**: `Notice::getPublishTime` 是方法引用，MyBatis-Plus 通过它解析出对应的数据库列名 `publish_time`，拼到 SQL 的 ORDER BY 子句里。如果字段改名了但 getter 没改，编译直接报错，比写字符串 `"publish_time"` 安全得多。

#### 生成的 SQL

```sql
SELECT id, title, type, summary, content, publish_time, create_time, update_time
FROM notice
ORDER BY publish_time DESC
```

#### MyBatis 自动映射

```
数据库 ResultSet                      Java 对象
┌──────────────────────────┐         Notice
│ id=3, title="停水通知",   │  ──▶   ├─ id: 3
│ type="notice",           │         ├─ title: "停水通知"
│ summary="因管道维修...",   │         ├─ type: "notice"
│ content="各位师生...",     │         ├─ summary: "因管道维修..."
│ publish_time=2024-03-15  │         ├─ content: "各位师生..."
│ ...                      │         ├─ publishTime: 2024-03-15T10:30:00
└──────────────────────────┘         └─ ...
```

#### 最终返回给前端的 JSON

```json
{
  "code": 200,
  "message": "success",
  "data": [
    {
      "id": 3,
      "title": "停水通知",
      "type": "notice",
      "summary": "因管道维修，3月16日8:00-18:00停水",
      "content": "各位师生：因管道维修需要...",
      "publishTime": "2024-03-15T10:30:00",
      "createTime": "2024-03-15T10:00:00",
      "updateTime": "2024-03-15T12:00:00"
    }
  ]
}
```

---

## 二、用户列表 — GET /api/users

### 2.1 整体链路图

```
浏览器请求 GET /api/users
        │
        ▼
UserController.listUsers()           ← 权限检查：仅管理员
        │
        ▼
UserServiceImpl.listAllUsers()
        │
        ▼
UserMapper.selectList(wrapper)
        │
        ▼
MySQL: SELECT * FROM user ORDER BY create_time DESC
        │
        ▼
MyBatis 将 ResultSet 映射为 List<User>   ← 注意：包含 password 字段！
        │
        ▼
.stream().map(this::toProfile)        ← 关键：剥离敏感字段
        │
        ▼
List<UserProfileResponse>              ← 不含 password
        │
        ▼
ApiResponse.success(list) → JSON → 前端
```

### 2.2 逐层源码拆解

#### Controller 层

```java
// UserController.java
@GetMapping
public ApiResponse<?> listUsers() {
    if (!UserContext.isAdmin()) {
        return ApiResponse.forbidden("仅管理员可查看用户列表");
    }

    List<UserProfileResponse> list = userService.listAllUsers()  // ①
        .stream()                                                 // ②
        .map(this::toProfile)                                     // ③
        .collect(Collectors.toList());                            // ④

    return ApiResponse.success(list);
}

private UserProfileResponse toProfile(User user) {                // ⑤
    UserProfileResponse profile = new UserProfileResponse();
    profile.setId(user.getId());
    profile.setUsername(user.getUsername());
    profile.setRole(user.getRole());
    profile.setPhone(user.getPhone());
    profile.setCreateTime(user.getCreateTime());
    // 注意：有意不 setPassword() — 这就是 Response 类的核心价值
    return profile;
}
```

**逐行解释：**

| 步骤 | 代码 | 做了什么 |
|------|------|---------|
| ① | `userService.listAllUsers()` | 返回 `List<User>`，每个 User 都包含所有字段（包括 password） |
| ② | `.stream()` | 把 `List` 转成 `Stream`（流水线），为后续转换做准备 |
| ③ | `.map(this::toProfile)` | 对每个 `User` 调用 `toProfile()`，把它转成 `UserProfileResponse` |
| ④ | `.collect(Collectors.toList())` | 把转换后的结果收集成一个新的 `List<UserProfileResponse>` |
| ⑤ | `toProfile(User user)` | 手动拷贝字段，**故意跳过 password** |

#### Service 层

```java
// UserServiceImpl.java
@Override
public List<User> listAllUsers() {
    return list(new LambdaQueryWrapper<User>().orderByDesc(User::getCreateTime));
}
```

生成的 SQL：

```sql
SELECT id, username, password, role, phone, create_time
FROM user
ORDER BY create_time DESC
```

---

## 三、为什么 User 有 Response 类但 Notice 没有？

### 对比两个实体

| | User | Notice |
|---|---|---|
| 有敏感字段？ | ✅ `password`（密码） | ❌ 全部是公开信息 |
| 所有字段都能返回给前端？ | ❌ password 绝对不能泄露 | ✅ 所有字段都安全 |
| 需要 Response DTO？ | ✅ 必须，用来过滤掉 password | ❌ 不需要，实体本身就是安全的 |

### 核心逻辑

```
User 实体                           UserProfileResponse
┌─────────────────────┐             ┌─────────────────────┐
│ id        ✓  ──────────▶  id     │
│ username  ✓  ──────────▶  username│
│ password  ✗  (丢弃)              │  ← 这就是 Response 类的意义
│ role      ✓  ──────────▶  role   │
│ phone     ✓  ──────────▶  phone  │
│ createTime ✓  ─────────▶  createTime│
└─────────────────────┘             └─────────────────────┘
```

`UserProfileResponse` 本质上是一个 **白名单**：只有它里面定义了 getter/setter 的字段才会出现在返回的 JSON 中。`password` 不在里面，所以无论 Service 层返回的 User 对象里有没有密码，到了 Response 这一步都会被自动忽略。

---

## 四、延申：Response DTO 的其他价值

当前项目很小，Notice 直接返回实体没问题。但在真实的工程项目里，即使没有敏感字段，也通常会为每个接口定义专门的 Response 类。原因有三：

### 4.1 数据库字段 ≠ 前端需要的数据

```java
// 假设 Notice 表有个 internal_note 字段：「内部备注」，仅管理员看
// 公告列表接口不应该暴露它

// 不定义 Response 类 → 直接返回实体 → 前端拿到了 internal_note ❌
// 有 Response 类 → 不写 internalNote 的 setter → 天然隔离 ✅
```

### 4.2 列表和详情需要的数据量不同

```
公告列表页：title + type + summary + publishTime（不需要 content，太长）
公告详情页：title + type + summary + content + publishTime（需要全文）
```

用同一个 Notice 实体，列表接口也会带上 content 字段（几百上千字），浪费带宽。分别定义 `NoticeListResponse` 和 `NoticeDetailResponse` 就能精确控制。

### 4.3 数据库变更不影响前端

如果有一天 `publish_time` 字段改名了，或者实体类重构了：

- **不用 Response 类**：前端代码里直接引用 `notice.publishTime`，字段一变，前端也要跟着改
- **用 Response 类**：只改 `toResponse()` 方法里的一行，API 契约不变，前端无感知

---

## 五、附录：关键类速查

### ApiResponse — 统一响应格式

```java
public class ApiResponse<T> {
    private Integer code;    // HTTP 状态码（200/401/403/500）
    private String message;  // 提示信息
    private T data;          // 泛型数据体

    // 静态工厂方法
    public static <T> ApiResponse<T> success(T data)          // 200
    public static <T> ApiResponse<T> success(String msg, T d) // 200 + 自定义消息
    public static <T> ApiResponse<T> fail(String message)     // 500
    public static <T> ApiResponse<T> unauthorized(String msg) // 401
    public static <T> ApiResponse<T> forbidden(String msg)    // 403
}
```

### LambdaQueryWrapper 常用方法

| 方法 | SQL 等价 | 示例 |
|------|---------|------|
| `.eq(Entity::getField, val)` | `WHERE field = val` | `.eq(Notice::getType, "notice")` |
| `.like(Entity::getField, val)` | `WHERE field LIKE '%val%'` | `.like(Notice::getTitle, "公告")` |
| `.gt(Entity::getField, val)` | `WHERE field > val` | `.gt(Notice::getId, 10)` |
| `.between(Entity::getField, a, b)` | `WHERE field BETWEEN a AND b` | `.between(Notice::getPublishTime, start, end)` |
| `.orderByAsc(Entity::getField)` | `ORDER BY field ASC` | `.orderByAsc(Notice::getId)` |
| `.orderByDesc(Entity::getField)` | `ORDER BY field DESC` | `.orderByDesc(Notice::getPublishTime)` |

### Stream API 常用操作

| 操作 | 作用 | 示例 |
|------|------|------|
| `.stream()` | List → Stream | `users.stream()` |
| `.map(fn)` | 逐个转换 | `.map(this::toProfile)` |
| `.filter(fn)` | 过滤 | `.filter(u -> u.getAge() > 18)` |
| `.sorted(cmp)` | 排序 | `.sorted(Comparator.comparing(User::getCreateTime))` |
| `.collect(toList())` | 收集为 List | `.collect(Collectors.toList())` |
| `.findFirst()` | 取第一个 | `.findFirst().orElse(null)` |

### 方法引用 `::` 的三种形式

| 形式 | 例子 | 等价 Lambda |
|------|------|-------------|
| `类名::实例方法` | `Notice::getPublishTime` | `(n) -> n.getPublishTime()` |
| `类名::静态方法` | `Integer::parseInt` | `(s) -> Integer.parseInt(s)` |
| `对象::实例方法` | `this::toProfile` | `(u) -> this.toProfile(u)` |
