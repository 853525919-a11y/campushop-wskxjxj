# CampusShop 缺陷报告

## 缺陷汇总

| 编号 | 标题 | 等级 | 关联需求 | 状态 |
|---|---|---|---|---|
| BUG-001 | 满减临界金额 100.00 元未按规则减免 10 元 | 严重 | §2.1 订单金额满 100 元（金额 ≥ 100）时减 10 元 | 新建 |
| BUG-002 | 优惠券截止日当天被判定为不可用 | 严重 | §3.1 未过期：今天不晚于有效期截止日（截止日当天仍可用） | 新建 |
| BUG-003 | 支付失败后未恢复库存 | 严重 | §4.3 调用支付：失败 → 恢复库存，返回“支付失败” | 新建 |

## 缺陷详情

### BUG-001：满减临界金额 100.00 元未按规则减免 10 元

| 字段 | 内容 |
|---|---|
| 缺陷编号 | BUG-001 |
| 缺陷标题 | 满减临界金额 100.00 元未按规则减免 10 元 |
| 严重等级 | 严重 |
| 优先级 | P1 |
| 所属模块 | `campusshop.PriceCalculator#applyDiscount` |
| 关联需求条款 | §2.1：“订单金额满 100 元（金额 ≥ 100）时减 10 元。” |
| 测试环境 | JDK 23.0.1（Oracle Corporation，23.0.1+11-39）/ Apache Maven 3.9.16（通过 `mvnw.cmd` 调用，maven-surefire-plugin 3.5.6）/ Windows 11（10.0.26300.0，amd64） |
| 前置条件 | 已创建 `PriceCalculator` 实例；执行 `campusshop.PriceCalculatorTest` 参数化测试第 4 组用例。 |
| 复现步骤 | 1. 在 `java` 目录执行 `.\mvnw.cmd -Dtest=PriceCalculatorTest test`。<br>2. 参数化测试第 4 组以原价 `100.00` 调用 `PriceCalculator.applyDiscount(new BigDecimal("100.00"))`。<br>3. 按需求 §2.1 断言返回金额与 `90.00` 数值相等。 |
| 实际结果 | 返回 `100.00`，未减 10 元；断言失败。 |
| 期望结果 | 返回 `90.00`（原价 `100.00` ≥ 100，`100.00 − 10.00 = 90.00`）。 |
| 失败证据 | 测试汇总：`Tests run: 6, Failures: 1, Errors: 0, Skipped: 0`<br>失败用例：`campusshop.PriceCalculatorTest.applyDiscount_validTotal_returnsExpectedAmount(String, String)[4]`<br>断言信息与关键堆栈见下方。 |
| 复现概率 | 100% |
| 备注 | 同一参数化测试共 6 组，仅第 4 组（原价 `100.00`）失败，其余 5 组（`0.00`、`50.00`、`99.99`、`100.01`、`120.00`）通过。除已测试用例外的影响范围，以及严重等级、优先级的最终认定标准【待确认】。 |

失败证据原文：

```text
campusshop.PriceCalculatorTest.applyDiscount_validTotal_returnsExpectedAmount(String, String)[4] -- Time elapsed: 0.013 s <<< FAILURE!
org.opentest4j.AssertionFailedError: 

expected: 90.00
 but was: 100.00
	at campusshop.PriceCalculatorTest.applyDiscount_validTotal_returnsExpectedAmount(PriceCalculatorTest.java:26)
	at java.base/java.lang.reflect.Method.invoke(Method.java:580)
```

### BUG-002：优惠券截止日当天被判定为不可用

| 字段 | 内容 |
|---|---|
| 缺陷编号 | BUG-002 |
| 缺陷标题 | 优惠券截止日当天被判定为不可用 |
| 严重等级 | 严重 |
| 优先级 | P1 |
| 所属模块 | `campusshop.CouponService#isUsable` |
| 关联需求条款 | §3.1 第 1 条：“未过期：今天不晚于有效期截止日（截止日当天仍可用）；” |
| 测试环境 | JDK 23.0.1（Oracle Corporation，23.0.1+11-39）/ Apache Maven 3.9.16（通过 `mvnw.cmd` 调用，maven-surefire-plugin 3.5.6）/ Windows 11（10.0.26300.0，amd64） |
| 前置条件 | 已创建 `CouponService` 实例；测试运行时 `LocalDate.now()` 为 `2026-12-24`；构造优惠券：截止日期 `2026-12-24`（运行当天）、门槛 `100.00`、面额 `10.00`、未使用；执行 `campusshop.CouponServiceTest` 参数化测试第 2 组用例。 |
| 复现步骤 | 1. 在 `java` 目录执行 `.\mvnw.cmd test`。<br>2. 以运行当天 `T = 2026-12-24` 为当前日期，构造截止日期为 `T`（`2026-12-24`）、门槛 `100.00`、面额 `10.00`、未使用的优惠券 `Coupon`。<br>3. 以订单金额 `100.00` 调用 `CouponService.isUsable(coupon, new BigDecimal("100.00"))`，按需求 §3.1 断言返回 `true`。 |
| 实际结果 | 返回 `false`，判定优惠券不可用；断言失败。 |
| 期望结果 | 返回 `true`（当前日期 `2026-12-24` 不晚于截止日期 `2026-12-24`，未过期且截止日当天仍可用；订单金额 `100.00` ≥ 门槛 `100.00`；未使用；三个条件均满足 → 可用）。 |
| 失败证据 | 测试汇总：`Tests run: 27, Failures: 1, Errors: 0, Skipped: 0`；其中 `CouponServiceTest`：`Tests run: 15, Failures: 1, Errors: 0, Skipped: 0`<br>失败用例：`campusshop.CouponServiceTest.isUsable_legalInput_returnsExpectedResult(int, String, String, String, boolean, boolean)[2]`<br>断言信息与关键堆栈见下方。 |
| 复现概率 | 100% |
| 备注 | 同一参数化测试共 15 组，仅第 2 组（截止日偏移 0 天、订单金额 `100.00`、门槛 `100.00`、未使用）失败，其余 14 组通过。除已测试用例外的影响范围，以及严重等级、优先级的最终认定标准【待确认】。 |

失败证据原文：

```text
campusshop.CouponServiceTest.isUsable_legalInput_returnsExpectedResult(int, String, String, String, boolean, boolean)[2] -- Time elapsed: 0.027 s <<< FAILURE!
org.opentest4j.AssertionFailedError: 截止日=2026-12-24, 今天=2026-12-24, 金额=100.00, 门槛=100.00, 已使用=false ==> expected: <true> but was: <false>
	at org.junit.jupiter.api.AssertionFailureBuilder.build(AssertionFailureBuilder.java:151)
	at org.junit.jupiter.api.AssertionFailureBuilder.buildAndThrow(AssertionFailureBuilder.java:132)
	at org.junit.jupiter.api.AssertEquals.failNotEqual(AssertEquals.java:197)
	at org.junit.jupiter.api.AssertEquals.assertEquals(AssertEquals.java:188)
	at org.junit.jupiter.api.Assertions.assertEquals(Assertions.java:1167)
	at campusshop.CouponServiceTest.isUsable_legalInput_returnsExpectedResult(CouponServiceTest.java:50)
	at java.base/java.lang.reflect.Method.invoke(Method.java:580)
```

### BUG-003：支付失败后未恢复库存

| 字段 | 内容 |
|---|---|
| 缺陷编号 | BUG-003 |
| 缺陷标题 | 支付失败后未恢复库存 |
| 严重等级 | 严重 |
| 优先级 | P1 |
| 所属模块 | `campusshop.OrderService#placeOrder` |
| 关联需求条款 | §4.3：“调用支付：失败 → 恢复库存，返回‘支付失败’。” |
| 测试环境 | JDK 23.0.1（Oracle Corporation，23.0.1+11-39）/ Apache Maven 3.9.16（通过 `mvnw.cmd` 调用，maven-surefire-plugin 3.5.6）/ Windows 11（10.0.26300.0，amd64） |
| 前置条件 | 已创建 `OrderService` 实例，注入可控支付替身、内存库存替身与通知替身；构造订单：buyCount 为 `2`、初始库存为 `5`、订单金额为 `5000.01`；执行 `campusshop.OrderServiceTest` 参数化测试第 11 组用例。 |
| 复现步骤 | 1. 在 `java` 目录执行 `.\mvnw.cmd clean test -Dtest=OrderServiceTest`。<br>2. 以 buyCount=`2`、初始库存=`5`、订单金额=`5000.01` 构造订单并调用 `OrderService.placeOrder(order)`。<br>3. 按需求 §4.8，`5000.01` 超过 `5000.00` 触发支付失败；按需求 §4.3 断言最终库存恢复为初始库存 `5`。 |
| 实际结果 | 最终库存为 `3`（初始库存 `5` 扣减 `2` 后未恢复）；断言失败。 |
| 期望结果 | 最终库存为 `5`（初始库存 `5` − buyCount `2` + 恢复库存 `2` = `5`）。 |
| 失败证据 | 测试汇总：`Tests run: 12, Failures: 1, Errors: 0, Skipped: 0`<br>失败用例：`campusshop.OrderServiceTest.placeOrder_validBusinessScenario_returnsExpectedResult(int, int, String, String, String, String, int)[11]`<br>断言信息与关键堆栈见下方。 |
| 复现概率 | 100% |
| 备注 | 同一参数化测试共 12 组，仅第 11 组（buyCount `2`、初始库存 `5`、订单金额 `5000.01`、通知模式 `NONE`）失败，其余 11 组通过。除已测试用例外的影响范围，以及严重等级、优先级的最终认定标准【待确认】。 |

失败证据原文：

```text
campusshop.OrderServiceTest.placeOrder_validBusinessScenario_returnsExpectedResult(int, int, String, String, String, String, int)[11] -- Time elapsed: 0.013 s <<< FAILURE!
org.opentest4j.AssertionFailedError: expected: <5> but was: <3>
	at org.junit.jupiter.api.AssertionFailureBuilder.build(AssertionFailureBuilder.java:151)
	at org.junit.jupiter.api.AssertionFailureBuilder.buildAndThrow(AssertionFailureBuilder.java:132)
	at org.junit.jupiter.api.AssertEquals.failNotEqual(AssertEquals.java:197)
	at org.junit.jupiter.api.AssertEquals.assertEquals(AssertEquals.java:150)
	at org.junit.jupiter.api.AssertEquals.assertEquals(AssertEquals.java:145)
	at org.junit.jupiter.api.Assertions.assertEquals(Assertions.java:531)
	at campusshop.OrderServiceTest.placeOrder_validBusinessScenario_returnsExpectedResult(OrderServiceTest.java:59)
	at java.base/java.lang.reflect.Method.invoke(Method.java:580)
```

---

## 订单 API 集成测试缺陷（OrderApiTest）

| 编号 | 测试方法 | 严重程度 | 期望 | 实际 | 影响 |
|---|---|---|---|---|---|
| D-001 | createOrder_quantityNegative_returns400WithoutSideEffects | 高 | 400，库存不变且不创建订单 | 201，库存 100→101，生成数量 -1、金额 -50.00 的订单 | 资损风险 |
| D-002 | getOrderById_otherUsersOrder_returns403Or404AndDoesNotLeakBobData | 高 | 403 或 404，响应体不含他人地址、电话 | 200，响应体泄露 bob 的地址和电话 | 信息安全 |
| D-003 | createOrder_missingProductId_returns400 | 低 | 400 | 404（商品不存在） | 错误码语义 |
| D-004 | createOrder_invalidQuantityType_returns400(String)[1] | 中 | 400（数量必须为整数） | 201（1.5 被 Jackson 截断为 1 并下单成功） | 输入校验缺失，需求不符 |

说明：`docs/requirements.md` §4.6 已明确要求“购买数量必须是 1～99 的整数，否则拒绝下单（API 返回 400）”，因此 `quantity=1.5` 场景保留失败、不调整期望值。

### D-002：越权访问泄露他人订单信息（缺陷 7）

| 字段 | 内容 |
|---|---|
| 缺陷编号 | D-002 |
| 缺陷标题 | 越权访问泄露他人订单信息（缺陷 7） |
| 严重等级 | 高 |
| 优先级 | 【待确认】 |
| 所属模块 | 订单详情接口 `GET /api/orders/{id}` |
| 关联需求条款 | `docs/requirements.md` §4.7：“用户只能查看自己的订单。查看他人的订单时，API 返回 403 或 404，不得泄露他人的地址和电话。” |
| 测试环境 | JDK 23.0.1 / Spring Boot 3.5.16 / maven-surefire-plugin 3.5.6（通过 `.\mvnw.cmd` 调用）；操作系统版本等其余环境信息【待确认】 |
| 前置条件 | 执行 `OrderApiTest` 前重置 `ShopStore`；`bob` 通过 `loginAs("bob", "123456")` 获取 Token，调用 `POST /api/orders` 创建商品 `p1` 数量 `1` 的订单，响应状态码 `201`，响应体中的订单 `id` 为 `1003`、`user` 为 `bob`；`alice` 通过 `loginAs("alice", "123456")` 获取自己的 Token。 |
| 复现步骤 | 1. 在 `java` 目录执行 `.\mvnw.cmd test "-Dtest=OrderApiTest#getOrderById_otherUsersOrder_returns403Or404AndDoesNotLeakBobData"`。<br>2. `bob` 登录后创建订单并动态提取订单 id。<br>3. `alice` 使用自己的 Token 请求 `GET /api/orders/{bob的订单id}`。<br>4. 按需求 §4.7 断言状态码为 `403` 或 `404`，并断言响应体不包含 `bob` 的地址、电话和订单明细。 |
| 实际结果 | 返回状态码 `200`；响应体包含 `bob` 的地址 `学生公寓 5 栋 117`、电话 `13800000002` 以及订单明细 `items`（商品 `p1`、名称 `笔记本`、数量 `1`、金额 `50.00`）。AssertJ 共报告 6 项断言失败。 |
| 期望结果 | 返回状态码 `403` 或 `404`；响应体不包含 `bob` 的地址 `学生公寓 5 栋 117`、电话 `13800000002`，且不包含 `bob` 的订单明细（`items`、`productId` 为 `p1`、商品名 `笔记本`）。 |
| 失败证据 | 测试汇总：`Tests run: 1, Failures: 1, Errors: 0, Skipped: 0, Time elapsed: 9.175 s`<br>失败用例：`campusshop.OrderApiTest.getOrderById_otherUsersOrder_returns403Or404AndDoesNotLeakBobData`<br>异常：`org.assertj.core.error.AssertJMultipleFailuresError: Multiple Failures (6 failures)`<br>断言信息与关键堆栈见下方。 |
| 复现概率 | 本次定向执行 1 次，失败 1 次；长期复现概率【待确认】 |
| 备注 | 本次缺陷记录对应汇总表中的 D-002；该用例保留失败且未使用 `@Disabled`。除本次测试覆盖范围外的影响范围【待确认】。 |

失败证据原文：

```text
Tests run: 1, Failures: 1, Errors: 0, Skipped: 0, Time elapsed: 9.175 s <<< FAILURE! -- in campusshop.OrderApiTest
campusshop.OrderApiTest.getOrderById_otherUsersOrder_returns403Or404AndDoesNotLeakBobData -- Time elapsed: 3.101 s <<< FAILURE!
org.assertj.core.error.AssertJMultipleFailuresError: 

Multiple Failures (6 failures)
-- failure 1 --
[需求 4.7：查看他人订单应返回 403 或 404] 
Expecting actual:
  200
to be in:
  [403, 404]
at OrderApiTest.lambda$3(OrderApiTest.java:619)
-- failure 2 --
[不得泄露 bob 的地址] 
Expecting actual:
  "{"id":1003,"user":"bob","items":[{"productId":"p1","name":"笔记本","price":50.00,"quantity":1,"subtotal":50.00}],"total":50.00,"address":"学生公寓 5 栋 117","phone":"13800000002","createdAt":"2026-12-25T01:23:20.8961318"}"
not to contain:
  "学生公寓 5 栋 117"
at OrderApiTest.lambda$3(OrderApiTest.java:622)
-- failure 3 --
[不得泄露 bob 的电话] 
Expecting actual:
  "{"id":1003,"user":"bob","items":[{"productId":"p1","name":"笔记本","price":50.00,"quantity":1,"subtotal":50.00}],"total":50.00,"address":"学生公寓 5 栋 117","phone":"13800000002","createdAt":"2026-12-25T01:23:20.8961318"}"
not to contain:
  "13800000002"
at OrderApiTest.lambda$3(OrderApiTest.java:625)
-- failure 4 --
[不得泄露 bob 的订单明细] 
Expecting actual:
  "{"id":1003,"user":"bob","items":[{"productId":"p1","name":"笔记本","price":50.00,"quantity":1,"subtotal":50.00}],"total":50.00,"address":"学生公寓 5 栋 117","phone":"13800000002","createdAt":"2026-12-25T01:23:20.8961318"}"
not to contain:
  ""items""
at OrderApiTest.lambda$3(OrderApiTest.java:628)
-- failure 5 --
[不得泄露 bob 的订单明细] 
Expecting actual:
  "{"id":1003,"user":"bob","items":[{"productId":"p1","name":"笔记本","price":50.00,"quantity":1,"subtotal":50.00}],"total":50.00,"address":"学生公寓 5 栋 117","phone":"13800000002","createdAt":"2026-12-25T01:23:20.8961318"}"
not to contain:
  ""productId":"p1""
at OrderApiTest.lambda$3(OrderApiTest.java:629)
-- failure 6 --
[不得泄露 bob 的订单明细] 
Expecting actual:
  "{"id":1003,"user":"bob","items":[{"productId":"p1","name":"笔记本","price":50.00,"quantity":1,"subtotal":50.00}],"total":50.00,"address":"学生公寓 5 栋 117","phone":"13800000002","createdAt":"2026-12-25T01:23:20.8961318"}"
not to contain:
  "笔记本"
at OrderApiTest.lambda$3(OrderApiTest.java:630)
	at campusshop.OrderApiTest.getOrderById_otherUsersOrder_returns403Or404AndDoesNotLeakBobData(OrderApiTest.java:616)
	at java.base/java.lang.reflect.Method.invoke(Method.java:580)
	at java.base/java.util.ArrayList.forEach(ArrayList.java:1597)
	at java.base/java.util.ArrayList.forEach(ArrayList.java:1597)
```
