# 野火性能更新 · 2026-12-17

| 日期 | 变更与验证 | 回查线索 |
| --- | --- | --- |
| 2026-12-17 | 优化支撑查询和坍塌起点处理。Jade 只在客户端复用提示结果，服务端独立判定。 | SupportScan、CollapseStarts、CollapseTicker |
| 2026-12-17 | 静止掉落物复用碰撞查询，环境变化时重新检查。钢棒落地音效移入核心，摔碎脚本只在加载时扫描已有实体，随后按生成事件登记候选。 | DropRest、DropCollisionIndex、ItemEntityMixin、drop_shatter.js |
| 2026-12-17 | 优化树叶、草方块随机更新与自然刷怪的区块读取，并将保护效果的目标检查移入核心。源码保留默认关闭的 16 组对照统计，未改刷怪上限或尝试次数。 | TFCLeavesBlockMixin、GrassTickMixin、SpawnReadMixin、ProtectiveTargetGuard、EcologyProbe |
| 2026-12-17 | 回归测试通过。静止样例 200 刻完整检查 10 次，碰撞索引完成 10,000 次变更，坐标检查 33,282 次，对照组每组 120 刻。以上为离线测试，不代表实机 TPS 或刷怪数量。整合包沿用不含 EcologyProbe 的实装包，与源码构建有差异。 | src/test/java/first/wildfires/compat/minecraft，实装 wildfires-1.4.21.jar SHA-256 前缀 5C17EFFFEDE4 |

## 对照统计

仅包含 EcologyProbe 的构建支持此功能。在启动前创建 `config/wildfires-eco-probe.enabled`，主世界有玩家时预热 1,200 刻，随后采集 1,920 刻。每个 JVM 只运行一轮。检索日志中的 `[WF-ECO]`，下次启动前移除开关。不同组的自然生成发生在不同游戏刻，不能用单轮数量差异断定机制改变。
