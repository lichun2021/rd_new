-- WP8-A: 红警币独立订单账本表 & 活动409币享周年玩家数据表
-- 幂等脚本：可重复执行，不影响已有玩家数据与老表结构。
-- 请在目标游戏库中执行后再升级服务端。

CREATE TABLE IF NOT EXISTS `red_coin_order` (
  `billno` varchar(128) NOT NULL COMMENT '全局唯一订单号',
  `orderType` varchar(32) NOT NULL COMMENT '订单类型: RECHARGE/CONSUME',
  `status` varchar(32) NOT NULL COMMENT '订单状态: INIT/PENDING/PAID/DELIVERED/ROLLED_BACK/REPAIRED',
  `playerId` varchar(64) NOT NULL COMMENT '玩家ID',
  `puid` varchar(128) NOT NULL DEFAULT '' COMMENT '账号PUID',
  `serverId` varchar(32) NOT NULL DEFAULT '' COMMENT '服务器ID',
  `goodsId` varchar(64) NOT NULL DEFAULT '' COMMENT '商品或直购礼包ID',
  `payMoney` int(11) NOT NULL DEFAULT 0 COMMENT '订单金额(人民币分)',
  `coinAmount` int(11) NOT NULL DEFAULT 0 COMMENT '红警币数量',
  `token` varchar(256) NOT NULL DEFAULT '' COMMENT '支付票据或流水token',
  `riskNote` varchar(512) NOT NULL DEFAULT '' COMMENT '风控/回滚/补单审计备注',
  `orderTime` bigint(20) NOT NULL DEFAULT 0 COMMENT '业务时间戳(毫秒)',
  `createTime` bigint(20) NOT NULL DEFAULT 0 COMMENT '创建时间(毫秒)',
  `updateTime` bigint(20) NOT NULL DEFAULT 0 COMMENT '更新时间(毫秒)',
  `invalid` tinyint(1) NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
  PRIMARY KEY (`billno`),
  UNIQUE KEY `uk_red_coin_order_billno` (`billno`),
  KEY `idx_red_coin_order_player_time` (`playerId`, `orderTime`),
  KEY `idx_red_coin_order_player_type_status` (`playerId`, `orderType`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='红警币充值与消费账本订单表';

CREATE TABLE IF NOT EXISTS `activity_coin_festival` (
  `id` varchar(64) NOT NULL COMMENT '主键UUID',
  `playerId` varchar(64) NOT NULL COMMENT '玩家ID',
  `termId` int(11) NOT NULL DEFAULT 0 COMMENT '活动期数',
  `rechargeCoin` bigint(20) NOT NULL DEFAULT 0 COMMENT '活动期间累计充值红警币',
  `consumeCoin` bigint(20) NOT NULL DEFAULT 0 COMMENT '活动期间累计消耗红警币',
  `rechargeScore` bigint(20) NOT NULL DEFAULT 0 COMMENT '活动充值积分',
  `consumeScore` bigint(20) NOT NULL DEFAULT 0 COMMENT '活动消耗积分',
  `passExp` bigint(20) NOT NULL DEFAULT 0 COMMENT '军火战令累计经验',
  `passLevel` int(11) NOT NULL DEFAULT 1 COMMENT '军火战令当前等级',
  `authorityId` int(11) NOT NULL DEFAULT 0 COMMENT '已解锁付费战令权限ID(0未解锁)',
  `rewardNormalLevels` text COMMENT '已领取免费战令奖励等级列表',
  `rewardAdvancedLevels` text COMMENT '已领取付费战令奖励等级列表',
  `buyExpIds` text COMMENT '已购买战令经验ID列表',
  `shopItems` text COMMENT '限时商城已购商品计数映射',
  `achieveItems` text COMMENT '活动累充/累消任务成就列表',
  `tips` text COMMENT '兑换/提醒勾选列表',
  `createTime` bigint(20) NOT NULL DEFAULT 0 COMMENT '创建时间',
  `updateTime` bigint(20) NOT NULL DEFAULT 0 COMMENT '更新时间',
  `invalid` tinyint(1) NOT NULL DEFAULT 0 COMMENT '是否逻辑删除',
  PRIMARY KEY (`id`),
  KEY `idx_coin_festival_player_term` (`playerId`, `termId`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='活动409币享周年玩家数据表';
