直接回答：**这里是依赖注入（Spring 的固定写法），不是"用接口创建对象"。** 而且你要记住一个关键点——**接口从来不能创建对象**，接口只能"装"实现类的对象。你忘记的那部分正是多态，我把它和你这段代码完全对应起来讲。

## 一、先纠一个概念：接口不能 new

```java
new UserService();   // ❌ 编译直接报错！接口没有实现，没法创建对象
```

为什么？因为 `new` 的语义是"分配内存、执行构造方法"。接口里只有方法签名、没有方法体，构造方法无从执行。**接口不是用来创建对象的，是用来当"类型"用的。**

## 二、那你这段代码里，userService 到底是什么？

```java
private final UserService userService;    // 声明类型：接口 UserService

public AuthController(UserService userService, JwtUtil jwtUtil) {
    this.userService = userService;
}
```

拆开看三件事：

1. **声明类型是接口**：`userService` 这个变量，允许装的是"任何实现了 UserService 接口的对象"。
2. **实际对象是 UserServiceImpl**：Spring 启动时创建了 `new UserServiceImpl()`，然后在调用 AuthController 构造器时，把这个对象**传了进来**。
3. **接口类型 + 实现类对象 = 多态**：变量类型是接口，装的却是实现类——这正是多态的核心形态。

所以这行代码不是"用接口创建对象"，是**"用接口类型装实现类对象"**。对象是 Spring 创建的（`UserServiceImpl`），接口只是"引用类型"。

## 三、多态到底是什么（你忘记的那块）

多态一句话：**同一个方法名，同一个接口类型，但实际执行哪个实现，看运行时"装的是什么对象"。**

```java
// 假设有两个实现类
class UserServiceImpl implements UserService {
    public String getRole(Long id) { return "普通用户"; }
}
class AdminUserServiceImpl implements UserService {
    public String getRole(Long id) { return "管理员"; }
}

UserService a = new UserServiceImpl();      // 编译类型是接口，实际是普通实现
UserService b = new AdminUserServiceImpl(); // 实际是管理员实现

a.getRole(1);   // → "普通用户"
b.getRole(1);   // → "管理员"     ← 同一行代码，结果不同，这就是多态
```

重点：**多态不是"根据参数不同"**（那是**方法重载** overload，同名方法不同参数个数/类型）。多态是"**同一个方法签名，运行时按实际对象决定执行谁**"。方法重载是编译期决定的，多态是运行期决定的。

## 四、回到你项目，为什么这样设计就通顺了

- Controller 只依赖接口 `UserService`，**它根本不需要知道背后是哪个实现类**——它只关心"这个服务能提供 getRole、register 这些能力"。
- 将来你想换实现（比如把用户逻辑拆成普通版/会员版），写个新实现类，**Controller 一行都不用改**，Spring 注入换一下就行。
- 测试时 mock 也方便：`mock(UserService.class)`。

你项目里所有这类代码（`LaundryOrderService`、`LaundryOrderMapper`）全是同一套逻辑：**接口 = 契约（声明能力），实现类 = 具体干活的人，Spring = 组装工（谁实现了就装谁）。**

## 五、总结你要记的四句话

1. **接口不能创建对象**，只能当"类型"装实现类的对象——这就是多态的入口。
2. **多态 = 编译看类型，运行看对象**：变量声明成接口，实际对象是哪个实现类，方法就执行哪个实现类的方法。
3. **你这段代码是依赖注入**：对象是 Spring 造的，通过构造器传进来的，不是你自己 `new` 的。
4. **接口的用处**：① 声明"有什么能力"（契约）；② 作为多态的类型（装任意实现类）；③ 让调用方不依赖具体实现（面向接口编程）。

把"接口 = 类型 + 契约"、"对象 = 具体实现类"这两件事分开，接口就不再神秘了——**接口是"职位描述"，实现类是"来上班的那个人"，Spring 是 HR。**