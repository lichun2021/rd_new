# 当前服务端完整源码候选构建

`build_server_foundation.py` 只生成新的隔离候选；它不启动游戏、服务、数据库或修改 live JAR。业务使用实际 JDK 8，协议使用 JDK 17 `javac --release 8`，全部产物保持 Java 8 class major 52。实际 JDK 8 编译当前超大 Effect 枚举会报 `code too large`，因此协议编译器与运行版本分开选择。

```powershell
python.exe -X utf8 E:/LocalRed/Dev_Tools/ContentMigration2026/build_server_foundation.py `
  --server-root E:/rd_new `
  --jdk 'C:/Program Files/Java/jdk1.8.0_181' `
  --protocol-jdk 'C:/Program Files/Java/jdk-17' `
  --compat-result 'E:/LocalRed/Temp/ServerFoundation20261107/task2/compat-candidate-1/result.json' `
  --output '<new isolated output directory outside server-root>'
```

示例明确选择已审核的 **extended compatibility result**（`task2/compat-candidate-1/result.json`，补齐七个恢复的 MsgId）；原始 Task1 result 是不可改写的历史证据，不作为当前完整构建输入。重新构建时仍须核对该 extended result 及全部输入身份。

`--dependency-manifest` 默认使用同目录 `server-foundation-dependencies.json`。该清单按旧完整源码诊断的实际 classpath 固定顺序、路径和 SHA256，优先选择当前 server/lib 的同名依赖，其他来自已有 Publish/lib；四个零 class 的源码/文档 JAR 不参与编译。旧 gamelib、gameprotocol、gameactivity、gameserver JAR 不能作为依赖。已有 Hawk、gamelog 和第三方库为外部二进制依赖，并非从本阶段未提供的源码重建。AspectJ tools 与 runtime 固定为实际 1.8.9。

工具先验证已 review 的兼容库 result、候选 SHA 和其输入哈希，复制其精确字节。然后枚举完整生产源码：当前 Code_Proto/1.4.109 目录的全部 Java 协议、完整 GameAcitivity/GameActivity Java、主 src/main/java 与 idipscript。实际计数写入清单，不能删源匹配预期。活动与主源码分别 javac 编译，再分别以自己的原始 .aj 及 raw class 目录作 AspectJ inpath；活动 DBEntityAspect 不参与主源码织入，主 DBEntityAspect/ObeliskAspect 不参与活动织入。

编译关闭 annotation processing 与隐式 sourcepath。外部依赖的 manifest Class-Path 被拒绝，防止引入未声明路径。工具列出原有第三方类重叠及显式优先级；候选四 JAR 内部和彼此不允许重复类，也不允许覆盖外部依赖类。生产目录中原有的类名不能仅因带 Test 字样而被删除；本阶段验证 fixture 和输出均位于独立 Temp，不能进入生产 JAR。资源只接受实际已确认的主 `svn_info.txt`，其他资源增量需先核对。主 JAR 保留 `Main-Class: com.hawk.game.GsMain`。

Java 编译使用空 `-sourcepath`。实际 AspectJ1.8.9 不支持该 javac 选项；织入使用空 `-sourceroots`、显式 .aj 与本次成功 raw class inpath，输出必须精确等于 raw classes 加对应 aspect 类，防止隐式编译其他源码。AspectJ 参数直接传入并在 receipt 完整记录。

业务 javac 显式使用该实际 JDK8 的 `jre/lib/rt.jar` 为 bootclasspath，与之前全源码诊断一致。当前源码确实引用其中的内部 ASM 和 NotNull 类型；默认平台符号视图会隐藏这些实际存在的类型。此选择保留真实 JDK8 编译/运行约束，不引入自制 JDK 类型或替代 stub。

候选 JAR 不写旧多仓布局的 Class-Path。后续离线验证应使用 `result.json` 中四份 artifacts 的路径和精确 SHA，按 `dependencies.json` 的有序路径组成显式 classpath；不要使用 `java -jar` 猜测依赖，也不要复制私有 cfg。依赖清单不表示完整服务运行环境已验证。

输出包括 `candidate/lib/{gamelib,gameprotocol,gameactivity,gameserver}.jar`、`sources.json`、`dependencies.json`、完整 dependency/artifact entry manifests、前后 `inputs.json` 和每阶段完整 command.json/output.log。每条命令使用独立 cwd/TMP/TEMP，记录 argv、完整 argfile、起止/耗时/exit、日志 SHA 与前后输入。任何失败结果保持 `success=false`；失败目录和 partial 输出用于诊断，不得作为候选交付或回填旧类。下游仅消费 success=true、exit=0、changed_inputs=[] 且全部哈希匹配的结果。

只有活动/主源码发生已授权修改时，可用 `--reuse-protocol-from '<earlier build directory>'` 复用其中独立成功的协议阶段。工具核对协议源码完整清单、JDK17/protobuf 输入哈希、原有成功命令与完整日志、argfile 中 `--release 8` 和唯一 protobuf classpath、完整条目与 major52，并写 `protocol-reuse.json`；失败活动输出从不复用。默认仍从源码编译协议。

构建成功仅证明完整离线编译和织入。当前客户端缺失的 17 个服务端字段、21 个旧英雄效果别名、旧 YQZZ 类删除及未知跨服/存档边界仍需逐项保留。DirectGiftItem.extTimes、TLWGuildRank.serverTopRank 需要真实 producer，不能用空 required 字段绕过。完整最终候选还需另行运行协议/链接检查和受影响业务合同；本工具不声称正式游戏验收。
