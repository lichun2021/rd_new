# 泰伯利亚跨服无法进入问题修复总结

## 一句话结论

泰伯利亚跨服无法进入的主要原因不是安卓、iOS或泰伯利亚业务代码，而是跨服代理服务器 `192.168.10.20` 的 Linux 防火墙没有允许全部游戏服访问 `8280/tcp`。

之前只放行了游戏服3的内网 IP `192.168.10.218`，所以在游戏服3上测试成功，但实际发生故障的10009服位于游戏服2，内网 IP 是 `192.168.10.68`，仍然无法连接跨服代理。

最终处理方式是允许游戏内网 `192.168.10.0/24` 访问跨服代理的 `8280/tcp`。

## 影响范围

当前涉及的服务器如下：

| 角色 | 内网 IP | 说明 |
| --- | --- | --- |
| 游戏服1 | `192.168.10.67` | 需要访问 CrossProxy |
| 游戏服2 | `192.168.10.68` | 10009服，8月30日故障日志来源 |
| 游戏服3 | `192.168.10.218` | 最初执行连通性测试的服务器 |
| 跨服代理中央服 | `192.168.10.20` | Linux，CrossProxy 监听 `8280` |

所有需要参加跨服活动的游戏服都必须能够连接 `192.168.10.20:8280`。只放行其中一台，会造成部分区服正常、部分区服无法进入跨服。

## 外行解释

可以把 CrossProxy 理解成跨服活动的中转站：

```text
玩家所在游戏服
    -> CrossProxy 中转站 192.168.10.20:8280
    -> 泰伯利亚目标战场服
```

当时中转站程序本身已经启动，也确实监听了 `8280`，但 Linux 防火墙没有让所有游戏服通过。游戏服能 Ping 到中央服，只代表能找到这台机器，不代表能够进入它的 `8280` 服务端口。

内网 IP 也不会自动获得防火墙信任。`192.168.10.x` 只是私有地址，流量仍然要经过 Linux 防火墙规则。

## 排查过程与证据

### 1. 游戏服日志持续显示代理不可用

8月30日10009服的 `Server.log` 中：

- `state: HEALTHY`：0次；
- `state: RECOVERING`：8615次；
- `csproxy heartbeat validated`：0次；
- `keepaliveAge` 始终为 `-1ms`；
- 收到的代理协议数量始终为0；
- CrossProxy 恢复连接尝试达到1436次；
- 22:21出现 `csproxy send blocked, state: RECOVERING`。

这说明游戏服一整天都没有与 CrossProxy 建立有效会话，不是偶发超时。

### 2. 找到了真正发生故障的游戏服 IP

`Monitor.log` 和 `Tlog.log` 明确记录：

```text
serverId: 10009
address: 192.168.10.68
```

因此，10009服运行在游戏服2 `192.168.10.68`，不是最初用于测试的游戏服3 `192.168.10.218`。

### 3. 最初测试只证明游戏服3已放通

最初得到的成功结果是：

```text
SourceAddress    : 192.168.10.218
TcpTestSucceeded : True
```

它只能证明游戏服3可以访问代理，不能证明游戏服1和游戏服2也可以访问。

### 4. 放行后游戏服2的 TCP 已验证成功

游戏服2重新测试得到：

```text
ComputerName     : 192.168.10.20
RemotePort       : 8280
SourceAddress    : 192.168.10.68
TcpTestSucceeded : True
```

这证明 `192.168.10.68 -> 192.168.10.20:8280` 的网络阻断已经解除。

### 5. 进入协议仍需要业务验收

泰伯利亚真正的进入协议是 `33201`，正常进入时服务端会出现：

```text
tiberium_war_enter_instance_req
try to enter tiberium war
tiberium condtion check
```

8月30日10009服日志中，玩家多次打开泰伯利亚页面，但没有产生 `33201` 进入请求。因此防火墙故障是确定存在且足以阻断跨服的问题；网络修复后仍必须用真实账号再进入一次，确认页面状态、匹配数据和进入协议也正常。

## 最终修复

在 CrossProxy 中央服 `192.168.10.20` 上执行了游戏内网网段放行：

```bash
sudo firewall-cmd --permanent --zone=public \
  --add-rich-rule='rule family="ipv4" source address="192.168.10.0/24" port port="8280" protocol="tcp" accept'

sudo firewall-cmd --reload
```

该规则的含义是：只允许 `192.168.10.0/24` 内网中的机器访问 `8280/tcp`，不会因此开放中央服的其他端口，也不会向公网开放 `8280`。

以前添加的单机 `/32` 规则与 `/24` 规则重复，但不会影响使用，可以暂时保留。

## 验收方法

### 第一步：验证三台游戏服的 TCP

分别在三台 Windows 游戏服执行：

```powershell
Test-NetConnection 192.168.10.20 -Port 8280
```

三台机器都必须显示：

```text
TcpTestSucceeded : True
```

同时检查 `SourceAddress`，应分别为 `192.168.10.67`、`192.168.10.68` 和 `192.168.10.218`。

### 第二步：验证 CrossProxy 心跳

防火墙放行后无需重启游戏服。CrossProxy 的重试间隔约为60秒，等待约70秒后检查当前日志，必须出现：

```text
state: HEALTHY
csproxy heartbeat validated
keepaliveAge: 正数
```

不能继续只有：

```text
state: RECOVERING
keepaliveAge: -1ms
```

也可以使用项目中的 `Check-CrossProxyRuntime.ps1` 进行检查。预期结果为：

```text
CrossProxy runtime status: Healthy
CrossProxy status: Healthy
heartbeatValidated > 0
```

### 第三步：验证真实泰伯利亚进入流程

在活动开放时间使用真实参战账号点击进入，确认：

1. `Tlog.log` 出现协议 `33201`；
2. `Server.log` 出现 `try to enter tiberium war`；
3. 不再出现 `tiberium prepare enter timeout`；
4. 不再出现 `csproxy send blocked, state: RECOVERING`；
5. 安卓和iOS账号都能进入目标战场。

只有 TCP、CrossProxy 心跳和真实进服三项全部通过，才能判定问题完整修复。

## 代码与日志增强的作用

本次直接修复是服务器防火墙配置，不是修改泰伯利亚业务逻辑。

`rd_new` 中增加或使用的 CrossProxy 状态日志和检查脚本，主要用于快速识别以下情况：

- 当前代理是 `HEALTHY` 还是 `RECOVERING`；
- 实际使用的代理地址；
- 是否收到有效心跳；
- 业务消息是否因代理不可用而被拦截；
- 泰伯利亚进入是否发生超时。

日志增强能够更快暴露问题，但不能代替防火墙放行。健康检查脚本位于：

```text
script/crossproxy/Check-CrossProxyLog.ps1
script/crossproxy/Check-CrossProxyRuntime.ps1
```

## 当前状态

截至本文整理时：

| 验收项 | 状态 |
| --- | --- |
| 中央服按 `192.168.10.0/24` 放行 `8280/tcp` | 已执行 |
| 游戏服2 `192.168.10.68` TCP 测试 | 已通过 |
| 游戏服1 `192.168.10.67` TCP 测试 | 待确认 |
| 游戏服3 `192.168.10.218` TCP 测试 | 历史上已通过，建议按最终规则复测 |
| 三台游戏服 CrossProxy 进入 `HEALTHY` | 待确认 |
| 安卓和iOS真实进入泰伯利亚 | 待活动开放后验收 |

因此，目前可以确认网络防火墙的错误配置已经被修正；在取得三台服务器的健康心跳和真实进服结果前，不应把状态写成“全部验收完成”。

## 防止再次发生

1. 新增或迁移游戏服时，将 CrossProxy `8280/tcp` 连通性加入部署检查。
2. 跨服活动开始前，从每台游戏服执行一次 `Test-NetConnection`。
3. 对 `RECOVERING` 持续超过两分钟、心跳为0或 `keepaliveAge=-1ms` 配置告警。
4. 不要只在一台游戏服验证后就代表全部区服通过。
5. 不要将 `8280` 对公网开放；只允许受控内网网段或明确的游戏服 IP。

