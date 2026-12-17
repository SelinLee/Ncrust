# Android Stable 验收基线

日期：2026-12-17。状态：**Develop；不是 Stable 候选声明。** 本文只列出本轮已取得的证据和下一步可执行闸门，不把源码审阅、编译通过或上游部署冒充真机验收。

## 已完成

### Android Issue 与动态问题

- **#36 已关闭**：原报告者在三星 S22 / Android 16 上使用已发布 1.5.0 实测，后台媒体键下一曲约 193 ms 推进，后台自然结束两次均自动续播（约 377 ms / 337 ms）。完整证据见 Issue #36 的复测评论；未把未验证的双 MediaSession 观察混作关闭依据。
- **#34 保持开放**：附件中应用 underrun、AudioSink error、AudioTrack error 都为 0；附件摘要还给出 5049 帧、4.2% janky、99th 26 ms，以及原生 `AudioFlinger: write blocked for 656 msecs`、倒序时间戳纠正。未证明 Wi-Fi/缓冲是根因，需同耳机/歌曲/熄屏条件的 1.5.x 对照和 AAC/SBC 对照。
- **#45 保持开放**：cookie 轮换与换账号分离。除既有凭据保留外，本轮补足歌单读取、收藏写入的 sessionEpoch 与 revision 时序；不把跨设备长期轮换是否仍有问题宣称解决，仍需覆盖原掉线周期的真实使用。
- **#38 保持开放**：睡眠定时器已随 1.5.0 发布；手机横屏是另一个需要用户确认的产品决策，未擅自改变手机锁竖政策。
- **#44 保持开放**：当前 I/O 与取链记忆不是离线播放缓存。离线能力须验证同一歌曲/实际档位的完整断网重播、容量/LRU、清理与生命周期。
- **#4 保持开放**：Media3 offload 与 USB 设备日志不等于独占/bit-perfect。需设备×DAC×版本的 direct/exclusive 与重采样证据。
- **#48 保持开放**：已下载 7.08 秒用户录屏，并询问具体异常秒数、控件和期望。独立源码问题可修复，但不冒称已确认视频根因。TokenCake 的文本和图像请求均返回上游无渠道，不能用模型未读视频的结果代替视觉复现。

### 已落地的实现

- `cac6f06`：歌词/队列沿同一接缝滑动，父层裁切，按实际面板宽度计算位移，修掉中间帧的大面积空白。
- `c1a1720` / `a010e83`：拖拽由单个 CONFLATED 消费者接收最新位置；正常退出显式 snap 到最后一指位置后按原阈值落定，异常取消清理。宽屏分栏动画读取迁到局部 layout phase，保留 44:56 比例、280 ms 缓动及封面锚点。
- `48230f7`：明确非硬件 ARGB_8888 封面位图，去掉每张通知封面的无条件 **4 MiB** 像素复制；保持 1024 px 与切歌代数校验。
- `3cd5816`：底栏离场距离按实际 56dp 内容与系统栏计算。
- `6271eb8`：Macrobenchmark 从真实 `mini_player` 位置与可用状态驱动拖拽；空队列明确失败，而非测一个点到底部导航或歌词区的假手势。
- `c021a8f`：打开歌单菜单时冻结已读快照，未知收藏状态显示禁用占位，字体和动作行不再互相挤出。
- `8fabc9c`：记录 Intent 与本地缓存在同一 pendingLock 事务，网络请求在锁外；云端提交做 epoch + revision 双重检查。retry 不给旧账号 intent 重新盖章，Cookie 轮换用当前凭据，持久化方向不被旧结果覆盖。

### Kanesumi-sec-a

`3d255b2`（`fix(controls)`）：底部面板接管系统返回并复用原收起动画；动作区按剩余高度给内容，超高时独立滚动；为渲染回归提供滚动容器语义定位。`apiCheck` 与控件 Debug 构建已通过。Ncrust 继续通过 composite build 使用该 checkout；其原有 `third_party/` 未纳入。

### 当前自动验证

- JDK 21、Gradle 9.3.1、AGP 8%。compile/target SDK 36、Compose BOM 2024.12.01。
- **43 个 JVM 测试套件，308 项测试，0 failures / 0 errors / 0 skipped。**
- Debug、Compose AndroidTest APK、Macrobenchmark APK 均已构建；Kanesumi API 检查通过。
- 新测试覆盖拖拽最后位置、分栏中间/终态、歌单菜单字体/滚动/返回，以及 Cookie 轮换、进程恢复、切号拒绝、当前账号快照隔离、旧 revision 拒绝。
- **308 项仅指 JVM 测试。Compose 测试 APK 的构建通过不等于其中的设备测试已执行。**

### 签名开发包

- `app/build/outputs/apk/release/app-release.apk`。
- R8 生成产物由 `apksigner verify --print-certs` 验证；签名主体是 **CN=Ncrust Local Dev, O=Ncrust, C=CN**，不是新发布的生产资产。
- **不要直接覆盖已安装线上 1.5.0**：已对比公开资产，其签名主体为 CN=Takahashi Rinta，与本开发包不同。开发包应只用于干净测试设备；后续如连接用户手机，须保留原应用及账户数据，采用隔离 applicationId 的方式验证，不能为了测试而卸载线上应用、清除登录态或已有歌单。
- APK SHA-256：`7FF7F77F01FC062B7826B50F699D9187D3A475FE1748C419CD5AC7F62187AB4F`。
- 包内容为签名时已提交的源码；已核验 DEX 中包含 `mini_player`、`action_menu_scroll`、`sessionEpoch`，不是较早构建留下的旧包。
- 本包未推送到 GitHub Releases，也未改变公开 1.5.0 资产。真实发布仍需人工 smoke test、版本/班次决策和正式签名流程。

## 外部阻塞，不能标作完成

### 模拟器与动态性能

已安装官方 Android cmdline-tools、API 36 x86_64 镜像、JDK 和平台工具，建立 `ncrust-api36` 配置，并让 Gradle 实际完成构建。

本机 `HypervisorPresent=False`，普通用户权限无法直接启用 Hyper-V/安装驱动。两个官方模拟器构建的强制 TCG 路径都无法正常引导 x86_64；一个出现原生访问冲突，另一个无进展。ARM64 尝试则被引擎明确拒绝：x86_64 宿主要求架构匹配。没有可操作的已启动 AVD，故本轮**没有**执行 connectedAndroidTest 或真实 Macrobenchmark。

BVH/CPU 指令与渲染方面的结构优化有源码和几何测试依据，但不能宣称代表 Redmi/Sony 帧率改善。真机或正常加速模拟器上的 Startup/Scroll/Expand、Perfetto 和中间帧录屏仍是闸门；不以软件模拟器的绝对帧率代替实体手机，更不以它证明蓝牙音频链路。

### Saiku 与 TokenCake

- 已从本地受信源码构建并部署 `saiku 1.1.0` 到用户 PATH；固定 `DSH 0.2.1-alpha.2` 运行时可用。会话上传与个性化关闭。
- 已获得授权复用 DSH 的 TokenCake 凭据；只提取指定引用，未把密钥写进项目或聊天，未泄露到命令输出。
- 工人限定为 `tokencake/deepseek/deepseek-v4.1-flash`，与同供应商的 1017 alias。前者不接受本轮传入的 medium/high effort，改用不显式指定 effort 后到达模型请求。`/v1/models` 对当前 alias 返回 200。
- 两次模型请求与一次同源图像请求均是 **503 `upstream_unavailable`（暂无可用渠道）**，没有编造工人的完成结果。没有把 Kimi 或其他供应商后备用于这些工人。
- DSH 只读审查和复核由多个独立代理并发完成，集成前由主代理审查完整 diff 与实测；没有把子代理“已完成”当成验收本身。

## 本地音乐和 LX 的明确方案

完整性规则先在 [`spec/local-playback.md`](../spec/local-playback.md)：保留 NetEase 数字 ID 作为该来源主键，使用 `TrackKey(source, opaqueId)` 做全局身份；本地用持久 UUID + SAF content URI + 受控 catalog，VM、无 UI Service 和 Android Auto 共用一个 resolver。不得用负 Long/hash ID、UI-only 本地播放、NetEase 歌词/听歌上报或碰撞数字 ID 补缀。

pdone/lx-music-source 在本轮核查时 GitHub `license` 为 `null`，仓库没有总 LICENSE。它是可变的、多组混淆 JS 集合；不能由公开仓库推断脚本再分发权或音乐/API 使用授权。Stable 不捆绑脚本、预置源、账号、静默更新器或在线 JS 执行。

更优雅的独立方向是用户自供源的受限适配协议：默认 OFF、明示目的与数据流、逐源授权 host、固定 hash、宿主网络代理、timeout/响应大小/redirect 限制、独立 applicationId/签名/版本与隐私说明，不与网易 cookie、歌单、播放历史或 URI grant 共享。若后续执行脚本，应使用无 Android bridge 的隔离引擎，禁止 dex/APK 动态加载、WebView JS bridge、shell 和任意本地读取。

本轮交付的是这个方案和边界，不宣称本地文件或 LX 已接线进当前发行功能。

## 进入 Stable 前的可执行闸门

1. 在管理员允许的环境中启用合适的虚拟化能力，或用受控的 Android 设备/农场，真实启动 API 36+ 测试机。
2. 执行 connectedAndroidTest：大字体头部、长动作区、返回优先关菜单；同时回放拖动/横滑的中间帧与异常取消。
3. 在真实配置、正常缓存预热和使用状态下跑 Startup/Scroll/Expand 的 A/B Macrobenchmark；保留 Perfetto 与 CPU/内存记录，而非只看平均值。
4. 在同一耳机/编码器上复测 #34；覆盖 #38 的短定时与离页计时，以及 #45 的一次原掉线周期与跨设备轮换。
5. 真实账号验证 like/playlist 写入、夜间 pending、Cookie 轮换、切号拒写和进程恢复；如有需要由账号主人单独授权，不在测试代理上不经确认做写入。
6. 人工确认 #48 的具体秒数/控件，不能只按静态截图或另一处独立问题关闭它。
7. 再按 TrackKey + SAF + resolver 分阶段实现本地音乐与 #44；LX 另走独立发行的信任、许可和隐私评审。

当前**未推送 Git 远端，也未发布新版本或改变公开 1.5.0 资产**。Ncrust 工作区中用户原有的 Windows 修改与 Kanesumi 的 `third_party/` 均保持不动。
