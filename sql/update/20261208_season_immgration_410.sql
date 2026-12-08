-- 活动410（赛季移民）玩家数据表 & 分布式迁移事务审计回滚表（幂等脚本）
-- 仅新增两张独立表，不修改任何历史表结构，兼容旧账号与旧存档。

CREATE TABLE IF NOT EXISTS `activity_season_immgration` (
  `id` varchar(64) NOT NULL COMMENT '主键UUID',
  `playerId` varchar(64) NOT NULL COMMENT '玩家ID',
  `termId` int(11) NOT NULL DEFAULT 0 COMMENT '活动期数',
  `immgrated` tinyint(1) NOT NULL DEFAULT 0 COMMENT '本期是否已成功移民(0未移民,1已移民)',
  `targetServerId` varchar(32) NOT NULL DEFAULT '' COMMENT '最终迁入目标服ID',
  `immgrationTime` bigint(20) NOT NULL DEFAULT 0 COMMENT '成功移民时间戳(ms)',
  `applyInfo` text NOT NULL COMMENT '个人申请列表序列化(targetServerId:state)',
  `lastCostItemCount` int(11) NOT NULL DEFAULT 0 COMMENT '最近一次移民扣减21065003数量',
  `txId` varchar(64) NOT NULL DEFAULT '' COMMENT '最近一次移民事务ID',
  `txState` varchar(32) NOT NULL DEFAULT '' COMMENT '最近一次移民事务状态',
  `createTime` bigint(20) NOT NULL DEFAULT 0 COMMENT '创建时间',
  `updateTime` bigint(20) NOT NULL DEFAULT 0 COMMENT '更新时间',
  `invalid` tinyint(1) NOT NULL DEFAULT 0 COMMENT '是否失效',
  PRIMARY KEY (`id`),
  KEY `idx_player_term` (`playerId`, `termId`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='活动410赛季移民玩家数据表';

CREATE TABLE IF NOT EXISTS `season_immgration_tx_audit` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '自增主键',
  `txId` varchar(64) NOT NULL COMMENT '移民事务唯一ID',
  `termId` int(11) NOT NULL DEFAULT 0 COMMENT '活动期数',
  `immgrationType` int(11) NOT NULL DEFAULT 3 COMMENT '移民类型(1普通,2回流,3赛季移民410)',
  `playerId` varchar(64) NOT NULL COMMENT '玩家ID',
  `openId` varchar(128) NOT NULL DEFAULT '' COMMENT '账号OpenId',
  `fromServerId` varchar(32) NOT NULL DEFAULT '' COMMENT '原区服ID',
  `tarServerId` varchar(32) NOT NULL DEFAULT '' COMMENT '目标区服ID',
  `playerStrength` bigint(20) NOT NULL DEFAULT 0 COMMENT '移民时实时实力强度',
  `sourceRank` int(11) NOT NULL DEFAULT 0 COMMENT '原服实力排名',
  `projectedRank` int(11) NOT NULL DEFAULT 0 COMMENT '预计目标服实力排名',
  `costItemId` int(11) NOT NULL DEFAULT 21065003 COMMENT '消耗道具ID',
  `costItemCount` int(11) NOT NULL DEFAULT 0 COMMENT '消耗道具数量',
  `txState` varchar(32) NOT NULL DEFAULT 'INIT' COMMENT '事务状态(INIT/RESERVED/CONSUMED/FLUSHED/SENT/COMMITTED/ROLLED_BACK/FAILED)',
  `quotaReserved` tinyint(1) NOT NULL DEFAULT 0 COMMENT '是否已预占目标服额度',
  `quotaReleased` tinyint(1) NOT NULL DEFAULT 0 COMMENT '是否已释放目标服预占额度',
  `itemConsumed` tinyint(1) NOT NULL DEFAULT 0 COMMENT '是否已扣减道具',
  `itemRefunded` tinyint(1) NOT NULL DEFAULT 0 COMMENT '是否已退还道具',
  `banLoginCleared` tinyint(1) NOT NULL DEFAULT 0 COMMENT '是否已解除原服登录封禁',
  `rollbackReason` varchar(255) NOT NULL DEFAULT '' COMMENT '回滚原因',
  `createTime` bigint(20) NOT NULL DEFAULT 0 COMMENT '事务创建时间(ms)',
  `updateTime` bigint(20) NOT NULL DEFAULT 0 COMMENT '最后更新时间(ms)',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_tx_id` (`txId`),
  KEY `idx_player_state` (`playerId`, `txState`),
  KEY `idx_term_tar` (`termId`, `tarServerId`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='活动410赛季移民分布式事务审计与回滚日志表';
