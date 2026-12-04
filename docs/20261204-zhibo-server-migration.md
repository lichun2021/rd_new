# 2026 新版服务端移植同步（2026-12-04）

本次把 E:/rd_new 中累计的服务端移植代码合入 zhibo；保留 zhibo 原有历史和运行环境配置。包含协议源码、完整活动模块源码、服务器业务、XML/KV 配置、升级 SQL、兼容库源码和构建工具。Code_Proto/1.4.109 是原工程目录名称，本次没有为了版本名称移动协议文件。

## 功能与实现来源

- 泰能战士将官：解锁条件、8 兵种 × 5 模块 × 100 级、批量强化、材料校验与扣除、重复请求与版本校验、School 存档、属性/战力、军阶及外观投影。将官独立官方数值表未找到；4,040 行配置及缺失的数值规则为根据已有表和需求补充的本地实现。具体规则见 tools/content-migration-2026/general-rules-v1.json。
- 墨明 1125、荣耀谭雅 2002、莱因 1124 及有关战斗效果；英雄 ID 延续当前工程，1121 艾伦、1122 莱克莎、1123 雪拉保持不变。缺失的触发周期、上限等推导内容记录在同目录 morning/glory-tanya 规则文件，不标为官方后端源码。
- 超武、家园和八周年主题的累计代码与配置；推导效果参见 superweapon/homeland 规则文件。
- 星海战机包含配置、状态模型和本地 v1 读取协议。写请求仍由硬开关拒绝，不扣材料，不宣称完整写入玩法已经上线。
- 双 12 的限时秒杀与积分狂欢/巅峰荣耀配置随累计活动变更同步；日期为 2026-12-05 至 12-13，结束边界为 12-14 00:00:00。此 Git 提交没有设置线上 Redis 活动分组或启动活动。

## 分支合并处理

保留 zhibo 的英雄旧技能存档兼容、CheckerFactory 初始化失败中止、超武初始化顺序/缓存刷新/技能战力/配置热重载修复，以及分支独有的配置行和服务端属性。墨明与荣耀谭雅使用本次完整 runtime；删除已被 runtime 合并的旧重复魂技 Checker12921/12922/12923，移除主战坦克旧别名触发，避免新旧效果重复结算。超武 2221/2222/2223 仍保留 zhibo 的逐回合判定。

不包含本地连接配置、日志、账号数据、临时交付 ZIP、IDE 状态、编译缓存或本次本地测试文件。原有 tracked build 内容没有作为本次产物提交。

## 数据库与部署

将官当前接入的是既有 School/ConsumeItems 生命周期；不是独立 JDBC 实验实现，不提供物品与 School 跨实体保存的崩溃原子性保证。

部署将官前，对目标游戏数据库执行 sql/update/20261204_general_school_storage.sql，再更新相互匹配的业务与协议 JAR。脚本以 MEDIUMTEXT 新建或扩展 generalSerialized，保留已有数据。xml/plant_soldier_general_service.xml 的 writeEnabled 已为 1。

sql/update/20261106_authored_plant_general.sql 是早期 TEXT 版本，已由上述脚本替代；20261107_general_canonical_core.sql 及 general/durability 是未接入的独立持久化实验。它们随源码保留用于追溯，**不要按文件名批量执行所有历史 SQL**。超武旧库如缺 omegaPosLevel，仍需核对 20261013_manhattan_omega.sql。

本次仅提交和推送代码，没有连接线上数据库、部署游戏进程或重启服务。

## 构建与验证

对合并后的 zhibo 工作树执行完整离线构建：136 个协议 Java、3,558 个活动 Java、6,036 个服务器 Java；业务使用实际 JDK 8，协议使用 JDK 17 --release 8，使用 AspectJ 1.8.9 织入。完整构建通过且输入哈希稳定。

将官当前配置及新构建 JAR 的本地验收：16,816 项断言通过，覆盖完整强化流程、重放、边界、属性与存档。直播服原有超武运行测试通过，包含先加载超武后加载基地、技能变化后缓存刷新、配置映射及全部战斗 Checker 初始化；另核对墨明和荣耀谭雅新 runtime 的注册。缺配置的将官负向用例产生一条预期 Warning；编译器保留项目既有 unchecked/deprecated 提示。这些结果不替代真实登录、跨服、重启或完整战斗服验收。

配置静态检查覆盖 47 个 XML 表和 16 个 KV 文件。battle_soldier_honor 原分支已有 30 组重复复合键且值不同；本次核对其键、行内容及顺序与原 zhibo 完全一致，没有新增重键，也没有在同步代码时改动这批历史数值。

仓库旧 test_hero_protocol_artifact.py 的 3 个测试中有 1 项未通过：它硬编码 EFF_10101 等 6 个旧家园枚举名，而当前协议使用 HOME_* 名称。本次独立运行时检查覆盖其全部 49 个数值契约及 valueOf 数字解析，共 98 项断言通过；旧测试名称断言没有作为本次本地测试文件提交，也没有将旧套件报告成全部通过。

lib/gameprotocol.jar、gameactivity.jar、gamelib.jar 同步为本次构建的配套依赖。gameserver.jar 为离线候选构建产物，未作为缓存提交；部署需从本次源码构建，不能使用旧 build/classes。

构建工具在 tools/content-migration-2026；完整用法见 README-server-foundation.md。依赖清单与 provenance 保留本机原始路径及 SHA256，换机器需要准备相同哈希的第三方依赖并显式更新路径，不能直接假定旧路径可用。重新构建兼容库时，传入：

```text
--original-library <repo>/compat/content-migration-2026/baseline/gamelib.jar
```

该文件是哈希校验通过的原始兼容库基线；lib/gamelib.jar 则是更新后的运行依赖。新增可选参数已通过一次实际重建验证，输出与验收的兼容库完全一致。
