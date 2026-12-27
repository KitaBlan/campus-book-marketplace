# 接口文档

统一响应格式：

```json
{ "code": 200, "message": "success", "data": {} }
```

`code` 与 HTTP 状态码保持一致：200 成功、400 参数/业务错误、401 未认证、403 无权限、404 不存在、
409 状态冲突/已售出、429 频率限制、500 服务异常。受保护接口需携带 `Authorization: Bearer <token>`。

分页响应：

```json
{ "code": 200, "data": { "records": [], "total": 40, "current": 1, "size": 12, "pages": 4 } }
```

## 1. 用户与认证

| 方法 | 路径 | 鉴权 | 说明 |
| --- | --- | --- | --- |
| POST | `/api/user/register` | 否 | 注册（用户名 4-20 位；密码 8-20 位含大小写和数字；`phone` + `smsCode` 必填；`acceptTerms` 必须为 `true`，默认不勾选，服务端强制校验） |
| POST | `/api/user/login` | 否 | 登录，返回 `{token, user}`；连续失败 5 次锁定 300 秒 |
| GET | `/api/user/me` | 是 | 当前用户信息 |
| PUT | `/api/user/profile` | 是 | 修改昵称/邮箱/头像；换绑手机号需带 `smsCode`（scene=`change_phone`） |
| POST | `/api/user/logout` | 是 | 注销当前令牌（递增 tokenVersion，旧 token 立即失效） |
| PUT | `/api/user/password` | 是 | 修改密码，返回新 token（旧 token 失效） |
| GET | `/api/user/{id}` | 否 | 他人公开资料（手机号/邮箱脱敏） |
| GET | `/api/user/stats` | 是 | 信用分、评价数、平均分 |

登录请求：

```json
{ "username": "xiaoming", "password": "Student@123" }
```

## 2. 书籍

| 方法 | 路径 | 鉴权 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/book/list` | 否 | 搜索在售书籍 |
| GET | `/api/book/hot?limit=8` | 否 | 热门书籍（按浏览量） |
| GET | `/api/book/{id}` | 否 | 详情（浏览量 +1，记录浏览日志） |
| GET | `/api/book/my?status=&page=&size=` | 是 | 我的发布 |
| POST | `/api/book` | 是 | 发布（进入待审核） |
| PUT | `/api/book/{id}` | 是 | 编辑（重新进入待审核） |
| PUT | `/api/book/{id}/off-shelf` | 是 | 下架 |
| DELETE | `/api/book/{id}` | 是 | 删除（已售出不可删） |

搜索参数：

| 参数 | 说明 |
| --- | --- |
| `keyword` | 书名 / 作者 / ISBN / 描述模糊匹配 |
| `isbn` | ISBN 模糊检索（评审缺口） |
| `major` | 专业检索（评审缺口） |
| `course` | 课程检索（评审缺口） |
| `categoryId` | 分类 ID，传一级分类时自动包含其二级分类 |
| `minPrice` / `maxPrice` | 价格区间 |
| `conditionLevel` | 最低成色 1-5 |
| `sort` | `latest`（默认）/`price_asc`/`price_desc`/`popular` |
| `page` / `size` | 分页，`size` 上限 50 |

发布请求：

```json
{
  "title": "高等数学（第八版）上册",
  "author": "同济大学数学系",
  "isbn": "9787040589818",
  "publisher": "高等教育出版社",
  "major": "全校公共课",
  "course": "高等数学",
  "originalPrice": 59.8,
  "price": 18.0,
  "conditionLevel": 4,
  "categoryId": 10,
  "description": "内页干净无笔记",
  "images": ["/uploads/covers/b01_1.png"]
}
```

## 3. 分类与公告

| 方法 | 路径 | 鉴权 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/categories` | 否 | 两级分类树 |
| GET | `/api/categories/all` | 否 | 平铺分类 |
| GET | `/api/announcements?type=popup|scroll|normal` | 否 | 已发布公告 |

## 4. 购物车与收藏

| 方法 | 路径 | 鉴权 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/cart` | 是 | 购物车（含书籍信息、可购买标记） |
| POST | `/api/cart` | 是 | 加入购物车 `{bookId}` |
| DELETE | `/api/cart/{bookId}` | 是 | 移除 |
| PUT | `/api/cart/{bookId}/selected?selected=true` | 是 | 勾选状态 |
| GET | `/api/cart/count` | 是 | 数量角标 |
| GET | `/api/favorites` | 是 | 收藏列表 |
| POST | `/api/favorites/{bookId}` | 是 | 收藏/取消（返回 true/false） |
| GET | `/api/favorites/{bookId}/status` | 是 | 是否已收藏 |

## 5. 订单

| 方法 | 路径 | 鉴权 | 说明 |
| --- | --- | --- | --- |
| POST | `/api/orders/batch` | 是 | 批量下单 `{bookIds:[1,2], remark}` |
| GET | `/api/orders?view=buyer|seller&status=&page=&size=` | 是 | 买到的/卖出的订单 |
| GET | `/api/orders/{id}` | 是 | 详情（仅参与方或管理员） |
| POST | `/api/orders/{id}/pay` | 买家 | 付款 |
| POST | `/api/orders/{id}/ship` | 卖家 | 发货 |
| POST | `/api/orders/{id}/receive` | 买家 | 确认收货 |
| POST | `/api/orders/{id}/complete` | 买家 | 完成交易 |
| POST | `/api/orders/{id}/cancel` | 买家 | 取消（仅待付款），body `{reason}` |

状态流转：`pending → paid → shipped → received → completed`，`pending → cancelled`。
每次流转校验操作人角色 + 当前状态 + 乐观锁版本，非法流转返回 409。
批量下单对每本书执行原子抢占，任意一本失败则整单回滚。

## 6. 聊天（WebSocket + HTTP 历史）

连接：`ws://<host>/ws/chat`

```jsonc
// 1) 连接后 15 秒内发送认证
{ "type": "auth", "token": "<JWT>" }
// 服务端: { "type": "auth_ok", "userId": 2 }

// 2) 发送消息
{ "type": "chat", "toId": 4, "content": "同学你好，这本书还在吗？" }
// 对方在线时实时收到: { "type": "chat", "id": 12, "fromId": 2, "toId": 4, "content": "...", "createdAt": "..." }
// 发送方回执: { "type": "sent", "id": 12, "createdAt": "..." }
// 心跳: { "type": "ping" } → { "type": "pong" }
```

限制：单用户 30 条/分钟；单 IP 最多 5 个连接；未认证连接 15 秒后自动关闭；消息长度 ≤2000。

| 方法 | 路径 | 鉴权 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/chat/conversations` | 是 | 会话列表（最后一条、未读数） |
| GET | `/api/chat/messages/{peerId}` | 是 | 历史消息（同时将对方发来的消息标记已读） |
| GET | `/api/chat/unread` | 是 | 未读总数 |
| POST | `/api/chat/read/{peerId}` | 是 | 标记与某人的消息已读 |

## 7. 评价、通知、地址、反馈、上传

| 方法 | 路径 | 鉴权 | 说明 |
| --- | --- | --- | --- |
| POST | `/api/reviews` | 是 | 评价 `{orderId, rating, content}`，评价后重算对方信用分 |
| GET | `/api/reviews/user/{userId}` | 否 | 用户收到的评价 |
| GET | `/api/reviews/book/{bookId}` | 否 | 该书卖家的评价 |
| GET | `/api/reviews/stats/{userId}` | 否 | 评价统计 |
| GET | `/api/notifications?page=&size=` | 是 | 通知列表 |
| GET | `/api/notifications/unread-count` | 是 | 未读数 |
| PUT | `/api/notifications/{id}/read` | 是 | 标记已读 |
| PUT | `/api/notifications/read-all` | 是 | 全部已读 |
| GET/POST/PUT/DELETE | `/api/addresses` | 是 | 收货地址 CRUD（最多 20 个，首个自动设为默认） |
| PUT | `/api/addresses/{id}/default` | 是 | 设为默认地址 |
| POST | `/api/feedback` | 是 | 提交反馈 |
| GET | `/api/feedback/my` | 是 | 我的反馈 |
| POST | `/api/upload/image` | 是 | 图片上传（multipart `file` + `scene=book|avatar|after_sale|report`），返回 `{url}` |

上传限制：jpg/jpeg/png/gif/webp；Content-Type 必须为图片；Magic Bytes 校验；≤10MB。
`after_sale`/`report` 凭证写入 `evidence/` 子目录，单文件 ≤5MB、每人每日 20 个，
访问 `/uploads/evidence/**` 需登录且为上传者本人或管理员。

## 8. 管理后台（均需 ADMIN）

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/admin/statistics` | 用户/书籍/订单/交易额/7 日趋势/分类分布 |
| GET | `/api/admin/users?page=&size=&keyword=` | 用户列表（手机、邮箱脱敏） |
| PUT | `/api/admin/users/{id}/status` | 启用/禁用 `{status:0|1}`，禁用后令牌立即失效 |
| GET | `/api/admin/books?status=pending|audited&keyword=` | 书籍审核列表 |
| PUT | `/api/admin/books/{id}/audit` | 审核 `{action: approve|reject|republish, reason}` |
| GET | `/api/admin/orders?status=&keyword=&page=&size=` | 订单查询 |
| POST | `/api/admin/orders/scan-timeout` | 立即扫描超时未付款订单 |
| GET | `/api/admin/audit-logs?action=&page=&size=` | 审计日志 |
| GET/POST/DELETE | `/api/admin/categories` | 分类维护 |
| GET/POST/PUT/DELETE | `/api/admin/announcements` | 公告维护 |
| GET | `/api/admin/feedback?status=` | 反馈列表 |
| PUT | `/api/admin/feedback/{id}/reply` | 回复反馈 |
| GET | `/api/public/stats` | 首页公开统计（无需登录） |

审核动作会写入审计日志并向发布者发送通知；驳回必须填写原因。

## 9. 支付

| 方法 | 路径 | 鉴权 | 说明 |
| --- | --- | --- | --- |
| POST | `/api/payments` | 是 | 创建支付单 `{orderId, channel?}`，返回 `paymentNo/payUrl/expireAt`；同单未过期支付单复用 |
| GET | `/api/payments/order/{orderId}` | 是 | 查询订单最新支付单 |
| POST | `/api/payments/mock/pay` | 是 | Mock 收银台确认支付 `{paymentNo}`，走与真实回调一致的验签链路 |
| POST | `/api/payments/callback/{channel}` | 否（验签） | 渠道异步回调，HMAC/渠道签名校验，幂等入账 |

超时关单：支付单 15 分钟过期自动关闭；订单 30 分钟未支付自动取消并恢复书籍上架；
订单关闭后收到支付成功回调会自动创建退款单原路退回。

## 10. 售后与仲裁

| 方法 | 路径 | 鉴权 | 说明 |
| --- | --- | --- | --- |
| POST | `/api/after-sales` | 买家 | `{orderId,type:refund_only|return_refund|dispute,reasonCode,description,amount,images}` |
| GET | `/api/after-sales?side=buyer|seller&status=` | 是 | 我的售后列表 |
| GET | `/api/after-sales/{id}` | 双方/管理员 | 详情，含流转 `events` |
| POST | `/api/after-sales/{id}/seller-handle` | 卖家 | `{action:approve|reject|confirm_return, reply}` |
| POST | `/api/after-sales/{id}/return-ship` | 买家 | `{carrierCode, trackingNo}` |
| POST | `/api/after-sales/{id}/escalate` | 买家 | 申请平台介入 |
| POST | `/api/after-sales/{id}/cancel` | 买家 | 撤销（仅 applied/seller_rejected） |
| POST | `/api/after-sales/{id}/evidence` | 双方 | 补充举证 `{content}` |

状态：`applied → seller_approved → returning → returned → refunded`；
`applied → seller_rejected → arbitrating → arbitrated/refunded`；纠纷单直接进入 `arbitrating`。

## 11. 物流

| 方法 | 路径 | 鉴权 | 说明 |
| --- | --- | --- | --- |
| POST | `/api/orders/{id}/ship` | 卖家 | `{carrierCode, trackingNo?}`，未填运单号由渠道生成 |
| GET | `/api/orders/{id}/tracking` | 买家/卖家/管理员 | 拉取并落库轨迹，返回倒序 `tracks` |

## 12. 实名与短信

| 方法 | 路径 | 鉴权 | 说明 |
| --- | --- | --- | --- |
| POST | `/api/verification/sms` | 否 | `{phone, scene}` 发送验证码；scene 仅限 `register/login/realname/change_phone/reset`；同号 60 秒一次、每日 10 条、同 IP 每小时 30 条 |
| POST | `/api/verification/real-name` | 是 | `{realName,idNo,phone,smsCode}` 实名认证 |
| GET | `/api/verification/status` | 是 | 实名状态（姓名/证件号脱敏） |

## 13. 举报与申诉

| 方法 | 路径 | 鉴权 | 说明 |
| --- | --- | --- | --- |
| POST | `/api/reports` | 是 | `{targetType:book|review|message|user,targetId,reasonCode,description,images}` |
| GET | `/api/reports/my` | 是 | 我的举报 |
| POST | `/api/appeals` | 是 | `{targetType,targetId,reason}` 处罚申诉 |
| GET | `/api/appeals/my` | 是 | 我的申诉 |

## 14. 隐私

| 方法 | 路径 | 鉴权 | 说明 |
| --- | --- | --- | --- |
| POST | `/api/privacy/consents` | 是 | 记录同意/撤回 `{policyType,accept}`；政策版本由服务端写入 |
| GET | `/api/privacy/consents` | 是 | 同意历史 |
| GET | `/api/privacy/consent-status` | 是 | 当前政策版本、是否已同意、是否需重新同意 |
| POST | `/api/privacy/export` | 是 | 创建异步导出任务，返回任务 id/状态；每日 3 次、单用户并发 1 |
| GET | `/api/privacy/export/{id}` | 是 | 查询导出任务状态与过期时间（默认 7 天） |
| GET | `/api/privacy/export/{id}/download` | 是 | 下载导出 JSON（仅本人、未过期） |
| POST | `/api/privacy/delete` | 是 | 注销 `{password, reason}`，清理地址/消息/评价/实名/同意/日志并下架在售书籍 |
| GET | `/api/privacy/requests` | 是 | 导出/注销申请记录 |

## 15. 治理后台（ADMIN）

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/admin/after-sales?status=&keyword=` | 售后列表 |
| POST | `/api/admin/after-sales/{id}/arbitrate` | 仲裁 `{result:refund|partial_refund|reject, amount, note}` |
| GET | `/api/admin/reviews?status=pending` | 评价审核列表 |
| POST | `/api/admin/reviews/{id}/moderate` | `{action:approve|reject, note}` |
| GET | `/api/admin/moderation/assets?status=pending` | 图片审核队列（分页） |
| POST | `/api/admin/moderation/assets/{id}/review` | `{action:approve|reject, note}`，同一资产只能处理一次 |
| GET | `/api/admin/reports?status=` | 举报列表 |
| POST | `/api/admin/reports/{id}/handle` | `{action:accept|reject, note}`，受理后下架内容 |
| GET | `/api/admin/appeals?status=` | 申诉列表 |
| POST | `/api/admin/appeals/{id}/handle` | `{action:accept|reject, note}`，通过后恢复内容 |
| GET/POST/DELETE | `/api/admin/sensitive-words` | 敏感词维护（等级 1-3） |

## 16. 可观测性

| 路径 | 说明 |
| --- | --- |
| `GET /actuator/health` | 健康检查（含 DB），公开 |
| `GET /actuator/info` | 应用信息，公开 |
| `GET /actuator/metrics` | JVM/HTTP/业务指标，需 ADMIN |
| `GET /actuator/prometheus` | Prometheus 抓取，需 ADMIN |

每个响应包含 `X-Trace-Id`；服务端日志同样带 `traceId`。错误消息按 `Accept-Language` 返回
中文/英文/日文/韩文/西班牙文/法文。
