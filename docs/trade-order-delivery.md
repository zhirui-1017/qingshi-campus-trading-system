# 交易与订单模块交付说明

## 1. 数据库

- 全新初始化：执行 `src/main/resources/db/schema.sql`。
- 旧项目骨架升级：执行一次 `src/main/resources/db/trade-order-migration.sql`，其中已包含本模块最终结构。
- 如果此前执行过第一版 `trade-order-migration.sql`，再执行一次 `src/main/resources/db/trade-order-v2-migration.sql`。
- 下单时立即把商品从 `ON_SALE` 原子更新为 `RESERVED`，即使 Redis 的 5 分钟锁过期，商品状态和数据库唯一约束仍会阻止重复下单。

关键约束与字段：

- `order_no` 唯一。
- `campus_id` 记录订单所属校区，下单时优先取商品校区。
- `delivery_info`、`deliver_time` 记录卖方登记的交付信息。
- `buyer_delivery_info`、`buyer_delivery_time` 记录买方登记的交付信息。
- 生成列 `active_key` 在 `PENDING_SELLER`、`TO_DELIVER`、`DELIVERING`、`AFTER_SALE` 状态下为 `1`，其他状态为 `NULL`。
- `uk_trade_order_active_item (item_id, active_key)` 保证同一商品最多一个未关闭订单。
- `idx_trade_order_item_buyer_status (item_id, buyer_id, status)` 提供题目要求的重复下单索引兜底。
- `idx_trade_order_campus_time` 支持校区与创建时间查询。
- `trade_order_trace` 保存操作人、角色、动作、前后状态、描述和时间，用于订单轨迹与操作留痕。

## 2. 状态机与接口

状态流转：

- 创建：`PENDING_SELLER`，商品 `ON_SALE -> RESERVED`。
- 卖家确认：`PENDING_SELLER -> TO_DELIVER`。
- 卖家拒绝：`PENDING_SELLER -> CANCELLED`，商品恢复 `ON_SALE`，释放 Redis 锁。
- 卖家交付：`TO_DELIVER -> DELIVERING`，记录交付时间、地点或快递信息。
- 买方登记交付：订单处于 `TO_DELIVER` 或 `DELIVERING` 时可登记，记录买方视角的交付信息，不改变状态。
- 买方确认收货：`TO_DELIVER/DELIVERING -> COMPLETED`，商品变 `SOLD`。
- 自动确认收货：交付满 7 天且订单仍为 `DELIVERING` 时，由定时任务转为 `COMPLETED`。
- 取消：`PENDING_SELLER/TO_DELIVER -> CANCELLED`，商品恢复 `ON_SALE`，释放 Redis 锁。
- 售后：`PENDING_SELLER/TO_DELIVER/DELIVERING/COMPLETED -> AFTER_SALE`。
- 卖家确认超时：创建超过 24 小时的 `PENDING_SELLER` 订单转为 `CANCELLED`，恢复商品并释放锁。
- 订单完成时在事务提交后发布 `OrderCompletedEvent`，供后续评价模块监听；本模块不实现评价主体。

接口：

| 功能 | 方法与路径 | 鉴权 |
| --- | --- | --- |
| 创建订单 | `POST /api/order` | Bearer JWT，且买方已认证 |
| 卖家确认 | `POST /api/order/{id}/confirm` | 卖方 |
| 卖家拒绝 | `POST /api/order/{id}/reject` | 卖方 |
| 卖家登记交付 | `POST /api/order/{id}/deliver` | 卖方 |
| 买方登记交付 | `POST /api/order/{id}/delivery-record` | 买方 |
| 确认收货 | `POST /api/order/{id}/confirm-receipt` | 买方 |
| 取消订单 | `POST /api/order/{id}/cancel` | 买卖双方 |
| 发起售后 | `POST /api/order/{id}/after-sale` | 买卖双方 |
| 在线支付占位 | `POST /api/order/{id}/pay` | Bearer JWT，固定返回业务码 501 |
| 退款占位 | `POST /api/order/{id}/refund` | Bearer JWT，固定返回业务码 501 |
| 担保交易占位 | `POST /api/order/{id}/escrow` | Bearer JWT，固定返回业务码 501 |
| 我的订单 | `GET /api/order/my` | Bearer JWT |
| 订单详情 | `GET /api/order/{id}` | 买卖双方或管理员 |

`GET /api/order/my` 参数：

- `role=buyer|seller`，必填。
- `status`，可选。
- `campusId`，可选；普通用户默认且仅能查看所属校区，管理员可查看全部或指定校区。
- `startTime`、`endTime`，可选，支持 `yyyy-MM-dd HH:mm:ss` 或 ISO 时间。
- `page`、`size`，默认 `1`、`10`，最大 `100`。

请求体示例：

```json
POST /api/order
{
  "itemId": 1,
  "deliveryMethod": "FACE_TO_FACE",
  "remark": "下课后交易"
}
```

```json
POST /api/order/{id}/deliver
{
  "deliveryInfo": "图书馆一楼大厅，当面验货",
  "deliveryTime": "2026-12-14T20:00:00"
}
```

```json
POST /api/order/{id}/delivery-record
{
  "deliveryInfo": "买方确认在图书馆一楼大厅验货",
  "deliveryTime": "2026-12-14T20:05:00"
}
```

```json
POST /api/order/{id}/cancel
{
  "reason": "双方协商取消"
}
```

```json
POST /api/order/{id}/after-sale
{
  "reason": "商品与描述不一致"
}
```

## 3. 配置

`application.yml` 新增以下订单配置，均有默认值：

```yaml
order:
  lock-ttl-minutes: ${ORDER_LOCK_TTL_MINUTES:5}
  confirm-timeout-hours: ${ORDER_CONFIRM_TIMEOUT_HOURS:24}
  auto-confirm-receipt-days: ${ORDER_AUTO_CONFIRM_RECEIPT_DAYS:7}
  scan-batch-size: ${ORDER_SCAN_BATCH_SIZE:200}
```

## 4. 新增与修改文件

新增：

- `src/main/java/com/qingshi/order/config/OrderSchedulingConfig.java`
- `src/main/java/com/qingshi/order/config/OrderProperties.java`
- `src/main/java/com/qingshi/order/domain/OrderStatus.java`
- `src/main/java/com/qingshi/order/domain/OrderDeliveryMethod.java`
- `src/main/java/com/qingshi/order/dto/CreateOrderRequest.java`
- `src/main/java/com/qingshi/order/dto/RejectOrderRequest.java`
- `src/main/java/com/qingshi/order/dto/DeliverOrderRequest.java`
- `src/main/java/com/qingshi/order/dto/CancelOrderRequest.java`
- `src/main/java/com/qingshi/order/dto/AfterSaleRequest.java`
- `src/main/java/com/qingshi/order/dto/OrderItemDTO.java`
- `src/main/java/com/qingshi/order/dto/OrderTimelineDTO.java`
- `src/main/java/com/qingshi/order/dto/TradeOrderDetailDTO.java`
- `src/main/java/com/qingshi/order/entity/TradeOrderTrace.java`
- `src/main/java/com/qingshi/order/event/OrderCompletedEvent.java`
- `src/main/java/com/qingshi/order/mapper/TradeOrderTraceMapper.java`
- `src/main/java/com/qingshi/order/service/OrderStateMachine.java`
- `src/main/java/com/qingshi/order/service/OrderTimeoutScheduler.java`
- `src/main/java/com/qingshi/order/service/OrderPaymentService.java`
- `src/main/resources/db/trade-order-migration.sql`
- `src/main/resources/db/trade-order-v2-migration.sql`

修改：

- `src/main/java/com/qingshi/order/controller/TradeOrderController.java`
- `src/main/java/com/qingshi/order/service/TradeOrderService.java`
- `src/main/java/com/qingshi/order/entity/TradeOrder.java`
- `src/main/java/com/qingshi/order/dto/TradeOrderDTO.java`
- `src/main/java/com/qingshi/order/mapper/TradeOrderMapper.java`
- `src/main/resources/application.yml`
- `src/main/resources/db/schema.sql`

本模块仍未生成评价主体、信用分变更、举报或独立后台管理代码。订单完成事件已预留评价触发点。

## 5. Postman 验证步骤

准备：

1. 在 MySQL 8.0 执行 `schema.sql`，或按数据库现状执行 `trade-order-migration.sql` / `trade-order-v2-migration.sql`；启动 MySQL、Redis 和 Spring Boot。
2. 准备已认证卖方、已认证买方、未认证用户、第三方用户及各自 JWT；集合变量设置 `baseUrl=http://localhost:8080`。
3. 确保卖方商品 `status='ON_SALE'` 且有 `campus_id`，记录 `itemId`。
4. 创建订单请求统一添加 Header：`Authorization: Bearer {{buyerToken}}`，`Content-Type: application/json`。

基本流程：

1. 买方调用 `POST {{baseUrl}}/api/order`：
   ```json
   {
     "itemId": 1,
     "deliveryMethod": "FACE_TO_FACE",
     "remark": "图书馆交易"
   }
   ```
   预期 `code=200`，订单 `status=PENDING_SELLER`、`campusId` 与商品一致，`item.status=RESERVED`，Redis 存在 `order:lock:1` 且 TTL 约 300 秒。
2. 顺序重复提交相同请求，预期业务码 `409`，消息为“商品当前不可购买”或“该商品已有进行中的订单”，数据库仍只有一条订单。
3. 卖方调用 `POST {{baseUrl}}/api/order/{{orderId}}/confirm`，预期订单 `TO_DELIVER`、`confirmTime` 有值；重复确认预期 `409`。
4. 卖方调用 `POST {{baseUrl}}/api/order/{{orderId}}/deliver`，提交交付地点或快递单号，预期 `status=DELIVERING`、`deliverTime` 和 `deliveryInfo` 有值。
5. 买方调用 `POST {{baseUrl}}/api/order/{{orderId}}/delivery-record`，预期 `buyerDeliveryInfo`、`buyerDeliveryTime` 有值，订单状态仍为 `DELIVERING`。
6. 买方调用 `POST {{baseUrl}}/api/order/{{orderId}}/confirm-receipt`，预期 `status=COMPLETED`、`completeTime` 有值，`item.status=SOLD`。
7. 调用 `GET {{baseUrl}}/api/order/{{orderId}}`，检查 `item` 简要信息和 `timeline`；轨迹应包含创建、确认、卖方交付、买方交付、确认收货，且每条轨迹含 `action`、`operatorRole`、`operatorId`、`time`。
8. 买方调用 `GET {{baseUrl}}/api/order/my?role=buyer&status=COMPLETED&startTime=2026-12-14%2000:00:00&endTime=2026-12-14%2023:59:59&page=1&size=10`，卖方将 `role` 改为 `seller`。
9. 普通用户传入其他校区 `campusId`，预期 HTTP 403；管理员可查看任意校区。
10. 第三方调用订单详情，预期 HTTP 403；管理员调用订单详情，预期成功。未认证买方调用创建订单，预期 HTTP 403。

拒绝、取消、售后与定时任务：

1. 新建一笔订单，由卖方调用 `/reject`，可传 `{"reason":"暂不出售"}`。预期订单 `CANCELLED`、商品 `ON_SALE`、`order:lock:{itemId}` 被删除，并新增轨迹。
2. 新建另一笔订单，在确认前或确认后但未交付前由任一方调用 `/cancel`，预期订单 `CANCELLED`、商品 `ON_SALE`、锁被删除。
3. 已调用 `/deliver` 的订单再调用 `/cancel`，预期业务码 `409`。
4. 对有效订单调用 `/after-sale`，预期订单变为 `AFTER_SALE` 且原因写入 `cancelReason`，轨迹包含操作人和原因。
5. 将一笔 `PENDING_SELLER` 订单的 `create_time` 改为 `NOW() - INTERVAL 25 HOUR`，等到下一个整点定时任务执行；预期订单 `CANCELLED`、商品 `ON_SALE`、锁被删除，轨迹操作角色为 `SYSTEM`。
6. 将一笔 `DELIVERING` 订单的 `deliver_time` 改为 `NOW() - INTERVAL 8 DAY`，等到下一个整点；预期订单自动变为 `COMPLETED`、商品 `SOLD`，轨迹动作为 `AUTO_CONFIRM_RECEIPT`。

支付占位：

1. 携带 JWT 分别调用 `/pay`、`/refund`、`/escrow`。
2. 预期三个接口均返回业务码 `501` 和“MVP 暂未接入在线支付、退款与担保交易”，不发生资金或订单状态变化。

并发与数据库兜底测试：

1. 保持商品 `ON_SALE`。先可在 Postman Collection Runner 中对 `POST /api/order` 设置 `20` 次迭代、Delay 为 `0`，验证连续快速重复下单。
2. 为了验证真正的并发，将请求复制到多个 Postman 标签页并同时点击 Send，或在两台终端中并行启动两个 Newman Runner。预期仅 1 个请求返回 `code=200`；其余请求返回 `code=409` 和“商品正在交易中”。若请求在首个事务提交后才到达，也可能返回“商品当前不可购买”或“该商品已有进行中的订单”。
3. 并发结束后执行：
   ```sql
   SELECT item_id, COUNT(*) AS active_count
   FROM trade_order
   WHERE item_id = 1
     AND status IN ('PENDING_SELLER', 'TO_DELIVER', 'DELIVERING', 'AFTER_SALE')
   GROUP BY item_id;

   SELECT id, status, campus_id FROM item WHERE id = 1;
   SELECT id, buyer_id, campus_id, status FROM trade_order WHERE item_id = 1 ORDER BY id;
   SELECT * FROM trade_order_trace WHERE order_id = 1 ORDER BY create_time, id;
   ```
   预期 `active_count <= 1`，商品为 `RESERVED`，订单表中没有两条同时进行中的记录。
4. 验证锁失效后的应用层兜底：执行 `DEL order:lock:1` 后再次下单，预期因商品已是 `RESERVED` 或 Service 查到进行中订单而返回 `409`，不会新增订单。
5. 验证数据库唯一兜底：复制一笔进行中订单的 `item_id`、`buyer_id`、`seller_id`、`campus_id`、`amount`、`delivery_method`，用新订单号直接执行 `INSERT`，预期 MySQL 返回 `1062 Duplicate entry`，由 `uk_trade_order_active_item` 拦截。
