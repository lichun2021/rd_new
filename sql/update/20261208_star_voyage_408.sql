-- 活动 408（星轨溯源）玩家数据表幂等建表脚本
-- 仅新增独立表，不影响存量表结构与旧账号数据。
CREATE TABLE IF NOT EXISTS `activity_star_voyage` (
  `id` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '主键UUID',
  `playerId` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '玩家ID',
  `termId` int(11) NOT NULL DEFAULT 0 COMMENT '活动期数',
  `drawItems` text COLLATE utf8mb4_unicode_ci COMMENT '当前轮次已抽中奖池ID列表',
  `finishCnt` int(11) NOT NULL DEFAULT 0 COMMENT '已完成溯源轮次数',
  `totalDrawCnt` int(11) NOT NULL DEFAULT 0 COMMENT '本期累计抽取总次数',
  `lastDrawTime` bigint(20) NOT NULL DEFAULT 0 COMMENT '上次抽取时间戳(ms)',
  `dayTime` bigint(20) NOT NULL DEFAULT 0 COMMENT '上次跨天重置时间戳(ms)',
  `achieveItems` text COLLATE utf8mb4_unicode_ci COMMENT '活动成就列表序列化',
  `createTime` bigint(20) NOT NULL DEFAULT 0 COMMENT '创建时间(ms)',
  `updateTime` bigint(20) NOT NULL DEFAULT 0 COMMENT '更新时间(ms)',
  `invalid` tinyint(1) NOT NULL DEFAULT 0 COMMENT '是否失效',
  PRIMARY KEY (`id`),
  KEY `idx_star_voyage_player_term` (`playerId`, `termId`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='活动408星轨溯源玩家数据表';
