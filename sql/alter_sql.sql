-- ============================================================================
-- 红警OL 2026 新版服务端全量增量升级脚本（基于线上库 sql/game2.sql 比对生成）
-- 目标数据库版本：MySQL 5.7.x (utf8mb4 / utf8mb4_unicode_ci)
-- 适用范围：WP1 ~ WP8 全部服务端功能（含 377 个 JPA @Entity 全量核验）
-- 特性：
--   1. 100% 幂等，可安全重复执行，不删改任何存量表与玩家历史数据；
--   2. 不包含任何废弃实验表（已排除 20261106 / 20261107 旧稿及 1121~1124 错误迁移）；
--   3. 实测比对 game2.sql：
--      - manhattan.omegaPosLevel 已存在（保留防御性幂等检查，兼容其它未升级区服）
--      - plant_soldier_school 缺失 generalSerialized 列 -> 自动补齐 MEDIUMTEXT
--      - 缺失 6 张新表 -> 自动幂等建表：
--          1) stars_plane                 (WP7 星轨战机)
--          2) red_coin_order              (WP8-A 红警币账本订单)
--          3) activity_coin_festival      (WP8-A 活动409 币享周年)
--          4) activity_star_voyage        (WP8-B 活动408 星轨溯源)
--          5) activity_season_immgration  (WP8-C 活动410 赛季移民)
--          6) season_immgration_tx_audit  (WP8-C 活动410 迁移事务审计)
-- 使用方式：
--   先选中目标游戏库（如 USE game_9998;），然后执行本脚本。
--   例：mysql -u root -p game_9998 < alter_sql.sql
-- ============================================================================

SET NAMES utf8mb4;

-- ----------------------------------------------------------------------------
-- 1. [防御校验] manhattan.omegaPosLevel（WP6 欧米伽超武）
--    说明：game2.sql 中已存在该列，此处自动跳过；若其他区服老库缺失则自动补齐。
-- ----------------------------------------------------------------------------
SET @col_manhattan_omega = (
    SELECT COUNT(*)
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'manhattan'
      AND COLUMN_NAME = 'omegaPosLevel'
);
SET @sql_manhattan_omega = IF(
    @col_manhattan_omega = 0,
    'ALTER TABLE `manhattan` ADD COLUMN `omegaPosLevel` varchar(512) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '''' AFTER `posLevel`',
    'SELECT ''[SKIP] manhattan.omegaPosLevel already exists'' AS step_1_result'
);
PREPARE stmt_manhattan_omega FROM @sql_manhattan_omega;
EXECUTE stmt_manhattan_omega;
DEALLOCATE PREPARE stmt_manhattan_omega;

-- ----------------------------------------------------------------------------
-- 2. [必需变更] plant_soldier_school.generalSerialized（WP2 泰能战士将官强化）
--    说明：game2.sql 当前缺失此列；若不存在则新增 MEDIUMTEXT，若早期建为 TEXT 则扩容为 MEDIUMTEXT。
-- ----------------------------------------------------------------------------
SET @col_general_type = (
    SELECT LOWER(DATA_TYPE)
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'plant_soldier_school'
      AND COLUMN_NAME = 'generalSerialized'
    LIMIT 1
);
SET @sql_general_col = CASE
    WHEN @col_general_type IS NULL THEN
        'ALTER TABLE `plant_soldier_school` ADD COLUMN `generalSerialized` mediumtext COLLATE utf8mb4_unicode_ci NULL COMMENT ''泰能战士将官5模块强化数据JSON'' AFTER `switchInfo`'
    WHEN @col_general_type = 'text' THEN
        'ALTER TABLE `plant_soldier_school` MODIFY COLUMN `generalSerialized` mediumtext COLLATE utf8mb4_unicode_ci NULL COMMENT ''泰能战士将官5模块强化数据JSON'''
    ELSE
        'SELECT ''[SKIP] plant_soldier_school.generalSerialized already ready'' AS step_2_result'
END;
PREPARE stmt_general_col FROM @sql_general_col;
EXECUTE stmt_general_col;
DEALLOCATE PREPARE stmt_general_col;

-- ----------------------------------------------------------------------------
-- 3. [新增表] stars_plane（WP7 星轨战机系统）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `stars_plane` (
  `id` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '主键UUID',
  `playerId` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '玩家ID',
  `airportLevel` int(11) NOT NULL DEFAULT '1' COMMENT '星轨机场等级',
  `currSuit` int(11) NOT NULL DEFAULT '1' COMMENT '当前出战编队方案ID(1-8)',
  `fightersJson` text COLLATE utf8mb4_unicode_ci COMMENT '已解锁战机列表JSON',
  `suitsJson` text COLLATE utf8mb4_unicode_ci COMMENT '8套编队配置JSON',
  `createTime` bigint(20) NOT NULL DEFAULT '0' COMMENT '创建时间',
  `updateTime` bigint(20) NOT NULL DEFAULT '0' COMMENT '更新时间',
  `invalid` int(11) NOT NULL DEFAULT '0' COMMENT '是否失效',
  PRIMARY KEY (`id`),
  KEY `playerId_index` (`playerId`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='星轨战机系统数据表';

-- ----------------------------------------------------------------------------
-- 4. [新增表] red_coin_order（WP8-A 红警币充值与直购消费账本表）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `red_coin_order` (
  `billno` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '全局唯一订单号',
  `orderType` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '订单类型: RECHARGE/CONSUME',
  `status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '订单状态: INIT/PENDING/PAID/DELIVERED/ROLLED_BACK/REPAIRED',
  `playerId` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '玩家ID',
  `puid` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '账号PUID',
  `serverId` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '服务器ID',
  `goodsId` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '商品或直购礼包ID',
  `payMoney` int(11) NOT NULL DEFAULT '0' COMMENT '订单金额(人民币分)',
  `coinAmount` int(11) NOT NULL DEFAULT '0' COMMENT '红警币数量',
  `token` varchar(256) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '支付票据或流水token',
  `riskNote` varchar(512) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '风控/回滚/补单审计备注',
  `orderTime` bigint(20) NOT NULL DEFAULT '0' COMMENT '业务时间戳(毫秒)',
  `createTime` bigint(20) NOT NULL DEFAULT '0' COMMENT '创建时间(毫秒)',
  `updateTime` bigint(20) NOT NULL DEFAULT '0' COMMENT '更新时间(毫秒)',
  `invalid` tinyint(1) NOT NULL DEFAULT '0' COMMENT '是否逻辑删除',
  PRIMARY KEY (`billno`),
  UNIQUE KEY `uk_red_coin_order_billno` (`billno`),
  KEY `idx_red_coin_order_player_time` (`playerId`, `orderTime`),
  KEY `idx_red_coin_order_player_type_status` (`playerId`, `orderType`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='红警币充值与消费账本订单表';

-- ----------------------------------------------------------------------------
-- 5. [新增表] activity_coin_festival（WP8-A 活动409 币享周年）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `activity_coin_festival` (
  `id` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '主键UUID',
  `playerId` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '玩家ID',
  `termId` int(11) NOT NULL DEFAULT '0' COMMENT '活动期数',
  `rechargeCoin` bigint(20) NOT NULL DEFAULT '0' COMMENT '活动期间累计充值红警币',
  `consumeCoin` bigint(20) NOT NULL DEFAULT '0' COMMENT '活动期间累计消耗红警币',
  `rechargeScore` bigint(20) NOT NULL DEFAULT '0' COMMENT '活动充值积分',
  `consumeScore` bigint(20) NOT NULL DEFAULT '0' COMMENT '活动消耗积分',
  `passExp` bigint(20) NOT NULL DEFAULT '0' COMMENT '军火战令累计经验',
  `passLevel` int(11) NOT NULL DEFAULT '1' COMMENT '军火战令当前等级',
  `authorityId` int(11) NOT NULL DEFAULT '0' COMMENT '已解锁付费战令权限ID(0未解锁)',
  `rewardNormalLevels` text COLLATE utf8mb4_unicode_ci COMMENT '已领取免费战令奖励等级列表',
  `rewardAdvancedLevels` text COLLATE utf8mb4_unicode_ci COMMENT '已领取付费战令奖励等级列表',
  `buyExpIds` text COLLATE utf8mb4_unicode_ci COMMENT '已购买战令经验ID列表',
  `shopItems` text COLLATE utf8mb4_unicode_ci COMMENT '限时商城已购商品计数映射',
  `achieveItems` text COLLATE utf8mb4_unicode_ci COMMENT '活动累充/累消任务成就列表',
  `tips` text COLLATE utf8mb4_unicode_ci COMMENT '兑换/提醒勾选列表',
  `createTime` bigint(20) NOT NULL DEFAULT '0' COMMENT '创建时间',
  `updateTime` bigint(20) NOT NULL DEFAULT '0' COMMENT '更新时间',
  `invalid` tinyint(1) NOT NULL DEFAULT '0' COMMENT '是否逻辑删除',
  PRIMARY KEY (`id`),
  KEY `idx_coin_festival_player_term` (`playerId`, `termId`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='活动409币享周年玩家数据表';

-- ----------------------------------------------------------------------------
-- 6. [新增表] activity_star_voyage（WP8-B 活动408 星轨溯源）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `activity_star_voyage` (
  `id` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '主键UUID',
  `playerId` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '玩家ID',
  `termId` int(11) NOT NULL DEFAULT '0' COMMENT '活动期数',
  `drawItems` text COLLATE utf8mb4_unicode_ci COMMENT '当前轮次已抽中奖池ID列表',
  `finishCnt` int(11) NOT NULL DEFAULT '0' COMMENT '已完成溯源轮次数',
  `totalDrawCnt` int(11) NOT NULL DEFAULT '0' COMMENT '本期累计抽取总次数',
  `lastDrawTime` bigint(20) NOT NULL DEFAULT '0' COMMENT '上次抽取时间戳(ms)',
  `dayTime` bigint(20) NOT NULL DEFAULT '0' COMMENT '上次跨天重置时间戳(ms)',
  `achieveItems` text COLLATE utf8mb4_unicode_ci COMMENT '活动成就列表序列化',
  `createTime` bigint(20) NOT NULL DEFAULT '0' COMMENT '创建时间(ms)',
  `updateTime` bigint(20) NOT NULL DEFAULT '0' COMMENT '更新时间(ms)',
  `invalid` tinyint(1) NOT NULL DEFAULT '0' COMMENT '是否失效',
  PRIMARY KEY (`id`),
  KEY `idx_star_voyage_player_term` (`playerId`, `termId`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='活动408星轨溯源玩家数据表';

-- ----------------------------------------------------------------------------
-- 7. [新增表] activity_season_immgration（WP8-C 活动410 赛季移民玩家数据）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `activity_season_immgration` (
  `id` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '主键UUID',
  `playerId` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '玩家ID',
  `termId` int(11) NOT NULL DEFAULT '0' COMMENT '活动期数',
  `immgrated` tinyint(1) NOT NULL DEFAULT '0' COMMENT '本期是否已成功移民(0未移民,1已移民)',
  `targetServerId` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '最终迁入目标服ID',
  `immgrationTime` bigint(20) NOT NULL DEFAULT '0' COMMENT '成功移民时间戳(ms)',
  `applyInfo` text COLLATE utf8mb4_unicode_ci COMMENT '个人申请列表序列化(targetServerId:state)',
  `lastCostItemCount` int(11) NOT NULL DEFAULT '0' COMMENT '最近一次移民扣减21065003数量',
  `txId` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '最近一次移民事务ID',
  `txState` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '最近一次移民事务状态',
  `createTime` bigint(20) NOT NULL DEFAULT '0' COMMENT '创建时间',
  `updateTime` bigint(20) NOT NULL DEFAULT '0' COMMENT '更新时间',
  `invalid` tinyint(1) NOT NULL DEFAULT '0' COMMENT '是否失效',
  PRIMARY KEY (`id`),
  KEY `idx_player_term` (`playerId`, `termId`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='活动410赛季移民玩家数据表';

-- ----------------------------------------------------------------------------
-- 8. [新增表] season_immgration_tx_audit（WP8-C 活动410 分布式事务审计与回滚表）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `season_immgration_tx_audit` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '自增主键',
  `txId` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '移民事务唯一ID',
  `termId` int(11) NOT NULL DEFAULT '0' COMMENT '活动期数',
  `immgrationType` int(11) NOT NULL DEFAULT '3' COMMENT '移民类型(1普通,2回流,3赛季移民410)',
  `playerId` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '玩家ID',
  `openId` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '账号OpenId',
  `fromServerId` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '原区服ID',
  `tarServerId` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '目标区服ID',
  `playerStrength` bigint(20) NOT NULL DEFAULT '0' COMMENT '移民时实时实力强度',
  `sourceRank` int(11) NOT NULL DEFAULT '0' COMMENT '原服实力排名',
  `projectedRank` int(11) NOT NULL DEFAULT '0' COMMENT '预计目标服实力排名',
  `costItemId` int(11) NOT NULL DEFAULT '21065003' COMMENT '消耗道具ID',
  `costItemCount` int(11) NOT NULL DEFAULT '0' COMMENT '消耗道具数量',
  `txState` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'INIT' COMMENT '事务状态(INIT/RESERVED/CONSUMED/FLUSHED/SENT/COMMITTED/ROLLED_BACK/FAILED)',
  `quotaReserved` tinyint(1) NOT NULL DEFAULT '0' COMMENT '是否已预占目标服额度',
  `quotaReleased` tinyint(1) NOT NULL DEFAULT '0' COMMENT '是否已释放目标服预占额度',
  `itemConsumed` tinyint(1) NOT NULL DEFAULT '0' COMMENT '是否已扣减道具',
  `itemRefunded` tinyint(1) NOT NULL DEFAULT '0' COMMENT '是否已退还道具',
  `banLoginCleared` tinyint(1) NOT NULL DEFAULT '0' COMMENT '是否已解除原服登录封禁',
  `rollbackReason` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '回滚原因',
  `createTime` bigint(20) NOT NULL DEFAULT '0' COMMENT '事务创建时间(ms)',
  `updateTime` bigint(20) NOT NULL DEFAULT '0' COMMENT '最后更新时间(ms)',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_tx_id` (`txId`),
  KEY `idx_player_state` (`playerId`, `txState`),
  KEY `idx_term_tar` (`termId`, `tarServerId`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='活动410赛季移民分布式事务审计与回滚日志表';

-- ----------------------------------------------------------------------------
-- 9. 执行后自动自检（确认新增字段与 6 张新表均已就位）
-- ----------------------------------------------------------------------------
SELECT TABLE_NAME, COLUMN_NAME, COLUMN_TYPE
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = DATABASE()
  AND (
    (TABLE_NAME = 'manhattan' AND COLUMN_NAME = 'omegaPosLevel')
    OR (TABLE_NAME = 'plant_soldier_school' AND COLUMN_NAME = 'generalSerialized')
  );

SELECT TABLE_NAME, ENGINE, TABLE_COLLATION
FROM information_schema.TABLES
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME IN (
    'stars_plane',
    'red_coin_order',
    'activity_coin_festival',
    'activity_star_voyage',
    'activity_season_immgration',
    'season_immgration_tx_audit'
  )
ORDER BY TABLE_NAME;
