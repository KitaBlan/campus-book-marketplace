-- P0 stage-1: 同一订单只允许一个活跃支付单；记录实际入账支付单，支持重复支付自动退款。
-- 不修改 V1-V9 历史迁移。

-- 若某订单已有成功支付，关闭其余仍在 created/paying 的支付单，避免重复扣款。
UPDATE `payment_order` p
JOIN (SELECT DISTINCT `order_id` FROM `payment_order` WHERE `status` = 'success') s
  ON p.`order_id` = s.`order_id`
SET p.`status` = 'closed',
    p.`fail_reason` = 'duplicate_active_payment_before_v10',
    p.`version` = p.`version` + 1,
    p.`updated_at` = NOW()
WHERE p.`status` IN ('created', 'paying');

-- 无成功支付时，每个订单只保留最新一张 created/paying 支付单。
UPDATE `payment_order` p
JOIN (
  SELECT `order_id`, MAX(`id`) AS keep_id
  FROM `payment_order`
  WHERE `status` IN ('created', 'paying')
  GROUP BY `order_id`
) d ON p.`order_id` = d.`order_id`
   AND p.`status` IN ('created', 'paying')
   AND p.`id` <> d.`keep_id`
SET p.`status` = 'closed',
    p.`fail_reason` = 'duplicate_active_payment_before_v10',
    p.`version` = p.`version` + 1,
    p.`updated_at` = NOW();

-- 活跃支付单唯一：created/paying/success 期间 active_order_id = order_id，其余为 NULL。
ALTER TABLE `payment_order`
  ADD COLUMN `active_order_id` BIGINT
      GENERATED ALWAYS AS (CASE WHEN `status` IN ('created', 'paying', 'success') THEN `order_id` ELSE NULL END) STORED
      COMMENT '活跃支付单唯一键：同一订单同时只允许一条',
  ADD UNIQUE KEY `uk_active_order` (`active_order_id`);

-- 订单记录实际入账的支付单，用于识别同一订单的第二笔成功支付。
ALTER TABLE `orders`
  ADD COLUMN `pay_payment_no` VARCHAR(32) DEFAULT NULL COMMENT '实际入账的支付单号' AFTER `status`;

UPDATE `orders` o
SET o.`pay_payment_no` = (
  SELECT p.`payment_no`
  FROM `payment_order` p
  WHERE p.`order_id` = o.`id`
    AND p.`status` IN ('success', 'partial_refunded', 'refunded')
  ORDER BY p.`id` DESC
  LIMIT 1
)
WHERE o.`status` IN ('paid', 'shipped', 'received', 'completed')
  AND o.`pay_payment_no` IS NULL;

CREATE INDEX `idx_orders_pay_payment_no` ON `orders` (`pay_payment_no`);
