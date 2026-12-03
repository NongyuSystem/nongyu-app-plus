# D:\IT 迁移到 H:\IT 并保留物理映射链接 — 实施方案

> 生成于 2026-12-02。脚本：[migrate-IT.ps1](./migrate-IT.ps1)

## 一、为什么要做

D 盘剩余空间仅 **1.8 GB**，已影响正常使用（Git 提交、Gradle 构建、Docker 拉镜像都会失败）。
`D:\IT` 占 **97.36 GB**，是 D 盘最大的目录。

## 二、盘点结果（实测）

| 项 | 数值 |
| --- | --- |
| 总大小 | 97.36 GB |
| 文件数 | 1,017,380 |
| 子目录占比 | zip-application 47.78G、program 45.29G、maven_repo 3.41G、class 0.88G |
| Git 仓库数 | 36 个（`D:\IT` 本身不是仓库） |
| 符号链接 | 2,364 个，几乎全在 `node_modules/.pnpm`（pnpm 依赖链接） |
| 源盘 | D: NTFS 固定盘，剩余 1.8 GB |
| 目标盘 | H: NTFS 固定盘，可用 156.1 GB |

## 三、方案选择

**选定：目录符号链接（`New-Item -ItemType SymbolicLink`）**

| 方案 | 是否选用 | 原因 |
| --- | --- | --- |
| 目录符号链接 | ✅ | 对程序完全透明；`D:\IT` 路径字符串不变，编辑器、Gradle、Git、IDE 配置全部无需改动 |
| 目录联接 Junction | 备选 | 同样是透明的，但 Junction 只能指向本地卷且不支持相对目标；符号链接更通用 |
| 直接改盘符 / 挂载点 | ❌ | 影响全局，风险大，且无法"原地留链接" |
| 分区扩容 / 挪到别的盘重建工程 | ❌ | 97G 重建成本过高，且丢失本地未提交内容 |

选择符号链接还有一个隐性好处：**以后可以把 `D:\IT` 这个链接删掉换成真实目录，或再挪一次，都不影响任何工程配置。**

## 四、必须注意的四个坑

### 1. pnpm 的 2,364 个符号链接必须原样保留
`node_modules/.pnpm` 依赖硬链接/符号链接结构。**用资源管理器剪切粘贴、或 `robocopy` 不加 `/SL`，会把链接展开成实体文件**，导致：
- 体积从 97G 膨胀到数倍；
- pnpm 依赖树损坏，`pnpm install` 会全部重装。

脚本使用 `robocopy /E /SL /COPY:DAT /DCOPY:DAT`，`/SL` 保证链接按链接复制。校验阶段会**比对源与目标的链接数量**，不一致直接中止。

### 2. 符号链接需要管理员权限
Windows 默认要求 `SeCreateSymbolicLinkPrivilege`（管理员或开启开发者模式）。脚本会先检测，非管理员直接拒绝。

### 3. 文件被占用会导致改名失败
复制阶段不碰源目录，所以占用不影响复制；但**最后一步 `Rename-Item D:\IT D:\IT.old` 要求目录内没有任何被打开的文件**。必须提前关闭：
- 所有 VS Code / Cursor 窗口（尤其工作目录在 `D:\IT` 下的）
- 蓝叠模拟器（`HD-Player`）
- Docker Desktop
- 所有终端、Gradle 守护进程、`javaw`

脚本只会**打印**这些进程，不会替你杀——避免误伤你正在做的事。

### 4. 不要在"当前目录位于 D:\IT 内"的终端里运行
改名瞬间，该终端的工作目录会失效，后续命令全部报错。请：
- 在 **`C:\` 或 `H:\` 打开管理员 PowerShell**；
- 或用脚本中心的应对方式：从 `C:\` 启动，脚本本身不依赖工作目录。

## 五、执行步骤

```powershell
# 1. 关闭所有编辑器 / 模拟器 / Docker / 终端（重要）

# 2. 以管理员身份打开 PowerShell，切到 C:\
cd C:\

# 3. 预检（只读，不改动任何东西）
powershell -NoProfile -ExecutionPolicy Bypass -File "D:\IT\program\web-program\nongyu-system\apps\nongyu-app-plus\docs\运维\migrate-IT.ps1" -Mode Check

# 4. 正式迁移（预计 30-90 分钟，取决于 D→H 的实际带宽）
powershell -NoProfile -ExecutionPolicy Bypass -File "D:\IT\program\web-program\nongyu-system\apps\nongyu-app-plus\docs\运维\migrate-IT.ps1" -Mode Run

# 5. 验证没问题后，删除旧备份（这一步才会真正释放 D 盘空间）
Remove-Item -LiteralPath 'D:\IT.old' -Recurse -Force

# 若中途发现异常，一键还原
powershell -NoProfile -ExecutionPolicy Bypass -File "...migrate-IT.ps1" -Mode Rollback
```

> 第 3、4、5 步的脚本路径注意：**迁移完成后，`D:\IT` 变成链接，脚本仍可通过原路径访问**，因为链接对路径透明。

## 六、脚本保证的安全性质

1. **源目录不被删除**：复制阶段只读源；切换阶段源只改名不删除；删除备份是单独的手动步骤。
2. **校验失败即中止**：文件数不一致、链接数不一致、抽样哈希不一致，任一命中都会停在切换之前，源目录完好。
3. **改名失败自动停**：报错并提示"源目录未受影响"。
4. **建链接失败自动回滚**：把 `D:\IT.old` 改名回 `D:\IT`。
5. **日志留痕**：`C:\IT-migrate-logs\migrate-<时间戳>.log`。

## 七、风险与回退

| 风险 | 影响 | 应对 |
| --- | --- | --- |
| H 盘也是机械盘，读写慢 | Gradle / pnpm 构建变慢 | 先测一次完整构建；若感觉慢，可只把 `node_modules` 与 `.gradle` 缓存留在本地 |
| 某程序不认符号链接 | 极少数老旧工具可能异常 | 出现后单独把该子目录改回实体目录 |
| 备份未删导致 D 盘仍紧张 | D 盘空间没释放 | 验证通过后务必执行第 5 步 |
| 中途断电 | 目标不完整 | 源目录完好，重跑 `-Mode Run` 即可（robocopy 会跳过已复制部分） |

## 八、迁移后的收尾清单

- [ ] 打开 VS Code 确认工程能正常索引
- [ ] 跑一次 `./gradlew :app:assembleDebug` 确认构建正常
- [ ] 进入 `nongyu-system` 跑一次 `git status`，确认 36 个仓库都正常
- [ ] 确认 `node_modules/.pnpm` 下依赖链接可用（随便 `node -e "require('react')"` 试一个）
- [ ] 删除 `D:\IT.old`
- [ ] 确认 D 盘可用空间已回到 ~99 GB
