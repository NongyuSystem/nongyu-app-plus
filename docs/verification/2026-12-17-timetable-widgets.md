# 2026-12-17 桌面课表组件

## 规划
先修复选课、跳转和缓存刷新，保留现有布局与周期刷新设置。

## 实现
按开课分钟排除已开始课程，向后查找到学期末。三个组件使用课表深链并区分未同步与无课。缓存保存及清除后通知已添加的课表组件。

## 运行验证
使用仓库外 local-debug.gradle 将缺少 google-services.json 处理为警告。assembleUserDebug 成功。testUserDebugUnitTest 筛选 timetable 包及 DeepLinkParserTest，236 项通过，无跳过。Android 36 模拟器安装成功，系统列出三种 Provider，显式发送课表链接后 MainActivity 在前台。未从界面树确认最终课表页面。

## 真机验证
尚未验证蓝叠或真机的桌面点击、实际课表同步后刷新、上下课跨时刻刷新。未测试 Firebase 推送。

## 原仓库 e9e0fbf 上的自动同步
规划为登录后自动补齐缺失课表，已有缓存遵守原仓库本地优先策略。实现复用登录目的地和 CourseRepository.load，三种桌面组件共用一个联网任务。课表按会话摘要区分，旧缓存未带归属，升级后首次使用或会话改变时需重新联网。未修改登录模块。
本地使用同一 Firebase 警告配置，assembleUserDebug 成功。课表、登录和深链筛选测试 429 项通过，无跳过。Nongyu36 实机模拟器覆盖安装成功，未登录桌面显示请先登录。未验证登录后联网、切换账号、真实教务和 WebVPN、蓝叠及物理手机。

## 完整课表组件网格
按星期与节次绘制圆角课块，同名同教室相邻课合并。调试构建与课表单测通过。Nongyu36 已添加 4×4 组件，未登录桌面检查空表。独立测试 APK 调用绘制函数验证模拟课程与四字换行，测试 APK 已卸载。未验证实际账号、蓝叠、物理手机。

## 同步主线 951df8b
已保留夜间模式及组件登录刷新。完整课表使用主线 CoursePalette、预设和自定义色，组件依据持久化的开学日、周末设置及删除记录刷新。
使用外置 Firebase 警告配置构建 userDebug 成功。课表、登录及深链测试 432 项通过，无跳过。Nongyu36 安装成功，独立测试 APK 使用模拟数据核对配色和课块，已卸载。模拟器连接中断，未验证登录后实际同步、换色联动、蓝叠及物理设备。

## 全新克隆后交付验证
基于 origin/master 951df8b5，组件代码 df6f5c4a。使用仓库外的 Firebase 缺失警告配置，未包含 google-services.json。两次因本机内存不足中断，释放模拟器资源后以单 worker 重跑全部 userDebug 单测，1349 通过、0 失败、1 跳过（SchoolRealBackendTest 无可用真实后端）。assembleUserDebug 及 APK 签名校验通过。
Android 36 模拟器覆盖安装、冷启动、三个 Provider 注册及未登录完整课表桌面网格已验证。未验证物理设备、蓝叠、实际登录后同步、推送及正式发版。

## 完整课表卡片排版（基于 97769d20）

- 目标与实现：在原 4×4 尺寸内增加课程区高度，月份和节次改用圆角卡片，按列宽缩放和折行教室文字。极长内容仍会省略，重叠课程保留门数说明。
- 运行验证：Gradle :app:testUserDebugUnitTest :app:assembleUserDebug 成功，1431 通过、0 失败、1 跳过（SchoolRealBackendTest）。Android 36 模拟器安装 Debug 包，通过仓库外的测试工具调用 WeekWidgetGrid.draw，使用示例数据导出五天和七天网格，检查四字课程、单节课程和长教室名称。
- 真机待验：登录后的实际课表、不同启动器的缩放比例及长地址显示。示例数据不进入发布包。

## 2026-12-30 主应用三个桌面组件联调

- 计划与实现：以 f6df40d2 为基线，沿用 CourseCache、LocalCourseReader 和原有同步入口。今日合并连排，下一节读取课程时间和地点，周视图按实例切周并根据桌面尺寸重绘。默认 4×4，固定显示七天。学期外今日和下一节不重复显示最后一周。
- 构建与单测：使用本地缺少 Google Services 配置时警告的 init 脚本，执行 gradlew.bat --offline --max-workers=2 -I D:/Android/local-debug.gradle :app:assembleUserDebug :app:testUserDebugUnitTest --tests "*Timetable*"。51 项通过，0 失败，0 跳过。apksigner verify 通过。
- 模拟器：Android 36 上覆盖安装 com.nongyu.appplus，打开主课表，核对账户本地缓存和周表均显示 3 门课。验证第 16 周切到第 15 周、返回本周、4×4 拉大到 4×5 并缩回。临时 Debug 回放 12 月 23 日 07:00 验证连排合并、教师、教室和下节课时间，未更改设备时钟或缓存。已还原源码并重新编译安装，系统日期为 12 月 30 日，显示学期结束。
- 未验证：缓存来源是否为本次真实教务登录、新学期网络拉取、全部课量组合、其他启动器及物理设备、Release 签名和推送。

### 下一节课字号与换行
保持 2×1，课名改用加粗、最多两行。模拟器临时回放上课日，确认面向对象与程序设计(Java)分行，时间和教室完整。已恢复系统日期并重新安装，assembleUserDebug 和 51 项课表单测通过，未验证物理设备。

短课名调整：WidgetCards.kt 对六字以内课程名加宽字距，与教室分别居中。大学英语在独立预览组件上核对，主应用 Debug 重装成功，51 项课表测试通过。主应用当前学期已结束，未实测账户内短课名和真机。

下一节课最终调整：短课名和教室改为左对齐，左侧留出卡宽的 13%，保留字距。独立预览已检查，主应用 Debug 安装成功，51 项课表测试通过。真实短课名及真机待验。

## 0.0.99test（107）发版前验证

- 基于 9cdc7f6e，桌面七天课表增加第 17 周，避免考试周重复显示第 16 周课程。只读课程缓存，不接入考试安排。
- 本机用外部 Gradle 初始化脚本复用本机 Maven 缓存，Google Services 缺失按警告处理。首次离线解析 Compose Mapping 和 Lint 失败，补齐本地仓库后重新执行 :app:lintVitalAnalyzeUserRelease :app:testUserDebugUnitTest :app:assembleUserDebug :app:assembleUserRelease 成功。全量测试 1450 项通过，无跳过。
- 模拟器覆盖安装 107 版 Debug 和本地 Release，签名校验通过，课表深链启动正常。周组件可切到第 16 周并返回第 17 周。Release 使用本地调试签名，切换后提示登录，未核验登录后同步、推送通知、物理设备和正式签名包。

## 0.0.100test（108）桌面选择器课表预览

- 复现与目标：1257e79f 的三种课表只提供 initialLayout。Android 36 模拟器的系统选择器中，三者都只显示农屿图标。
- 实现：在原有三个 widget_*_info.xml 同时声明 previewImage 和 previewLayout，后者由单个 ImageView 等比适配相同的 PNG。示意图使用虚构课程，参照 WidgetCards 和 WeekWidgetGrid 的排版，统一薄荷绿背景、小芽和课程色板。未修改已添加组件的数据、尺寸、点击行为及同步逻辑。
- 构建和测试：使用本地 Gradle 初始化脚本加载本机依赖缓存、将缺少 Google Services 配置处理为警告。执行 gradlew.bat --offline --max-workers=2 -I D:/Android/release99-mirror.gradle :app:testUserDebugUnitTest --rerun :app:assembleUserDebug :app:assembleUserRelease 成功。1450 项通过，0 失败，SchoolRealBackendTest 因本地 3000 端口未运行对应服务跳过 1 项。新增 WidgetPickerPreviewTest 检查三种预览引用、图片解码和重复图片。
- 模拟器：两种 APK 均通过 apksigner verify 并在 Android 36 覆盖安装。长按桌面空白处进入 Widgets，展开农屿，确认下一节课、今日课表、完整课表均有对应示例。aapt2 复核压缩后的 Release 中三组 previewImage、previewLayout 和布局 src 引用一致。
- 未验证：本地 Release 使用本机调试签名。用户截图所用的厂商桌面、物理设备和其他系统版本尚未实测。
