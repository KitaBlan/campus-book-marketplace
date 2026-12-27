# 数据库设计说明

- 数据库：MySQL 8.0，字符集 `utf8mb4` / `utf8mb4_unicode_ci`
- 表数量：16 张基础业务表 + 交易/治理扩展表（Flyway V2–V13）
- 初始化：Flyway 迁移 `backend/src/main/resources/db/migration`；演示数据 `db/seed/R__demo_seed.sql`
  （`demo` profile 自动加载）；`db/schema.sql` 与 `db/seed.sql` 作为历史参考保留
- 所有业务表使用 InnoDB；用户/书籍使用 `deleted` 逻辑删除；订单、书籍、支付单、售后单含 `version` 乐观锁字段

## 一、表清单

| # | 表名 | 说明 | 关键字段 |
| --- | --- | --- | --- |
| 1 | `user` | 用户 | username(唯一)、password(BCrypt)、role、credit_score、status、token_version |
| 2 | `book_category` | 两级分类 | parent_id、sort、status |
| 3 | `book` | 书籍 | title、isbn、major、course、price、condition_level、seller_id、status、version |
| 4 | `book_image` | 书籍图片 | book_id、url、sort |
| 5 | `cart` | 购物车 | user_id + book_id 唯一 |
| 6 | `favorite` | 收藏 | user_id + book_id 唯一 |
| 7 | `orders` | 订单 | order_no(唯一)、buyer_id、seller_id、book_id、amount、status、version |
| 8 | `message` | 聊天消息 | from_id、to_id、content、is_read |
| 9 | `review` | 双向评价 | order_id + from_user_id 唯一、rating |
| 10 | `announcement` | 公告 | type(normal/popup/scroll)、status、publish_time |
| 11 | `feedback` | 意见反馈 | type、content、status、reply |
| 12 | `notification` | 站内通知 | user_id、type、biz_id、is_read |
| 13 | `audit_log` | 审计日志 | admin_id、action、target_type、target_id、ip |
| 14 | `address` | 收货地址 | user_id、receiver、phone、is_default |
| 15 | `login_log` | 登录日志 | username、ip、success、message |
| 16 | `book_view_log` | 浏览记录 | user_id、book_id |

## 二、核心表字段

### user

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | BIGINT PK | 用户 ID |
| username | VARCHAR(50) | 唯一，4-20 位 |
| password | VARCHAR(100) | BCrypt strength=12 |
| nickname / avatar | VARCHAR | 昵称、头像 |
| phone / email | VARCHAR | 公开展示时脱敏 |
| role | VARCHAR(20) | USER / ADMIN |
| credit_score | INT | 0-100，默认 60 |
| status | TINYINT | 1 正常 / 0 禁用 |
| real_name | VARCHAR(50) | 实名信息，仅用于信用加分，不对外返回 |
| token_version | INT | 改密/禁用时 +1，使旧 JWT 失效 |

索引：`uk_username`、`idx_phone`、`idx_credit`。

### book

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| status | VARCHAR(20) | pending / approved / rejected / off_shelf / sold |
| condition_level | TINYINT | 1-5 成新 |
| category_id | INT | 必须为二级分类 |
| major / course | VARCHAR | 专业、课程（评审缺口检索字段） |
| isbn | VARCHAR(20) | 支持模糊检索 |
| version | INT | 乐观锁 |
| view_count | INT | 浏览量 |

索引：`idx_title`、`idx_seller`、`idx_category`、`idx_status`、`idx_isbn`、
`idx_major_course(major, course)`、`idx_status_created(status, created_at)`。

### orders

| 字段 | 说明 |
| --- | --- |
| order_no | `BM` + 时间戳 + 6 位随机数 |
| status | pending / paid / shipped / received / completed / cancelled |
| pay_time / ship_time / receive_time / complete_time / cancel_time | 各状态时间 |
| amount | 下单时服务端读取的书价（不信任前端金额） |
| version | 乐观锁，状态更新冲突返回 409 |

索引：`uk_order_no`、`idx_buyer(buyer_id,status)`、`idx_seller(seller_id,status)`、
`idx_book`、`idx_status_created`。

### message

`idx_to_read(to_id, is_read)` 支撑未读数与会话列表；`idx_dialog(from_id, to_id)` 支撑双方历史查询。
会话列表 SQL 通过 `CASE WHEN from_id=? THEN to_id ELSE from_id END` 聚合出对端与最大消息 ID。

## 三、状态机

### 书籍

```
pending ──approve──> approved ──购买成功──> sold
   │                    │
   │reject              │off-shelf
   ▼                    ▼
rejected            off_shelf ──republish──> approved
   │
   └── 编辑后重新提交 ──> pending
```

### 订单

```
pending ──pay──> paid ──ship──> shipped ──receive──> received ──complete──> completed
   │
   ├──cancel──> cancelled（书籍恢复 approved）
   └──超时30分钟──> cancelled（定时任务/手动扫描）
```

非法流转（角色不符、状态不符、版本冲突）统一返回 409，前端提示刷新。

## 四、关键一致性设计

1. **防超卖**：`UPDATE book SET status='sold' WHERE id=? AND status='approved'`，
   受影响行数为 0 即视为被抢先购买；整个批量下单在一个事务内，任一失败全部回滚。
2. **订单状态并发**：`orders.version` 乐观锁 + 当前状态条件，避免重复发货/重复收货。
3. **请求幂等性**：同一订单重复评价由 `review(order_id, from_user_id)` 唯一索引兜底；
   同一本书重复下单由书籍状态原子更新兜底。
4. **超时取消**：`@Scheduled` 每 5 分钟扫描 `pending` 且创建超过 30 分钟的订单，
   取消后调用 `restoreToApproved` 恢复书籍；管理端可手动触发便于演示。
5. **信用分**：`60 + 好评率×30 + min(评价数×2, 20) + 实名 10 - 差评数×5`，结果截断到 0-100。

## 五、演示数据规模

- 用户 7 个（1 管理员 + 6 学生）
- 分类 4 个一级 + 18 个二级
- 书籍 40 本，覆盖在售/待审核/驳回/下架/已售
- 订单 8 笔（覆盖 pending/paid/shipped/completed）
- 评价 10 条（双向）、聊天 6 条、公告 3 条、通知 5 条、反馈 2 条、审计日志 4 条
- 书籍图片每本 3 张（封面 / 内页实拍 / 书脊细节），由脚本生成

## 六、Flyway 迁移与扩展表

| 版本 | 文件 | 内容 |
| --- | --- | --- |
| V1 | `V1__baseline_schema.sql` | 原 16 张基础表 |
| V2 | `V2__order_snapshot_and_payment.sql` | 订单地址快照/支付截止、`payment_order`、`refund_order` |
| V3 | `V3__after_sale_and_dispute.sql` | `after_sale`、`after_sale_event` |
| V4 | `V4__logistics.sql` | `shipment`、`shipment_track` |
| V5 | `V5__verification.sql` | `sms_code`、`real_name_verification`、用户实名状态 |
| V6 | `V6__content_moderation.sql` | 评价/消息审核字段、`sensitive_word`、`content_report`、`content_appeal` |
| V7 | `V7__privacy.sql` | `user_consent`、`privacy_request`、用户注销时间 |
| V8 | `V8__p0_hardening.sql` | 手机号唯一、支付交易号唯一、退款唯一/重试、审核等级、`moderation_asset`、导出 payload/有效期、日志索引 |
| V9 | `V9__p0_realname_hash_nullable.sql` | 历史 `id_no_hash` 改为可空（新数据只写 HMAC） |
| V10 | `V10__single_active_payment_and_pay_ref.sql` | 活跃支付单唯一、订单记录入账支付单、重复支付数据清理 |
| V11 | `V11__stage2_privacy_moderation_upgrade.sql` | 审核资产 `object_key`/放行留痕、实名历史强制重认证、`uk_id_no_hmac` |
| V12 | `V12__stage3_privacy_and_refund_retry.sql` | 清空历史无盐 `id_no_hash`，身份证仅保留 HMAC |
| V13 | `V13__duplicate_success_reconcile.sql` | 同一订单历史重复 `success` 支付单对账：保留最早一条，其余转 `needs_reconcile`，使 `uk_active_order` 可建立（幂等兜底） |
| callback | `db/migration/beforeMigrate.sql` | 迁移前幂等清理重复手机号/渠道交易号/退款单/同订单重复 `success` 支付单 |

扩容表说明：

| 表 | 作用 | 关键约束 |
| --- | --- | --- |
| `payment_order` | 平台支付单，一单可多次发起 | `uk_payment_no`、`uk_provider_trade_no`、`idx_status_expire` |
| `refund_order` | 退款单，关联支付单/售后单 | `uk_refund_no`、`uk_payment_after_sale`、`idx_status_retry` |
| `after_sale` | 售后/纠纷单，含仲裁结论 | `uk_after_sale_no`、`idx_status_created` |
| `after_sale_event` | 售后流转日志（举证、同意、寄回、仲裁） | `idx_after_sale` |
| `shipment` / `shipment_track` | 运单与轨迹 | `uk_order`、`uk_shipment_status_time` |
| `sms_code` | 验证码，仅存 SHA-256 | `idx_phone_scene`、`idx_expires` |
| `real_name_verification` | 实名记录，证件号脱敏 + HMAC(salt) | `uk_id_no_hmac` |
| `content_report` / `content_appeal` | 举报与申诉 | `idx_target`、`idx_status_created` |
| `user_consent` / `privacy_request` | 同意记录、异步导出/注销申请 | `idx_user_policy`、`uk_request_no` |
| `moderation_asset` | 图片审核资产（scene/sha256/status） | `uk_url`、`idx_user_scene` |

### 支付单状态机

```
created ──支付成功回调──> success ──退款──> refunded / partial_refunded
   │
   ├──渠道失败──> failed
   └──超时/关单──> closed（订单超时后收到支付成功回调会自动退款）

回调/退款并发约束：状态变更全部使用条件更新并检查影响行数；同一 `provider_trade_no` 幂等；
`refunded`/`partial_refunded` 不会被后续支付回调覆盖。
```

### 售后单状态机

```
applied ──卖家同意──> (refund_only) ──> refunded
   │                └─(return_refund)──> returning ──买家寄回──> returned
   │                                                        └─卖家确认──> refunded
   ├──卖家拒绝──> seller_rejected ──买家申请介入──> arbitrating
   └──纠纷单直接进入 arbitrating ──平台仲裁──> refunded / arbitrated(驳回)
closed：买家撤销
```

### 个人数据保留

- 注销：`user` 匿名化（用户名 `deleted_<id>_<rand>`、手机/邮箱/头像/姓名清空）+ 逻辑删除，
  保留订单/评价等交易凭证的不可逆匿名记录；`privacy_request` 记录注销原因。
- 导出：`GET /api/privacy/export` 返回账户、地址、订单、评价、消息、售后、支付、同意、举报的 JSON 快照。
- 证件号：数据库不保存明文，只保存脱敏值与 SHA-256（用于防止同一证件绑定多账号）。
