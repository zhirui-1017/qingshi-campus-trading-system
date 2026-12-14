# 举报与后台管理模块交付说明

## 1. 数据库

### 1.1 执行方式

- 全新数据库：直接执行 `src/main/resources/db/schema.sql`。
- 已有数据库：先确认已完成认证、商品、订单、沟通评价阶段迁移，再执行一次 `src/main/resources/db/report-admin-migration.sql`。
- `report-admin-migration.sql` 通过 `information_schema` 判断列、索引是否已存在，可重复执行；本文验证时已实际重复执行通过。

### 1.2 主要变更

- `user` 新增 `status_reason`、`status_updated_by`、`status_updated_at`，用于记录封禁/解封原因、操作管理员和时间。
- `report` 新增 `campus_id`、`handle_action`，沿用 `status`、`target_type` 组合索引：
  - `idx_report_target (target_type, target_id)`，最左列覆盖 `target_type`。
  - `idx_report_status_created (status, created_at)`，最左列覆盖 `status`。
- 新增 `admin_operation_log`，记录所有后台写操作的 `operator_id`、`action`、`target_type`、`target_id`、`detail`、`created_at`。信用分调整、用户状态、分类/校区增删改、商品审核、订单纠纷、举报处理均有管理员操作日志。
- `category`、`campus` 不存在时自动建表，并写入默认校区“主校区”和默认分类“教材书籍、数码电子、生活用品、文体器材”。
- 商品审核字段沿用阶段三已有的：
  - `reject_reason` = 审核意见/下架原因。
  - `reviewer_id` = 审核人或下架操作人。
  - `reviewed_at` = 审核或下架时间。
  - 不再重复创建语义相同的 `audit_by`、`audit_time`、`audit_reason`，避免两套字段不同步。
- 商品状态沿用阶段三已经补充的 `REJECTED` 表示“审核驳回”；后台对已上架/被订单占用商品的违规下架以及举报 `TAKEDOWN` 统一使用 `VIOLATION`。`report-admin-migration.sql` 顶部已写明这一约定。

### 1.3 后台订单纠纷处理约定

`POST /api/admin/order/{id}/resolve` 仅允许处理 `AFTER_SALE` 订单：

- `result=COMPLETED`：订单改为 `COMPLETED`，写入 `complete_time`；商品若为 `ON_SALE`/`RESERVED`，同步改为 `SOLD`。
- `result=CANCELLED`：订单改为 `CANCELLED`；商品若仍为 `RESERVED`，恢复为 `ON_SALE`；已经 `SOLD` 的商品保持 `SOLD`，避免把已成交实物重新上架。
- 每次处理都写入 `trade_order_trace`：`operator_role=ADMIN`、`action=ADMIN_RESOLVE`、前后状态、处理结果说明和时间。

## 2. 接口清单

| 功能 | 方法与路径 | 鉴权 |
| --- | --- | --- |
| 提交举报 | `POST /api/report` | Bearer JWT |
| 我的举报 | `GET /api/report/my?page=&size=` | Bearer JWT |
| 上传证据图片 | `POST /api/upload` | Bearer JWT，multipart 字段 `file` |
| 运营概览 | `GET /api/admin/stats/overview` | ADMIN |
| 用户列表 | `GET /api/admin/user/list?keyword=&status=&page=&size=` | ADMIN |
| 调整信用分 | `PUT /api/admin/user/{id}/credit` | ADMIN |
| 封禁/解封 | `PUT /api/admin/user/{id}/status` | ADMIN |
| 待审核商品 | `GET /api/admin/item/pending?page=&size=` | ADMIN |
| 审核通过 | `POST /api/admin/item/{id}/approve` | ADMIN |
| 审核驳回 | `POST /api/admin/item/{id}/reject` | ADMIN |
| 违规下架 | `POST /api/admin/item/{id}/takedown` | ADMIN |
| 后台订单列表 | `GET /api/admin/order/list?status=&page=&size=` | ADMIN |
| 处理纠纷订单 | `POST /api/admin/order/{id}/resolve` | ADMIN |
| 后台举报列表 | `GET /api/admin/report/list?status=&page=&size=` | ADMIN |
| 处理举报 | `POST /api/admin/report/{id}/handle` | ADMIN |
| 分类列表/详情 | `GET /api/admin/category`、`GET /api/admin/category/{id}` | ADMIN |
| 分类新增/修改/删除 | `POST /api/admin/category`、`PUT /api/admin/category/{id}`、`DELETE /api/admin/category/{id}` | ADMIN |
| 校区列表/详情 | `GET /api/admin/campus`、`GET /api/admin/campus/{id}` | ADMIN |
| 校区新增/修改/删除 | `POST /api/admin/campus`、`PUT /api/admin/campus/{id}`、`DELETE /api/admin/campus/{id}` | ADMIN |

非管理员访问 `/api/admin/**` 返回 HTTP 403；未登录或封禁用户返回 HTTP 401。业务校验错误仍按项目约定返回 JSON `code=400/404/409`。

## 3. 举报处理动作联动

处理举报时 `reason` 必填。无论执行何种动作，处理成功后都会把举报更新为：

- `status=HANDLED`
- `handle_action=<IGNORE|WARN|TAKEDOWN|LIMIT|BAN>`
- `handle_result=reason`
- `handler_id=当前管理员 ID`
- `handled_at=处理时间`
- 同时写入 `admin_operation_log`。

| action | 关联目标 | 联动结果 |
| --- | --- | --- |
| `IGNORE` | 无 | 仅关闭举报，不修改商品、用户或信用分。 |
| `WARN` | 商品举报→卖家；用户举报→被举报用户；消息举报→消息发送者 | 给关联用户信用分 `-10`，写入 `credit_log`，`ref_id` 为举报 ID；处理结果中记录警告。 |
| `LIMIT` | 同 `WARN` | MVP 不新增限权表，按题目允许的简化方案执行：记录 `handle_action=LIMIT` 和完整处理结果，并给关联用户信用分 `-10`。 |
| `TAKEDOWN` | 商品举报→该商品；消息举报→消息所属会话关联商品；用户举报无单一关联商品 | 将关联商品状态改为 `VIOLATION`，同时写入 `audit_status=REJECTED`、`reviewer_id`、`reviewed_at`、`reject_reason`。若举报对象是 `USER`，返回 409，提示没有可直接下架的商品。 |
| `BAN` | 商品举报→卖家；用户举报→被举报用户；消息举报→消息发送者 | 将关联用户改为 `DISABLED`，写入 `status_reason`、`status_updated_by`、`status_updated_at`。不能封禁当前管理员或其他 `ADMIN` 账号，此类请求返回 409。 |

举报提交校验：

- `targetType` 仅支持 `ITEM`、`USER`、`MESSAGE`，且目标记录必须存在。
- 不能举报自己、自己发布的商品或自己发送的消息。
- `reason`、`description` 必填。
- `evidenceUrls` 可选，最多 3 张；每项必须是 HTTP/HTTPS URL 或系统 `/uploads/...` 地址。
- 上传接口通过文件头校验 JPG、PNG、GIF、WEBP，单张不超过 5 MB；数量限制在提交举报时统一校验。
- 举报保存 `campus_id`：优先取被举报商品/用户所属校区，消息举报尝试取会话商品校区，否则回退举报人校区。

## 4. 新增与修改文件

### 4.1 数据库

- 修改：`src/main/resources/db/schema.sql`
- 新增：`src/main/resources/db/report-admin-migration.sql`

### 4.2 举报模块

- 新增：`src/main/java/com/qingshi/report/domain/ReportAction.java`
- 新增：`src/main/java/com/qingshi/report/domain/ReportStatus.java`
- 新增：`src/main/java/com/qingshi/report/domain/ReportTargetType.java`
- 新增：`src/main/java/com/qingshi/report/dto/SubmitReportRequest.java`
- 新增：`src/main/java/com/qingshi/report/dto/HandleReportRequest.java`
- 修改：`src/main/java/com/qingshi/report/dto/ReportDTO.java`
- 修改：`src/main/java/com/qingshi/report/entity/Report.java`
- 修改：`src/main/java/com/qingshi/report/mapper/ReportMapper.java`
- 修改：`src/main/java/com/qingshi/report/service/ReportService.java`
- 修改：`src/main/java/com/qingshi/report/controller/ReportController.java`

### 4.3 后台管理模块

- 修改：`src/main/java/com/qingshi/admin/mapper/AdminMapper.java`
- 修改：`src/main/java/com/qingshi/admin/service/AdminService.java`
- 新增：`src/main/java/com/qingshi/admin/dto/AdminOverviewDTO.java`
- 新增：`src/main/java/com/qingshi/admin/controller/AdminOverviewController.java`
- 新增：`src/main/java/com/qingshi/admin/entity/AdminOperationLog.java`
- 新增：`src/main/java/com/qingshi/admin/mapper/AdminOperationLogMapper.java`
- 新增：`src/main/java/com/qingshi/admin/service/AdminOperationLogService.java`
- 新增：`src/main/java/com/qingshi/admin/dto/AdjustCreditRequest.java`
- 新增：`src/main/java/com/qingshi/admin/dto/UpdateUserStatusRequest.java`
- 新增：`src/main/java/com/qingshi/admin/service/AdminUserService.java`
- 新增：`src/main/java/com/qingshi/admin/controller/AdminUserController.java`
- 新增：`src/main/java/com/qingshi/admin/dto/ResolveOrderRequest.java`
- 新增：`src/main/java/com/qingshi/admin/service/AdminOrderService.java`
- 新增：`src/main/java/com/qingshi/admin/controller/AdminOrderController.java`
- 新增：`src/main/java/com/qingshi/admin/controller/AdminReportController.java`
- 新增：`src/main/java/com/qingshi/admin/dto/AdminCategoryRequest.java`
- 新增：`src/main/java/com/qingshi/admin/service/AdminCategoryService.java`
- 新增：`src/main/java/com/qingshi/admin/controller/AdminCategoryController.java`
- 新增：`src/main/java/com/qingshi/admin/dto/AdminCampusRequest.java`
- 新增：`src/main/java/com/qingshi/admin/service/AdminCampusService.java`
- 新增：`src/main/java/com/qingshi/admin/controller/AdminCampusController.java`

### 4.4 既有模块增量修改

- 修改：`src/main/java/com/qingshi/item/controller/AdminItemController.java`
- 新增：`src/main/java/com/qingshi/item/controller/UploadController.java`（题目约定的 `/api/upload` 入口）
- 修改：`src/main/java/com/qingshi/item/service/ItemImageStorageService.java`
- 修改：`src/main/java/com/qingshi/item/service/ItemService.java`
- 修改：`src/main/java/com/qingshi/item/dto/ItemDTO.java`
- 修改：`src/main/java/com/qingshi/order/service/OrderStateMachine.java`
- 修改：`src/main/java/com/qingshi/user/entity/User.java`
- 修改：`src/main/java/com/qingshi/user/dto/UserDTO.java`
- 修改：`src/main/java/com/qingshi/user/converter/UserConverter.java`
- 修改：`src/main/java/com/qingshi/user/mapper/UserMapper.java`

说明：`UploadController.java` 放置于既有上传相关包中，提供题目约定的 `POST /api/upload` 入口，并复用已有图片存储校验逻辑。

## 5. Postman 验证步骤

准备：

1. 执行数据库脚本并启动 MySQL 8、Redis、Spring Boot。
2. 准备 `adminToken`、`userToken`、`otherUserToken`；在 Postman 中设置 `baseUrl=http://localhost:8080`。
3. 管理员账号要求 `user.role='ADMIN'`、`user.status='ACTIVE'`。
4. 请求体统一使用 Header `Content-Type: application/json`；除登录接口外，按需添加 `Authorization: Bearer {{token}}`。

### 5.1 举报模块

1. 上传证据：
   - `POST {{baseUrl}}/api/upload`
   - Body 选择 `form-data`，字段 `file` 选择一张 JPG/PNG/GIF/WEBP 图片，大小不超过 5 MB。
   - 预期返回 `data.url`，例如 `/uploads/items/xxxx.png`。非图片或超过 5 MB 返回业务码 400。
2. 提交商品举报：
   - `POST {{baseUrl}}/api/report`
   - Header：`Authorization: Bearer {{userToken}}`
   - Body：
     ```json
     {
       "targetType": "ITEM",
       "targetId": 1,
       "reason": "疑似违规商品",
       "description": "商品描述与实际情况明显不符",
       "evidenceUrls": [
         "/uploads/items/example.png"
       ]
     }
     ```
   - 预期 `status=PENDING`，`evidenceUrls` 为数组，`campusId` 有值，数据库 `report` 新增记录。
3. 重复把 `targetType` 改为 `USER`、`targetId` 改为当前用户 ID，预期业务码 400（不能举报自己）。
4. 用一个不存在的目标 ID 提交，预期业务码 404。
5. `evidenceUrls` 传入 4 项，预期业务码 400（最多 3 张）。
6. 分别用 `targetType=USER`、`targetType=MESSAGE` 提交一条举报，确认目标对象存在时可以成功；举报自己发送的消息应返回 400。
7. 调用 `GET {{baseUrl}}/api/report/my?page=1&size=10`，预期只返回当前登录用户提交的举报，按时间倒序分页。

### 5.2 管理员鉴权与运营概览

1. 使用普通用户 Token 调用 `GET {{baseUrl}}/api/admin/stats/overview`，预期 HTTP 403。
2. 使用管理员 Token 调用同一接口，预期返回：
   - `userCount`：用户总数。
   - `verifiedUserCount`：`certification_status='VERIFIED'` 数量。
   - `itemCount`、`onSaleItemCount`：商品总数、`ON_SALE` 数量。
   - `orderCount`、`completedOrderCount`、`completedAmount`：订单总数、`COMPLETED` 数量与金额和。
   - `pendingReportCount`：`PENDING` 举报数。
   - `pendingItemCount`：`PENDING` 商品数。

### 5.3 用户管理

1. `GET {{baseUrl}}/api/admin/user/list?keyword=张&status=ACTIVE&page=1&size=10`
   - 预期按昵称、真实姓名、学号、手机号、校内邮箱模糊查询，并返回脱敏联系方式。
2. 调整信用分：
   - `PUT {{baseUrl}}/api/admin/user/2/credit`
   - Body：
     ```json
     {
       "delta": -10,
       "reason": "线下交易违规"
     }
     ```
   - 预期 `creditScore` 变化，范围仍限制在 0 到 200；`credit_log` 新增对应记录，`admin_operation_log` 记录操作人。
3. 封禁：
   - `PUT {{baseUrl}}/api/admin/user/3/status`
   - Body：
     ```json
     {
       "status": "DISABLED",
       "reason": "多次违规"
     }
     ```
   - 预期该用户后续接口返回 401，且 `status_reason`、`status_updated_by`、`status_updated_at` 有值。尝试封禁管理员账号预期业务码 409。
4. 解封：同样接口提交 `status=ACTIVE`，预期用户恢复访问，原因和操作人字段同步更新。

### 5.4 商品审核与下架

1. `GET {{baseUrl}}/api/admin/item/pending?page=1&size=10`，预期只返回 `status=PENDING` 商品。
2. `POST {{baseUrl}}/api/admin/item/{{itemId}}/approve`，预期 `status=ON_SALE`、`auditStatus=APPROVED`、`reviewerId`、`reviewedAt` 有值。
3. `POST {{baseUrl}}/api/admin/item/{{itemId}}/reject`
   ```json
   {
     "reason": "图片与描述不符"
   }
   ```
   预期 `status=REJECTED`、`auditStatus=REJECTED`、`rejectReason`、`reviewerId`、`reviewedAt` 有值。
4. 对 `ON_SALE` 或 `RESERVED` 商品调用 `POST {{baseUrl}}/api/admin/item/{{itemId}}/takedown`
   ```json
   {
     "reason": "确认存在违规内容"
   }
   ```
   预期 `status=VIOLATION`，审核意见、审核人、审核时间更新，同时 `admin_operation_log` 新增 `ITEM_TAKEDOWN`。

### 5.5 订单与纠纷处理

1. 先由买卖双方走订单流程，对有效订单调用 `POST /api/order/{id}/after-sale`，使订单进入 `AFTER_SALE`。
2. `GET {{baseUrl}}/api/admin/order/list?status=AFTER_SALE&page=1&size=10`，预期只返回纠纷订单。
3. 处理结果为交易完成：
   - `POST {{baseUrl}}/api/admin/order/{{orderId}}/resolve`
     ```json
     {
       "result": "COMPLETED",
       "remark": "证据充分，按交易完成处理"
     }
     ```
   - 预期订单 `COMPLETED`，`completeTime` 有值；`trade_order_trace` 出现 `ADMIN_RESOLVE`，操作角色为 `ADMIN`。
4. 处理结果为取消：
   - 同样接口提交：
     ```json
     {
       "result": "CANCELLED",
       "remark": "售后成立，按取消处理"
     }
     ```
   - 预期订单 `CANCELLED`；若商品为 `RESERVED` 则恢复 `ON_SALE`；轨迹记录处理人、时间、说明。
5. 对非 `AFTER_SALE` 订单调用，预期业务码 409；`result` 不是 `COMPLETED/CANCELLED` 预期业务码 400。

### 5.6 举报处理

1. `GET {{baseUrl}}/api/admin/report/list?status=PENDING&page=1&size=10`，预期返回待处理举报和证据 URL 数组。
2. 分别准备多条 `PENDING` 举报，依次测试：
   - `IGNORE`：`{"action":"IGNORE","reason":"举报不成立"}`
   - `WARN`：`{"action":"WARN","reason":"警告并扣减信用分"}`
   - `LIMIT`：`{"action":"LIMIT","reason":"临时限权"}`
   - `TAKEDOWN`：`{"action":"TAKEDOWN","reason":"违规商品下架"}`
   - `BAN`：`{"action":"BAN","reason":"严重违规封禁"}`
3. 每个请求调用 `POST {{baseUrl}}/api/admin/report/{{reportId}}/handle`。
4. 预期举报变为 `HANDLED`，保存 `handleAction`、`handleResult`、`handlerId`、`handledAt`；重复处理同一举报预期业务码 409。
5. 不传 `reason` 或 action 非法，预期业务码 400。

### 5.7 分类与校区配置

分类：

1. `GET {{baseUrl}}/api/admin/category`，预期包含启用和停用分类。
2. `POST {{baseUrl}}/api/admin/category`
   ```json
   {
     "parentId": 0,
     "name": "运动户外",
     "iconUrl": "/uploads/items/icon.png",
     "sortOrder": 5,
     "status": "ENABLED"
   }
   ```
3. `PUT {{baseUrl}}/api/admin/category/{{categoryId}}`
   ```json
   {
     "parentId": 0,
     "name": "运动户外用品",
     "sortOrder": 6,
     "status": "DISABLED"
   }
   ```
4. 同级重名预期业务码 409；把父分类设为自身或子分类预期业务码 400。
5. `DELETE {{baseUrl}}/api/admin/category/{{categoryId}}`
   - 未被商品引用且没有子分类：物理删除。
   - 被商品引用或存在子分类：自动改为 `status=DISABLED`，不删除数据。
   - 停用分类不能用于新发布商品。

校区：

1. `GET {{baseUrl}}/api/admin/campus`。
2. `POST {{baseUrl}}/api/admin/campus`
   ```json
   {
     "name": "东校区",
     "sortOrder": 2,
     "status": "ENABLED"
   }
   ```
3. `PUT {{baseUrl}}/api/admin/campus/{{campusId}}`，可修改名称、排序和状态。
4. `DELETE {{baseUrl}}/api/admin/campus/{{campusId}}`
   - 被商品或用户引用：逻辑停用。
   - 未被引用：物理删除。

### 5.8 数据追溯核对 SQL

```sql
SELECT id, reporter_id, target_type, target_id, campus_id, status,
       handle_action, handler_id, handle_result, handled_at
FROM report
ORDER BY id DESC;

SELECT id, credit_score, status, status_reason,
       status_updated_by, status_updated_at
FROM `user`
WHERE id IN (2, 3);

SELECT id, delta, reason, ref_id, create_time
FROM credit_log
WHERE user_id = 2
ORDER BY id DESC;

SELECT order_id, operator_id, operator_role, action,
       from_status, to_status, description, create_time
FROM trade_order_trace
WHERE order_id = 1
ORDER BY id DESC;

SELECT operator_id, action, target_type, target_id, detail, created_at
FROM admin_operation_log
ORDER BY id DESC;
```

## 6. 验证结果

- Maven 3.9.12 编译通过。
- 现有单元测试全部通过，未新增测试代码。
- `schema.sql` 与 `report-admin-migration.sql` 已在本机 MySQL 8.0.28 临时库验证：新库初始化、删除新列后迁移补齐、迁移脚本重复执行均通过。
- 已用临时库启动应用完成冒烟验证：普通用户访问后台返回 HTTP 403，举报提交/自查/证据数量限制、五种举报动作联动、信用分、用户封禁解封、商品审核与下架、订单纠纷处理、分类/校区 CRUD、管理员操作日志均工作正常。
- 当前仓库未提供前端代码，本次未生成任何前端或测试代码。
