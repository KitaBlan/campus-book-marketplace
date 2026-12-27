-- 历史重复 success 支付单对账：同一订单只保留最早（id 最小）一条 success，
-- 其余标记为 needs_reconcile 并让生成列 active_order_id 归 NULL，
-- 保证 uk_active_order 可以建立；绝不伪造成“已退款”。
-- 说明：全新库/已清理库为幂等空操作；升级前 preflight 见 beforeMigrate.sql。

UPDATE `payment_order` p
JOIN (
  SELECT `order_id`, MIN(`id`) AS keep_id
  FROM `payment_order`
  WHERE `status` = 'success'
  GROUP BY `order_id`
  HAVING COUNT(*) > 1
) d ON p.`order_id` = d.`order_id`
SET p.`status` = 'needs_reconcile',
    p.`fail_reason` = 'duplicate_success_needs_reconcile',
    p.`version` = p.`version` + 1,
    p.`updated_at` = NOW()
WHERE p.`status` = 'success'
  AND p.`id` <> d.`keep_id`;
