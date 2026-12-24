# CampusShop（Java 版）项目概览

## 1. 项目整体用途与业务场景

### 1.1 项目定位

CampusShop 是一个校园商城教学项目，Java 版基于 Spring Boot（`pom.xml` 标注版本 3.5.16、Java 21），在同一应用中同时提供：

- 服务端渲染的网页端（登录、商品、购物车、订单等视图）。
- `/api` 前缀的 REST API（使用 OpenAPI/Swagger 注解描述接口）。
- 独立于 Spring 的领域/业务类（计价、优惠券、认证、下单、库存/支付/通知抽象）。

### 1.2 核心业务场景

- **账号与登录**：预置 `alice`、`bob`、`carol` 三个演示账号，密码均为 `123456`。网页端登录成功后把用户名保存到 `HttpSession`；REST API 登录成功后发放有效期 1 小时的 Bearer Token。
- **商品浏览**：查看商品列表、价格与库存。预置 `p1`～`p6` 六种商品及初始库存，其中 `p6` 库存为 0。
- **购物车**：查看购物车、加入商品（同一商品合并数量）、移除商品、计算商品原价小计。购物车按用户名保存在内存中。
- **下单**：
  - 网页端：对购物车整单结算，校验库存、整单计价、批量扣减库存、一次扣款；支付失败时恢复库存；成功后生成订单、清空购物车并发送通知。
  - REST API：按单个商品直接下单，经 `OrderService` 完成库存检查、扣库存、支付、生成订单号与发送通知，再由控制器保存订单记录。
- **订单查询**：网页端查看当前用户订单列表；REST API 查看当前用户订单列表与订单详情。
- **计价与优惠**：
  - 订单满减由 `PriceCalculator` 计算，网页端与 API 均通过 `Pricing` 调用。
  - 领域层另提供优惠券 `Coupon` 与 `CouponService`，用于判断可用性和计算抵扣后金额，但在 `campusshop.web` 中未发现调用点。
- **外部能力模拟**：
  - `FakePaymentGateway` 模拟支付，单笔金额超过 5000 元时返回失败。
  - `ConsoleNotificationSender` 模拟通知，将通知内容输出到控制台。

### 1.3 数据与运行特征

- `ShopStore` 是唯一的内存数据来源，保存用户、商品、库存、购物车和订单。
- 应用启动创建 `ShopStore` 时调用 `reset()` 恢复初始数据（包含演示账号、商品库存和订单 1001、1002），重启后数据重置。
- 金额统一使用 `BigDecimal`；日期时间使用 `LocalDate`、`LocalDateTime`、`Instant`。
- 网页端登录与 REST API 登录共用 `AuthService`，但认证状态分别由 Session 与 Token 维护。

## 2. 模块清单

### 2.1 包/目录职责

| 包/路径 | 职责 | 主要类型 |
|---|---|---|
| `campusshop` | 启动类、领域模型、业务接口与业务服务，不依赖 Spring 注解 | `CampusShopApplication`、`User`、`Product`、`Cart`、`CartItem`、`Order`、`OrderStatus`、`OrderResult`、`Coupon`、`CouponService`、`PriceCalculator`、`AuthService`、`OrderService`、`InventoryRepository`、`PaymentGateway`、`NotificationSender`、`Notification` |
| `campusshop.web` | Web 接入层、Spring 配置、内存存储、模拟适配器、Web 专用服务与 DTO | `ShopApiController`、`PageController`、`WebConfig`、`ShopConfig`、`ShopStore`、`Pricing`、`CheckoutService`、`OrderRecord`、`FakePaymentGateway`、`ConsoleNotificationSender`、`ApiDtos` |

### 2.2 根包 `campusshop` 主要类型

| 类型 | 形态 | 职责与关键点 |
|---|---|---|
| `CampusShopApplication` | 启动类 | `@SpringBootApplication`，`main` 方法启动 Spring Boot 应用 |
| `User` | `record` | 用户信息：`username`、`password`、`address`、`phone` |
| `Product` | `record` | 商品信息：`id`、`name`、`price` |
| `CartItem` | `record` | 购物车项：`productId`、`name`、`price`、`quantity`；提供 `getSubtotal()` 计算该项小计 |
| `Cart` | 类 | 购物车；按 `productId` 合并数量，支持 `add`、`remove`、`clear`、`getSubtotal`；`getItems()` 返回不可变视图 |
| `Order` | `record` | 单商品下单请求：`userId`、`productId`、`quantity`、`total` |
| `OrderStatus` | 枚举 | `SUCCESS`、`INSUFFICIENT_STOCK`、`PAYMENT_FAILED` |
| `OrderResult` | 类 | 下单结果：`status`、`orderId`、`message`，通过构造器创建并提供 getter |
| `Notification` | `record` | 通知内容：`userId`、`message` |
| `Coupon` | JavaBean 类 | 满减优惠券：`code`、`threshold`、`amount`、`expireDate`、`used`，含无参与全参构造器、getter/setter |
| `PriceCalculator` | 业务类 | `applyDiscount(total)`：订单满减计算 |
| `CouponService` | 业务类 | `isUsable(coupon, amount)` 判断优惠券是否可用；`apply(coupon, amount)` 返回抵扣后金额 |
| `AuthService` | 业务类 | 登录校验、Token 生成与校验、按用户名查找用户；常量 `TOKEN_LIFETIME_SECONDS = 3600`；使用 `ConcurrentHashMap` 保存 Token，内部私有 `TokenInfo` 记录用户名与过期时间 |
| `OrderService` | 业务类 | 单商品下单编排：检查库存、扣减库存、调用支付、生成订单号、发送通知；依赖 `PaymentGateway`、`InventoryRepository`、`NotificationSender` 三个接口；内部订单号从 `AtomicInteger(1002)` 递增 |
| `InventoryRepository` | 接口 | 库存仓库抽象：`getStock`、`deduct`、`restore` |
| `PaymentGateway` | 接口 | 支付网关抽象：`charge(userId, amount)` 返回是否成功 |
| `NotificationSender` | 接口 | 通知发送抽象：`send(notification)` |

### 2.3 Web 包 `campusshop.web` 主要类型

| 类型 | 形态/注解 | 职责与关键点 |
|---|---|---|
| `ShopApiController` | `@RestController`、`@RequestMapping("/api")` | REST API 入口；常量 `MAX_QUANTITY = 99`；提供登录、商品列表、购物车查看/加入/移除、直接下单、我的订单、订单详情；通过 `Authorization: Bearer <token>` 识别用户；使用 `@Operation` 标注接口摘要 |
| `PageController` | `@Controller` | 网页端入口；处理 `/`、`/logout`、`/products`、`/cart`、`/orders`；登录成功后把用户名写入 Session 属性 `user`（`SESSION_USER`），返回视图名 `login`、`products`、`cart`、`orders` |
| `WebConfig` | `@Configuration`、`WebMvcConfigurer` | 注册拦截器，拦截 `/products`、`/cart`、`/orders`；Session 中无登录用户时重定向到 `/` |
| `ShopConfig` | `@Configuration` | 通过 `@Bean` 把 `PriceCalculator`、`AuthService`、`OrderService` 注册为 Spring Bean，业务类本身不依赖 Spring 注解 |
| `ShopStore` | `@Component`、实现 `InventoryRepository` | 内存演示数据仓库：维护用户、商品、库存、购物车、订单；`reset()` 恢复初始数据；提供商品查询、购物车获取、订单新增/查询/按用户查询、库存查询/扣减/恢复；可变操作使用 `synchronized` |
| `Pricing` | `@Component` | 封装 `PriceCalculator`，提供 `totalFor(user, subtotal)` 计算用户应付金额 |
| `CheckoutService` | `@Component` | 网页购物车整单结算；内部 `Result(order, error)` 记录结算结果；库存不足/支付失败返回错误信息；成功后保存订单、清空购物车、发送通知；内部订单号从 `AtomicInteger(5001)` 递增；直接依赖 `ShopStore`、`Pricing`、`FakePaymentGateway`、`ConsoleNotificationSender` |
| `OrderRecord` | `record` | 已生成订单：`id`、`user`、`items`、`total`、`address`、`phone`、`createdAt` |
| `FakePaymentGateway` | `@Component`、实现 `PaymentGateway` | 模拟支付；常量 `LIMIT = 5000`，金额不超过 5000 时成功 |
| `ConsoleNotificationSender` | `@Component`、实现 `NotificationSender` | 模拟通知，向标准输出打印 `[通知] 用户: 内容` |
| `ApiDtos` | `final` 工具容器类（私有构造器） | 集中定义 REST 请求/响应 `record`：`LoginRequest`、`LoginResponse`、`ErrorResponse`、`ProductDto`、`CartItemRequest`、`CartDto`、`CreateOrderRequest`、`OrderDto`；`OrderDto.of(OrderRecord)` 负责从订单记录转换 |

### 2.4 模块间调用方式

- 根包业务类通过构造器注入依赖，不引用 Spring 类型；Spring 装配集中在 `campusshop.web` 的 `ShopConfig` 以及各 `@Component` 适配器。
- 接口与实现的对应关系：
  - `InventoryRepository` → `ShopStore`（同时承担内存数据仓库职责）。
  - `PaymentGateway` → `FakePaymentGateway`。
  - `NotificationSender` → `ConsoleNotificationSender`。
- `OrderService` 由 `ShopConfig` 手工创建，注入 `FakePaymentGateway`、`ShopStore`、`ConsoleNotificationSender`。
- `Pricing` 注入 `PriceCalculator`；`ShopApiController` 与 `PageController` 都注入 `Pricing`。
- `CheckoutService` 直接注入具体类 `ShopStore`、`FakePaymentGateway`、`ConsoleNotificationSender`，而非通过接口调用。
- 调用关系概览：

```text
浏览器 / HTTP 客户端
├─ 网页请求
│  └─ WebConfig 拦截器 → PageController
│                       ├─ AuthService（登录校验、查找用户）
│                       ├─ ShopStore（商品、购物车、订单、库存）
│                       ├─ Pricing → PriceCalculator（应付金额）
│                       └─ CheckoutService → ShopStore / Pricing / FakePaymentGateway / ConsoleNotificationSender
│                       └─ 返回视图名：login / products / cart / orders
└─ REST 请求
   └─ ShopApiController
      ├─ AuthService（登录、Bearer Token 校验、查找用户）
      ├─ ShopStore（商品、购物车、订单、库存）
      ├─ Pricing → PriceCalculator（应付金额）
      └─ OrderService → InventoryRepository(ShopStore) / PaymentGateway(FakePaymentGateway) / NotificationSender(ConsoleNotificationSender)
```

### 2.5 数据流向与转换链路

#### 2.5.1 REST API 数据流

- **登录**：`LoginRequest` → `AuthService.login` 校验用户名（去除前后空格）与密码 → 成功返回 `LoginResponse(token, expiresIn)`；失败返回 401 与 `ErrorResponse`。
- **鉴权**：控制器私有方法 `currentUser` 从 `Authorization` 请求头取出 Bearer Token，经 `AuthService.validate` 得到用户名，再经 `AuthService.findUser` 得到 `User`。
- **商品列表**：`ShopStore.getProducts()` → 遍历商品并读取 `ShopStore.getStock` → 映射为 `ProductDto` 列表。
- **购物车**：
  - 查看：`ShopStore.getCart(username)` → `Cart` → 组装 `CartDto`，包含购物车项副本、原价小计 `subtotal` 与 `Pricing.totalFor` 计算的 `total`。
  - 加入：`CartItemRequest` → 数量与商品校验 → `Cart.add(product, quantity)`。
  - 移除：路径参数 `productId` → `Cart.remove(productId)`。
- **直接下单**：
  1. `CreateOrderRequest` → 登录用户与参数校验 → `ShopStore.findProduct` 得到 `Product`。
  2. 计算小计 `price × quantity`，经 `Pricing.totalFor` 得到应付金额 `total`。
  3. 构造 `Order(username, productId, quantity, total)` 调用 `OrderService.placeOrder`。
  4. `OrderResult` 状态映射 HTTP 响应：库存不足 → 409；支付失败 → 402；成功 → 控制器构造 `OrderRecord` 并调用 `ShopStore.addOrder`，返回 201、`Location: /api/orders/{id}` 与 `OrderDto.of(record)`。
- **订单查询**：`ShopStore.ordersOf(username)` / `ShopStore.findOrder(id)` → `OrderRecord` → `OrderDto.of`。

#### 2.5.2 网页端数据流

- **登录**：表单参数 `username`、`password` → `AuthService.login` 判断是否成功 → 成功则把 `username.trim()` 写入 Session 属性 `user` 并重定向 `/products`；失败返回 `login` 视图并附带 `username`、`error`。
- **会话鉴权**：`WebConfig` 拦截器检查 Session 中是否存在 `user` 属性；`PageController.currentUser` 再通过 `AuthService.findUser` 还原 `User`。
- **商品与加购**：`PageController.products` 把 `ShopStore.getProducts()` 与 `ShopStore` 本体放入 Model；`POST /products` 校验数量后调用 `Cart.add`，把提示信息放入 Model 并重新渲染商品页。
- **购物车与结算**：`GET /cart` 把 `Cart` 与 `Pricing.totalFor` 结果放入 Model；`POST /cart` 调用 `CheckoutService.checkout(user)`，将返回的 `Result.order`、`Result.error` 放入 Model，并重新渲染购物车页。
- **网页结算内部流程**：`ShopStore.getCart` → 空车校验 → 逐项库存校验 → `Pricing.totalFor` 计算整单应付 → 逐项 `ShopStore.deduct` → `FakePaymentGateway.charge` → 成功则构造 `OrderRecord`、`ShopStore.addOrder`、`cart.clear()`、发送通知；支付失败则逐项 `ShopStore.restore`。
- **订单列表**：`ShopStore.ordersOf(username)` 放入 Model，渲染 `orders` 视图。

#### 2.5.3 数据存储与对象转换特征

- 数据存储全部通过 `ShopStore` 内存集合完成：`List<User>`、`List<Product>`、`Map<String, Integer> stock`、`Map<String, Cart> carts`、`Map<Integer, OrderRecord> orders`；代码中未出现数据库、Mapper 或持久化框架。
- REST 层使用 `ApiDtos` 中的 `record` 作为请求/响应对象；`CartDto` 与 `OrderDto` 直接复用领域对象 `CartItem` 作为列表元素。
- 网页层不经过 DTO，直接把领域对象/记录（`Product`、`Cart`、`OrderRecord`、`User` 等）与计算结果放入 Model 或返回给视图。
- 领域层 `Order` 只描述单个商品的下单请求；网页多商品订单使用 `OrderRecord`（内含 `List<CartItem>`）。

## 3. 自定义规范

### 3.1 命名习惯

- **包名**：全小写；根包 `campusshop` 放业务模型与核心服务，子包仅见 `campusshop.web`。
- **类名**：大驼峰；名词或名词短语。
  - 领域数据对象使用单数名词：`User`、`Product`、`Cart`、`CartItem`、`Coupon`、`Order`、`Notification`。
  - 服务/业务类以 `Service` 结尾：`AuthService`、`OrderService`、`CouponService`、`CheckoutService`。
  - 控制器以 `Controller` 结尾并按入口形态区分：`ShopApiController`、`PageController`。
  - 配置类以 `Config` 结尾：`ShopConfig`、`WebConfig`。
  - 接口以角色/能力命名：`InventoryRepository`、`PaymentGateway`、`NotificationSender`。
  - 模拟实现以 `Fake` / `Console` 前缀标识：`FakePaymentGateway`、`ConsoleNotificationSender`。
  - Web DTO 使用 `Request`、`Response`、`Dto` 后缀，并集中放在 `ApiDtos` 中。
- **方法名**：小驼峰，动词或动词短语。查询类为 `getXxx` / `findXxx` / `isXxx`；业务动作为 `add`、`remove`、`clear`、`deduct`、`restore`、`placeOrder`、`checkout`、`login`、`validate`、`charge`、`send`、`applyDiscount`、`apply`、`totalFor`；转换工厂为 `of`。
- **字段与常量**：
  - 实例字段小驼峰，依赖字段通常为 `private final`。
  - 常量使用全大写下划线：`TOKEN_LIFETIME_SECONDS`、`MAX_QUANTITY`、`LIMIT`、`SESSION_USER`、`NEXT_ORDER_ID`。
- **嵌套类型**：仅局部使用或与主类强相关时使用嵌套 `record`/类，如 `AuthService.TokenInfo`、`CheckoutService.Result`、`ApiDtos.*`。
- **注释**：类与方法使用中文 Javadoc（`/** ... */`）说明业务含义、规则来源或容器行为；控制器接口使用中文 `@Operation(summary = "...")`。

### 3.2 分层与组织约定

- **业务核心与 Web 分离**：`campusshop` 根包中的业务类不使用 Spring 注解；`campusshop.web` 负责 Spring 注解、Bean 注册、Web 入口、内存存储与模拟适配器。
- **依赖注入**：业务类采用构造器注入；Web 组件采用 Spring 构造器注入；Bean 装配通过 `@Component` 与 `ShopConfig` 的 `@Bean` 方法完成。
- **控制器分工**：REST API 统一在 `@RestController` + `@RequestMapping("/api")` 下按资源路径组织；页面控制器用 `@Controller` 返回视图名。
- **领域模型形态**：简单不可变数据结构优先使用 Java `record`（`User`、`Product`、`CartItem`、`Order`、`Notification`、`OrderRecord`、`Result`、`ApiDtos` 内部类型）；有可变状态或集合行为的对象使用普通类（`Cart`、`Coupon`、`OrderResult`）。
- **仓库抽象**：库存能力由根包接口 `InventoryRepository` 定义，Web 包的内存仓库 `ShopStore` 实现；未看到 Mapper/Repository 的数据库实现。
- **金额处理**：统一使用 `BigDecimal`，初始金额以字符串构造保证精度；未使用 `double`/`float`。
- **状态表达**：下单状态通过枚举 `OrderStatus` 与 `OrderResult` 表达；网页结算通过 `CheckoutService.Result` 表达成功订单或错误文本。

### 3.3 异常处理与返回约定

- **自定义异常**：Java 源码中未定义业务异常类，也未使用异常表达库存不足、支付失败等业务结果。
- **全局异常处理**：未发现 `@ControllerAdvice`、`@ExceptionHandler` 或全局异常处理器；控制器对参数和资源有效性进行内联判断。
- **业务结果对象**：
  - `OrderService.placeOrder` 返回 `OrderResult`，携带 `OrderStatus`、`orderId`、`message`。
  - `CheckoutService.checkout` 返回 `Result`，成功时 `order != null`，失败时 `error` 为原因。
- **通知失败处理**：`OrderService` 与 `CheckoutService` 均用 `try/catch (RuntimeException)` 包裹通知发送，捕获后向 `System.err` 打印信息，不改变订单成功结果。
- **REST 错误响应**：
  - 校验失败：400 + `ErrorResponse(error)`。
  - 未认证：登录接口返回 401 + `ErrorResponse`；其他受保护接口由 `unauthorized()` 返回 401 空响应体。
  - 商品/订单不存在：404 + `ErrorResponse`。
  - 库存不足：409 + `ErrorResponse`。
  - 支付失败：402 + `ErrorResponse`。
- **网页错误呈现**：通过 Model 属性 `error` 或 `message` 携带中文提示并重新渲染页面；未登录访问受保护页面由拦截器重定向到 `/`。

### 3.4 统一返回体约定

- REST API 没有单一的通用响应包装类，不同接口直接返回各自的 DTO、列表或 `ResponseEntity`：
  - 登录成功：`LoginResponse`（`token`、`expiresIn`）。
  - 商品列表：`List<ProductDto>`。
  - 购物车：`CartDto`（`items`、`subtotal`、`total`）。
  - 订单：`OrderDto` 或 `List<OrderDto>`。
  - 失败：`ErrorResponse`，字段名为 `error`。
  - 无内容操作（加购、移除）：204 No Content。
  - 创建订单成功：201 Created，并设置 `Location` 头。
- 网页端使用 Spring MVC 视图名 + `Model` 属性传递数据，没有统一 JSON 返回体。

### 3.5 日志与输出规范

- Java 源码中未使用日志框架（无 `Logger`、SLF4J 等），也未看到日志级别、日志文件或统一日志格式定义。
- `ConsoleNotificationSender` 使用 `System.out.println` 输出模拟通知，格式为 `[通知] <userId>: <message>`。
- 通知发送失败信息使用 `System.err.println` 输出：
  - `OrderService` 输出包含订单号的失败提示。
  - `CheckoutService` 输出不包含订单号的失败提示。

### 3.6 参数校验、认证与配置约定

- **参数校验**：使用控制器内手工条件判断；数量上限统一引用 `ShopApiController.MAX_QUANTITY`（99）。
- **REST 认证**：请求头 `Authorization` 前缀匹配 `Bearer ` 时不区分大小写，取剩余部分并 `trim` 后交给 `AuthService.validate`；Token 以 URL-safe Base64 无填充字符串返回；有效期常量 3600 秒。
- **网页认证**：Session 属性键为 `user`，值为去除前后空格后的用户名；`/logout` 通过 `session.invalidate()` 注销。
- **配置方式**：Spring 读取的 Bean 装配通过注解与 `ShopConfig` 完成；页面与 API 共享 `ShopStore`、`AuthService`、`Pricing` Bean。

## 4. 风险/疑问清单

> 以下事项无法仅凭 `java/src/main/java` 代码确认，或代码现状与仓库 `docs/requirements.md` 的描述存在差异，逐条标记【待确认】。

1. **优惠券功能的接入范围【待确认】**：`Coupon` 与 `CouponService` 仅存在于根包，未在 `campusshop.web` 中被引用、未注册为 Bean，也没有对应的 REST 接口或页面入口；无法从 Java 源码确认优惠券功能是否只用于领域层/单元测试，还是后续接入 Web 层。
2. **订单满减边界条件【待确认】**：`PriceCalculator.applyDiscount` 使用“总金额大于 100 才减 10”，而 `docs/requirements.md` 第 2.1 节写为“金额 ≥ 100 时减 10”；两处对边界值的描述不一致，无法从代码确认以哪一方为准。
3. **优惠券有效期边界【待确认】**：`CouponService.isUsable` 在“今天不早于截止日”时返回不可用（即截止日当天不可用），而 `docs/requirements.md` 第 3.1 节写为“截止日当天仍可用”；实际期望规则【待确认】。
4. **支付失败后的库存恢复范围【待确认】**：`OrderService.placeOrder` 扣减库存后若支付失败，直接返回 `PAYMENT_FAILED`，未调用 `InventoryRepository.restore`；网页结算路径 `CheckoutService` 会调用 `restore`；`docs/requirements.md` 第 4.3 节描述为支付失败时恢复库存。`OrderService` 路径是否也需要恢复、是否属于教学项目预设差异【待确认】。
5. **订单详情的数据归属校验【待确认】**：`GET /api/orders/{id}` 只校验 Token 是否有效，未比较订单的 `user` 与当前用户，且返回的 `OrderDto` 包含 `address`、`phone`；`docs/requirements.md` 第 4.7 节描述“用户只能查看自己的订单，查看他人订单返回 403 或 404”。该规则是否应在控制器层实现、当前是否为已知未实现项【待确认】。
6. **REST 直接下单的数量校验边界【待确认】**：`POST /api/orders` 仅拒绝 `quantity == 0` 或 `quantity > 99`，未显式拒绝负数；`POST /api/cart/items` 拒绝 `quantity <= 0` 或 `> 99`；网页加购拒绝 `< 1` 或 `> 99`。`docs/requirements.md` 第 4.6 节要求购买数量为 1～99；负数输入应如何处理、校验职责归属何处【待确认】。
7. **订单号生成与展示规则【待确认】**：`OrderService` 使用独立序列从 `AtomicInteger(1002)` 递增（首个订单号为 1003），`CheckoutService` 使用独立序列从 `AtomicInteger(5001)` 递增（首个订单号为 5002），初始数据包含 1001、1002；两条下单路径的序号体系不同。`docs/requirements.md` 第 4.9 节提到网页订单号显示为 `CS` 加数字，但 Java 源码中仅有整型订单号，前缀展示逻辑是否位于模板或其他配置中【待确认】。
8. **两条下单路径的业务规则一致性【待确认】**：REST 直接下单走 `OrderService` 后由 `ShopApiController` 保存 `OrderRecord`，网页下单走 `CheckoutService` 并在内部保存订单；两者在通知文案、库存恢复、订单号序列、数据快照方式上不同。无法从代码确认两套流程是否应保持一致，或分别对应不同业务场景。
9. **登录参数缺失与空值处理【待确认】**：`LoginRequest` 与网页登录参数均未使用 Bean Validation；`AuthService.login` 直接对 `username` 调用 `trim()`，`PageController` 与 `ShopApiController` 未在调用前判空。`docs/requirements.md` 第 1.3 节提到用户名和密码必填、缺少任一项时 API 返回 400；空值场景在当前源码中的预期处理方式以及是否存在外部异常处理配置【待确认】。
10. **网页 Session 与 Token 有效期的关系【待确认】**：网页登录调用 `AuthService.login` 后只判断是否成功，丢弃返回的 Token 并把用户名写入 Session；后续拦截器只判断 Session 属性是否存在，不校验 Token 或 1 小时有效期。网页 Session 是否应受 Token 过期时间约束、Session 超时配置在哪里定义【待确认】。
11. **并发与原子性保障【待确认】**：`ShopStore` 的单个方法使用 `synchronized`，但 `CheckoutService.checkout` 的多步操作（检查库存、扣减、扣款、失败恢复、保存订单）、`Cart` 的读写以及 `OrderService` 的库存检查与扣减均未在源码中表现为整体同步或事务；是否存在并发下单场景及一致性要求【待确认】。
12. **数据持久化与真实外部服务【待确认】**：`ShopStore` 明确为内存演示数据、重启即重置；支付与通知分别由 `FakePaymentGateway`、`ConsoleNotificationSender` 模拟。Java 源码中未出现数据库表结构、持久化实现或真实支付/通知服务调用；项目是否存在其他持久化或外部服务配置【待确认】。
13. **用户差异化定价意图【待确认】**：`Pricing.totalFor(User user, BigDecimal subtotal)` 接收 `User` 参数但未使用，仅调用 `PriceCalculator.applyDiscount(subtotal)`；该参数是否为预留的按用户定价能力，无法从当前代码确认。
14. **过期 Token 清理策略【待确认】**：`AuthService.validate` 仅判断过期时间并返回 `null`，未从 `tokens` 映射中移除过期条目；是否存在定期清理或容量控制机制【待确认】。
15. **模板层与展示规则【待确认】**：`PageController` 仅返回视图名 `login`、`products`、`cart`、`orders`；购物车为空的按钮状态、网页订单号 `CS` 前缀、页面提示样式等规则是否在模板/静态资源中实现，未包含在 `java/src/main/java` 阅读范围内，无法确认。
16. **日志与全局异常规范【待确认】**：Java 源码中未发现日志框架使用、日志配置或全局异常处理类，仅见 `System.out`/`System.err` 输出；项目是否在其他配置文件中约定日志或异常处理规范【待确认】。
