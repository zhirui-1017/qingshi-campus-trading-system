# 站内沟通与评价信用模块交付说明

## 1. 数据库

- 全新初始化：执行 `src/main/resources/db/schema.sql`。
- 已按旧骨架建库：执行一次 `src/main/resources/db/communication-review-credit-migration.sql`。
- 迁移脚本会升级 `message`、`credit_log`、`user.credit_score`，并创建 `conversation`、补齐 `review`。
- 迁移前请确认旧占位表 `message` 中没有无法转换为 BIGINT 的 `conversation_id`；旧骨架未实现消息写入，正常情况下该表为空。

关键约束：

- `conversation`：`(item_id, buyer_id, seller_id)` 唯一。
- `message`：`(conversation_id, create_time)` 普通索引，消息类型仅允许 `TEXT` / `IMAGE`。
- `review`：`(order_id, reviewer_id)` 唯一，评分仅允许 1-5。
- `credit_log`：记录 `delta`、`reason`、`ref_id`、`create_time`。
- `user.credit_score`：默认 100，范围 0-200。

## 2. 接口

| 功能 | 方法与路径 | 鉴权 |
| --- | --- | --- |
| 创建/获取会话 | `POST /api/conversation` | Bearer JWT |
| 我的会话列表 | `GET /api/conversation/my` | Bearer JWT |
| 发送消息 | `POST /api/message` | Bearer JWT |
| 拉取消息并标记已读 | `GET /api/message/list` | Bearer JWT |
| 提交订单评价 | `POST /api/review` | Bearer JWT |
| 用户信用与评价展示 | `GET /api/review/user/{userId}` | 公开 |
| 商品详情卖家信用展示 | `GET /api/item/{id}` | 公开/可选 JWT |

联系方式处理策略：文本消息在**入库前**完成脱敏，因此发送响应和后续拉取都不会暴露完整手机号或微信号。`TEXT` 消息 DTO 返回 `contactMasked`、`safetyTip`，并预留恒为 `true` 的 `reportable` 字段；未实现举报接口。

信用规则：

- 校园认证通过：`+10`，`reason=CERTIFICATION_BONUS`，通过 `credit_log` 判断是否已发放。
- 4-5 星：`+2`，`reason=REVIEW_RATING_4_5`。
- 3 星：`0`，`reason=REVIEW_RATING_3`，仍写一条 delta 为 0 的审计日志。
- 1-2 星：`-5`，`reason=REVIEW_RATING_1_2`。
- 分数触及 0 或 200 时按实际变更值写入 `credit_log.delta`。

## 3. 新增与修改文件

新增类：

- `src/main/java/com/qingshi/user/controller/ConversationController.java`
- `src/main/java/com/qingshi/user/service/ConversationService.java`
- `src/main/java/com/qingshi/user/service/CreditService.java`
- `src/main/java/com/qingshi/user/entity/Conversation.java`
- `src/main/java/com/qingshi/user/mapper/ConversationMapper.java`
- `src/main/java/com/qingshi/user/dto/CreateConversationRequest.java`
- `src/main/java/com/qingshi/user/dto/ConversationDTO.java`
- `src/main/java/com/qingshi/user/dto/ConversationItemDTO.java`
- `src/main/java/com/qingshi/user/dto/ConversationPeerDTO.java`
- `src/main/java/com/qingshi/user/dto/ConversationUnreadDTO.java`
- `src/main/java/com/qingshi/user/dto/SendMessageRequest.java`
- `src/main/java/com/qingshi/review/dto/ReviewCreateRequest.java`
- `src/main/java/com/qingshi/review/dto/UserCreditDTO.java`

修改类：

- `src/main/java/com/qingshi/user/controller/MessageController.java`
- `src/main/java/com/qingshi/user/service/MessageService.java`
- `src/main/java/com/qingshi/user/mapper/MessageMapper.java`
- `src/main/java/com/qingshi/user/mapper/UserMapper.java`
- `src/main/java/com/qingshi/user/entity/Message.java`
- `src/main/java/com/qingshi/user/entity/CreditLog.java`
- `src/main/java/com/qingshi/user/dto/MessageDTO.java`
- `src/main/java/com/qingshi/user/dto/CreditLogDTO.java`
- `src/main/java/com/qingshi/review/controller/ReviewController.java`
- `src/main/java/com/qingshi/review/service/ReviewService.java`
- `src/main/java/com/qingshi/review/mapper/ReviewMapper.java`
- `src/main/java/com/qingshi/review/entity/Review.java`
- `src/main/java/com/qingshi/review/dto/ReviewDTO.java`
- `src/main/java/com/qingshi/auth/service/AuthService.java`
- `src/main/java/com/qingshi/item/service/ItemService.java`
- `src/main/java/com/qingshi/item/dto/ItemDetailDTO.java`
- `src/main/resources/db/schema.sql`

新增 SQL：

- `src/main/resources/db/communication-review-credit-migration.sql`

`application.yml`：本模块不需要新增配置，原文件未修改。

## 4. Postman 验证步骤

准备：

1. 在 MySQL 8.0 执行 `schema.sql` 或迁移脚本，并启动 MySQL、Redis、Spring Boot。
2. 准备买方、卖方、第三方三个用户及各自 JWT，Postman 集合变量设为 `baseUrl=http://localhost:8080`。
3. 准备一个属于卖方的商品 `itemId=1`；准备一条 `trade_order`：`buyer_id=买方`、`seller_id=卖方`、`status='COMPLETED'`、`completed_at=NOW()`。
4. 需要验证认证加分时，通过既有认证审核流程通过一个新用户的校园认证。

会话与消息：

1. 买方发起 `POST {{baseUrl}}/api/conversation`，Header `Authorization: Bearer {{buyerToken}}`，Body：
   ```json
   {"itemId": 1}
   ```
   记录返回的 `data.id` 为 `conversationId`；再次调用应返回同一会话。
2. 卖方调用 `GET {{baseUrl}}/api/conversation/my`，检查返回商品简要、买方昵称、`peer.creditScore`、`peer.authStatus`、`peer.certified` 和未读数。
3. 买方发送文本 `POST {{baseUrl}}/api/message`：
   ```json
   {
     "conversationId": 1,
     "content": "联系我 13812345678，微信：abc_12345",
     "msgType": "TEXT"
   }
   ```
   预期 `content` 为 `联系我 138****5678，微信：[微信号已隐藏]`，且 `contactMasked=true`、`reportable=true`。
4. 买方发送图片消息，`msgType` 改为 `IMAGE`，`content` 填 `https://example.com/test.jpg`，预期入库 URL。
5. 卖方调用 `GET {{baseUrl}}/api/message/list?conversationId=1&size=50`，预期返回两条消息并按时间升序，买方发来的消息 `isRead=true`。
6. 记录返回最大消息 ID 为 `lastId`；买方再发一条消息后，卖方调用 `GET {{baseUrl}}/api/message/list?conversationId=1&afterId={{lastId}}&size=50`，预期只返回新增消息。
7. 第三方携带 JWT 调消息接口，预期 HTTP 403；卖方调用 `POST /api/conversation`，预期业务码 400（MVP 仅支持买方发起）。

评价与信用：

1. 买方评价卖方：`POST {{baseUrl}}/api/review`
   ```json
   {
     "orderId": 1001,
     "rating": 5,
     "tags": ["准时", "描述一致"],
     "content": "交易顺利"
   }
   ```
   预期新增一条 `review`，卖方 `credit_score +2`，`credit_log` 新增 `reason=REVIEW_RATING_4_5`、`ref_id=评价ID` 的记录。
2. 同一买方重复提交同一订单，预期业务码 409。
3. 分别换其他已完成订单提交 3 星、1 星，预期 `credit_log.delta` 分别为 `0`、`-5`。
4. 用非买卖双方用户评价，预期 HTTP 403；评价未完成订单或超过完成时间 7 天的订单，预期业务码 409。
5. 调用 `GET {{baseUrl}}/api/review/user/{{sellerId}}`，检查 `creditScore`、`authStatus`、`certified`、`averageRating`、`reviewCount`、`recentReviews`（`tags` 为数组）。
6. 调用 `GET {{baseUrl}}/api/item/1`，检查 `sellerAuthStatus`、`sellerCertified`、`sellerCreditScore`。
7. 执行以下 SQL 做最终核对：
   ```sql
   SELECT * FROM conversation WHERE buyer_id = ? AND seller_id = ?;
   SELECT * FROM message WHERE conversation_id = ? ORDER BY create_time, id;
   SELECT * FROM review WHERE order_id = ?;
   SELECT * FROM credit_log WHERE user_id = ? ORDER BY create_time DESC;
   ```

## 5. 验证结果

- Maven 3.9.12 编译通过。
- 现有 12 个单元测试全部通过。
- 联系方式脱敏样例已直接验证：手机号、`wechat id is`、`wx:` 均被替换，普通文本保持不变。
- 本机 MySQL 客户端为 5.7，未在本地执行 MySQL 8.0 SQL；SQL 按项目既定的 MySQL 8.0 目标编写。
