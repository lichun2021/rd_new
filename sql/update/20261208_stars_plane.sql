-- 星轨战机系统数据表幂等建表脚本
-- 兼容存量服升级：旧账号首次访问时按需初始化默认机场1级、方案1、空编队，不影响既有数据。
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
