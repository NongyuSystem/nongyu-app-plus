# 实测：课程学习平台（EOL）请求配方与爬取方案

> 目标站点：四川农业大学**课程学习平台**（`eol.sicau.edu.cn`）。
> 即 WebVPN 地址
> `https://webvpn.sicau.edu.cn/https/77726476706e69737468656265737421f5f84dd234396b516b468ca88d1b203b/Students`
> 中的 `/Students`（我的主页）。
>
> 实测时间：2026-12-09｜账号 202502204｜**所有请求配方均来自真实抓包，非推测**。
>
> 面向：`nongyu-app-plus`（Kotlin / Retrofit）。业务逻辑与教务（jiaowu）**同构**，见 §6。

---

## 0. 结论速览

| 问题 | 答案 |
| --- | --- |
| 有 JSON API 吗？ | **没有**。纯 HTML（ASP.NET MVC），必须解析 DOM/正则 |
| 会话在客户端 cookie 里吗？ | **不在**。绑在 WebVPN 网关票的网关侧状态上 |
| 校外能直连吗？ | **不能**。直连返回 200 但正文是「外网限制访问」拦截页 |
| 客户端要做什么？ | 交网关票 → 请求编码地址 → 解析 HTML → 回传 JSON |
| 与教务业务逻辑 | **同构**（网关票过网关 + 网关侧会话 + cache_miss 配方） |

---

## 1. 站点身份（先别搞错对象）

| 项 | 值 |
| --- | --- |
| 内部主机 | `eol.sicau.edu.cn` |
| 公网 IP | `113.54.15.40` |
| **WebVPN 主机密文段** | `f5f84dd234396b516b468ca88d1b203b` |
| 为何 `/Students` 是明文 | WebVPN 只编码**主机**，path 保持明文 |
| 平台栈 | ASP.NET MVC（`.cshtml` / `Error?c=404` / 头像走 `photo_zxs`） |
| **CAS appid** | `e8e0c375-ccb3-420f-ba3f-c6ffb4b912f3` |
| **CAS service** | `https://eol.sicau.edu.cn/LoginCAS` |

> ⚠️ **不是教务、不是学工。**
> 教务 appid = `b54a2f27-…`；学工走 `H-Zove-*` 网关。
> **appid 以站点为维度发放，不能跨站套用。**

直连实测：

- `GET https://eol.sicau.edu.cn/` → **200**，但正文是「外网限制访问／请通过校园网访问」。
- `GET https://eol.sicau.edu.cn/Students/Default.cshtml` → `/Error?c=404`。
- **结论：校外必须走 WebVPN。**（教务外网直连可达，eol 不可 —— 这点两者不同。）

---

## 2. 会话模型（决定架构，务必先读）

### 2.1 实测证据：零 cookie 也能拿到完整个人数据

登录态下在页面里发起：

```js
// credentials:'omit' → 不带任何 cookie
await fetch('/https/<密文段>/Students/Default.cshtml', { credentials: 'omit' })
```

返回：

```
status     200
len        16148
title      我的主页 - 四川农业大学课程学习平台
userNav    姚一飞(202502204) ，登录IP:10.255.229.243 退出
rows       4
mytable    true
```

**零 cookie 仍返回完整个人数据。**

即：EOL 登录态 = **WebVPN 网关服务端按 `wengine_vpn_ticket` 记录的会话状态**，
客户端无需持有任何 `SicauEOLStudent` / `ASPSESSIONID`。

### 2.2 cookie 是副本，不是凭证

浏览器里能见到一条：

```
SicauEOLStudent=islogon=LvTvITk0zXA=&myname=%e5%a7%9a%e4%b8%80%e9%a3%9e&sno=5zY6ZZ49sj2VNOOEYz2Oog==
```

- `islogon` / `sno` 是密文，**不可伪造**；
- 但它**不是必要条件**（2.1 已证）；
- **不要**把它当登录凭据缓存或传输（教务 `ASPSESSIONID` 同理）。

### 2.3 两种 302 必须区分

| Location | 含义 | 客户端动作 |
| --- | --- | --- |
| `/wui/#/?appid=…` | 缺**平台 CAS 会话** | 触发一次 EOL CAS 登录（§3.3） |
| 网关 `/login` | **网关票失效** | `DELETE /school/webvpn-session`，引导重登 |

未登录打开 `/Students/Default.cshtml` 会被**直接带到统一认证页**（不像教务静默给登录壳）：

```
https://webvpn.sicau.edu.cn/https/77726476706e69737468656265737421f1e25594692361537f1dc7a99c406d36ef/wui/#/?appid=e8e0c375-ccb3-420f-ba3f-c6ffb4b912f3&service=https%3A%2F%2Feol.sicau.edu.cn%2FLoginCAS
```

---

## 3. 统一身份认证（appid / ticket 格式）

登录页 `https://auth.sicau.edu.cn/wui/` 是 Vue SPA。从 bundle 实测导出的端点：

| 端点 | 方法 | 用途 |
| --- | --- | --- |
| `/api/v1/captcha` | GET | 图形验证码（`?appid=`） |
| `/api/v1/cas/login` | GET | **已登录态免密换票** `?appid=` |
| `/api/v1/cas/login` | POST | 账密 + 验证码登录 |
| `/api/v1/sms/send` | POST | 发短信码 |
| `/api/v1/cas/getLoginQr` | POST | 微信扫码取码 |
| `/api/v1/cas/getCasLoginQrRes` | POST | 微信扫码轮询 |

### 3.1 换票响应

统一信封 `{code,msg,requestId,data}`；`data` 为密文，用
`DecryptYWTB(requestId, data)`（key = `MD5(requestId + ":sicau-cas")`，AES-128）解出：

```json
{ "st": "...", "users": [ { "id": 201690 } ], "callbackUrl": "...", "user": {...} }
```

### 3.2 ★ ticket 格式：`userId:st`（顺序是反的）

登录页 bundle 里的跳转函数：

```js
const u = new URL(service ?? data.callbackUrl);
u.searchParams.set("ticket", userId + ":" + st);  // ← userId 在前
u.searchParams.set("userId", userId);
window.location.href = u.href;
```

**`ticket = <userId>:<st>`，顺序不可对调。**

> 对照：学工 xsgz 是 `ticket=<st>:<userId>`（st 在前）。
> **两个站顺序相反，照抄必挂。**

### 3.3 登录流程（对齐后端 `cas.Exchange`）

```
1) GET https://auth.sicau.edu.cn/api/v1/cas/login?appid=e8e0c375-ccb3-420f-ba3f-c6ffb4b912f3
   Cookie: go-admin-tgt=<tgt>
   → code=200 → DecryptYWTB → { st, users[0].id, callbackUrl }

2) 经 WebVPN 编码访问：
   https://eol.sicau.edu.cn/LoginCAS?ticket=<users[0].id>:<st>&userId=<users[0].id>
   带 Cookie: wengine_vpn_ticketwebvpn_sicau_edu_cn=<网关票>
   手动跟随重定向（不要自动跟）→ 建立网关侧 EOL 会话

3) 同一张网关票请求 /Students/Default.cshtml → 200 个人数据
```

---

## 4. 请求配方（全部实测）

**公共前置**

- Cookie：`wengine_vpn_ticketwebvpn_sicau_edu_cn=<网关票>`
- URL 改写：`https://webvpn.sicau.edu.cn/https/f5f84dd234396b516b468ca88d1b203b<原path>?<原query>`
- 主机密文段固定：`f5f84dd234396b516b468ca88d1b203b`

### 4.1 我的主页（课程列表）

```
GET /https/f5f84dd2…/Students/Default.cshtml
```

实测：`200`，`len=16148`，`<title>我的主页</title>`，`<table id="mytable">`，4 行。

**结构**

```html
<table id="mytable" class="truecolor fullwidth">
  <thead><tr>
    <th>No.</th><th>课程名称</th><th>开课学院</th><th>教师</th>
    <th>联系方式</th><th>任务</th><th>实验</th>
  </tr></thead>
  <tbody>
    <tr id="row0">
      <td>1</td>
      <td>
        <a href="/Courses/Default?courseid=21219864"><img src="/Images/info.gif"></a>
        <a href="/Students/ClassTasks?classid=300529211">人工智能导论</a>
      </td>
      <td>机电学院</td>
      <td>林野</td>
      <td><span class="blue">电话：13982077749</span><br>
          <span class="red">邮箱：linlanye@sina.cn</span></td>
      <td><a href="/Students/CLassTasks?classid=300529211">
            <span class="lightred bold big">未交 1</span></a> / 1</td>
      <td></td>
    </tr>
  </tbody>
</table>
```

**解析要点**

- 行选择器：`tbody tr[id^="row"]`
- 课程名：第 **2** 个 `<a>` 的文本（第 1 个是课程图标）
- `classid`：`a[href*="lassTasks?classid="]`（**大小写混用，见坑 4**）
- `courseid`：`a[href*="courseid="]`
- 任务列：`未交 1 / 1`、`已完成 2 / 2` → 解析 `状态 + 数字`
- 顶部总览：`共有 <span class="lightred">4 门</span>课，<span class="lightred">6 个</span>任务`

实测数据：

| # | 课程 | classid | courseid |
| --- | --- | --- | --- |
| 1 | 人工智能导论 | 300529211 | 21219864 |
| 2 | 数据结构 | 300529212 | 303051 |
| 3 | MATLAB程序设计实验 | 300529410 | 36309 |
| 4 | MATLAB程序设计 | 300539222 | 21903005 |

### 4.2 课程任务明细

```
GET /https/f5f84dd2…/Students/ClassTasks?classid=<classid>
```

实测：`200`，`len=20695`，`<title>我的课程任务</title>`。

**★ 该页有两种形态，列数不同，必须分别解析。**

**形态 A — 任务未提交**（实测 classid=300529211，`<table id="mytable1">`，**8 列**）

| 列 | 含义 | 取值线索 |
| --- | --- | --- |
| No. | 序号 | |
| 任务名称 | 标题 | `td.smaller.breakline > span` |
| 类型 | 提交方式 | 如「上传文件」`span.lightred.bold` |
| 更新时间 | 发布时间 | |
| 开始/截止 | 两段 | `.blue`=开始，`.red`=截止 |
| 剩余时间 | 倒计时 | `还有 X 天 Y 小时` |
| 指导书 | 链接 | `/Students/ClassViewInstruction?classid=&taskid=` |
| 操作 | **提交** | `/Students/ClassTaskSubmit?classid=&taskid=` |

**形态 B — 任务已提交**（实测 classid=300539222，`<table id="mytable2">`，**11 列**）

| 列 | 含义 | 取值线索 |
| --- | --- | --- |
| 编号 | 序号 | |
| 任务名称 | 标题 | |
| 提交/耗时 | 提交时间 + 次数 | `.red`=时间，`.blue.bold`=提交 N 次 |
| 指导 | 预览/下载 | `/OnlinePreview`、`/Download` |
| **相似** | 查重率 % | `span.simvalue`（实测 16.9） |
| **成绩** | 成绩/状态 | 可能为「已阅」或 `title="此任务成绩不可查"` |
| 评语 | 留言 | `onclick="OpenLeaveWords('classid','taskid','sno','')"` |
| 大小 | 文件大小 | 如 `55KB` |
| 提交IP | 提交 IP | 如 `10.255.229.243` |
| 查看 | 预览/下载 | `/OnlinePreview?…&taskid=`、`/Download?…&taskid=` |
| 操作 | 状态 | `id="status_1"` → 「已锁定」 |

**解析策略（重要）**：**不要按列序号硬编码**——两形态 8 列 vs 11 列。
先读 `thead th` 文本建 `列名 → 索引` 映射，再按列名取值。

> **每任务的状态、指导书、预览、下载**都在这个页面的行里，详见 **§4.5**。

### 4.3 课程详情页

```
GET /https/f5f84dd2…/Courses/Default?courseid=<courseid>
```

实测：`200`，`len=6584`，`<title>数据结构 - 课程网站</title>`，**无 `<table>`**。

该页是栏目导航，靠 query 分栏：

```
Default?courseid=303051&show=1           // 栏目 1..4
CourseResources?courseid=303051&show=1   // 资源
```

> 信息量低。**取数优先用 4.1 + 4.2**，详情页仅在需要课程简介/资源时进。

### 4.4 切学期

表单（实测，无隐藏域、无 CSRF token）：

```html
<form method="post" class="form-inline">
  <select id="semester" name="semester">
    <option selected value="2026-2027-1">2026-2027-1</option>
    <option value="2025-2026-2">2025-2026-2</option>
    <option value="2025-2026-1">2025-2026-1</option>
  </select>
  <input type="submit" value="确定">
</form>
```

**配方**

```
POST /https/f5f84dd2…/Students/Default.cshtml
Content-Type: application/x-www-form-urlencoded

semester=2025-2026-2
```

实测：`200`，`len=18996`，回显 `selected value="2025-2026-2"`，**7 行**（对照 2026-2027-1 为 4 行）。

- 学期列表从 `<option value>` 动态取，**不要硬编码**。

### 4.5 任务明细的全部下钻入口（全部实测）

`/Students/ClassTasks?classid=X` 页面里有 **课程 5 栏目导航 + 每任务 4 类下钻**。

**课程栏目导航**（每个 classid 都有，固定 5 项）：

```html
<ul class="nav navbar-nav">
  <li id="nav0"><a href="/Students/Default.cshtml">我的主页</a></li>
  <li id="nav1"><a href="/Students/ClassTasks?classid=…">课程任务</a></li>
  <li id="nav2"><a href="/Students/ClassResources?classid=…">课程资源</a></li>
  <li id="nav3"><a href="/Students/ClassNotify?classid=…">教师通知</a></li>
  <li id="nav4"><a href="/Students/ClassQuestions?classid=…">答疑讨论</a></li>
</ul>
```

| 入口 | 实测 | 取什么 |
| --- | --- | --- |
| `ClassResources` | 200 / 34828B / `#mytable` / **30 行** | 课件资源，见 4.5.4 |
| `ClassNotify` | 200 / 7927B / 无 table | 教师通知 |
| `ClassQuestions` | 200 / 11243B / 无 table | 答疑讨论 |

---

#### 4.5.1 每个任务的状态（一表汇总）

任务状态**不是单独接口**，而是分散在 ClassTasks 表格里，三个信号叠加：

| 信号 | 位置 | 含义 |
| --- | --- | --- |
| 表格形态 | `mytable1`(8列) vs `mytable2`(11列) | 前者=**未提交**，后者=**已提交** |
| 操作列文本 | `td#status_<taskid>` | 已提交时为「已锁定」（`title="任务不可再修改"`） |
| 成绩列 | 同上 | 「已阅」/ 实际分数 / `title="此任务成绩不可查"` |
| 是否可重交 | 页面里有无 `resubmit=1` 链接 | 有 → 可再交；无 → 已锁 |

实测对照：

- classid=300529211 → `mytable1`：1 个任务，**未提交**，操作列是「提交」链接。
- classid=300539222 → `mytable2`：2 个任务，**已提交**，相似度 16.9，成绩「已阅」，状态「已锁定」。

> ⚠️ 状态**不能靠列序号判**：8 列与 11 列不同。
> 可靠判法：**看操作列是否存在 `/Students/ClassTaskSubmit?...` 链接**（存在=可交/可重交）。

#### 4.5.2 查看任务书（指导书）

```
GET /https/f5f84dd2…/Students/ClassViewInstruction?classid=<classid>&taskid=<taskid>
```

实测：`200`，`len=9643`，`<title>查看指导书</title>`，**无 table、无 form**。

结构：

```html
<div class="taskinfo">
  <h1><span class="blue">实验报告汇总</span>
      <span style="font-size:smaller;">（还有<span class='lightred'>22</span>天截止）</span></h1>
</div>
<div id="instructioncontent">
  …正文 HTML（含富文本样式，如 DengXian 字体、background-color）…
</div>
```

解析：标题 `div.taskinfo h1 > span.blue`；正文取 `#instructioncontent` 的 innerHTML（**去掉标签得到纯文本**）。

#### 4.5.3 预览我的提交（在线预览）

```
GET /https/f5f84dd2…/OnlinePreview?classid=<classid>&sno=<学号>&taskid=<taskid>
```

实测：

| 项 | 值 |
| --- | --- |
| status | `200` |
| Content-Type | `text/html; charset=utf-8` |
| 长度 | **111817 字节** |
| `<title>` | `姚一飞_习题1.doc` |

**注意：它不是文件流，而是平台把文档转成 HTML 的预览页。**
预览页 `<title>` 就是**原始文件名**，可用来取我的提交文件名（比猜文件名稳）。
> ⚠️ 111KB 的 HTML 只适合**人看**，爬取结构化数据不要解析它。

#### 4.5.4 下载我的提交 / 指导书

```
GET /https/f5f84dd2…/Download?classid=<classid>&sno=<学号>&taskid=<taskid>        # 我的提交
GET /https/f5f84dd2…/Download?classid=<classid>&sno=<学号>&instructionid=<instructionid> # 指导书
```

**★ `taskid` 与 `instructionid` 是两个不同的东西**（同一行里同时出现，实测）：

| 参数 | 含义 |
| --- | --- |
| `taskid=` | **我提交的文件** |
| `instructionid=` | **老师发的任务指导书文件** |

实测响应（真正的二进制下载）：

| 请求 | Content-Type | 大小 | `Content-Disposition` 文件名 |
| --- | --- | --- | --- |
| `taskid=1` | `application/x-download` | **56320 B** | `202502204_姚一飞_习题1.doc` |
| `instructionid=1` | `application/x-download` | **49664 B** | `习题1_任务指导书.doc` |

- 文件名在 `Content-Disposition` 里，**URL 编码**（`%e4%b9%a0%e9%a2%981` 等），需 `URLDecoder` 解码；
- 响应体是原始文件字节，**不是 HTML**；
- `sno` 就是学号（明文字段，页面里直接可见）。

#### 4.5.5 提交 / 重交页（只读抓结构，**不做写操作**）

```
GET /https/f5f84dd2…/Students/ClassTaskSubmit?classid=<classid>&taskid=<taskid>[&resubmit=1]
```

实测：`200`，`len=15281`，`<title>提交课程任务</title>`，1 个 form、9 个控件。

```html
<form method="post" action="ClassTaskGetForm"
      enctype="multipart/form-data" id="submitform">
  <input type="hidden" name="semester"   value="2026-2027-1" />
  <input type="hidden" name="classid"    value="300529211" />
  <input type="hidden" name="itemid"     value="1" />          <!-- 任务号 -->
  <input type="hidden" name="maxsize"    value="52428800" />   <!-- 50MB -->
  <input type="hidden" name="isresubmit" value="0" />          <!-- 1=重交 -->
  <input type="hidden" name="submittype" value="file" />
  <input type="file"   name="taskfile" />
  <input type="text"   name="groupsnos" />                     <!-- 组员学号，逗号分隔 -->
  <select name="codetype"></select>
  <textarea name="taskcontent"></textarea>
</form>
```

> **本方案不实现提交**（写操作，范围外）。
> 抓这个页面**只用**来：① 读 `maxsize` 展示"≤50MB"；② 读 `isresubmit` 判断能否重交。
> 真正 POST `ClassTaskGetForm` 会**改变教学数据**，不要做。

#### 4.5.6 课程资源列表

```
GET /https/f5f84dd2…/Students/ClassResources?classid=<classid>[&show=N]
```

实测：`200`，`len=34828`，`<table id="mytable">`，**30 行**。

表头（7 列）：`序号 | 类型 | 文件标题 | 简介 | 大小(MB) | 上传人 | 更新时间`

```html
<tr id="row0">
  <td>1</td>
  <td><a href="/Students/ClassResources?classid=300529211&show=1">课件讲义</a></td>
  <td><a href="/Download?classid=300529211&sno=202502204&resourceid=5655">实验报告汇总.docx</a></td>
  <td><span></span></td>
  <td>35KB</td>
  <td>彭昌猛</td>
  <td>2024/4/16 14:18:47</td>
</tr>
```

> ⚠️ 这里也是 `id="mytable"`，与主页同名！**必须按请求路径区分**，不能只靠 id。
> 资源下载是第三个参数族：`resourceid=`（不是 taskid / instructionid）。

#### 4.5.7 禁止爬取的写操作入口

| 路径 | 原因 |
| --- | --- |
| `POST /Students/ClassTaskGetForm` | **提交作业**，改变教学数据 |
| `/Students/UpdateInfo` | 改密码/改信息 |
| `OpenLeaveWords(classid, taskid, sno, …)` | 写留言（JS 弹窗，背后是写接口） |

---

## 5. 与教务 jiaowu 的对照

| 维度 | 教务 jiaowu | 课程平台 eol |
| --- | --- | --- |
| 数据形态 | HTML（GBK 老 ASP） | HTML（UTF-8 ASP.NET MVC） |
| 会话存哪 | 网关侧，按网关票索引 | **同** |
| 客户端持 cookie | 否 | 否（omit 实测通过） |
| 校外直连 | 可达（302） | **不可达**（拦截页） |
| 建会话 | st 回投 `caslogin.asp` 三跳 | st 回投 `LoginCAS?ticket=<id>:<st>` |
| appid | `b54a2f27-…` | `e8e0c375-…` |
| ticket 顺序 | 走 caslogin.asp | **`userId:st`（与 xsgz 相反）** |

**同构推论**：① 前端不存 EOL cookie；② 网关票交后端托管（`/school/webvpn-session`）；
③ 取数二选一（见 §6），**解析逻辑只能有一份**；④ 失效只认 302 去向。

---

## 6. 在 app-plus 里怎么落（对齐现有契约）

> 遵循 `CacheDataType.kt` 的既有纪律：**客户端不认识任何上游路径，地址由后端配方下发。**

### 6.1 建议新增 dataType

在 `CacheDataType` 里追加（后端 `KnownDataTypes()` 同步，**两处必须一致**）：

```kotlin
// ── 课程学习平台 EOL（appid e8e0c375-…，契约见
//    docs/tech/实测-课程学习平台EOL请求配方与爬取.md）──
EOL_COURSES("eolCourses"),        // 我的主页课程列表（按 semester）
EOL_CLASS_TASKS("eolClassTasks"), // 某课程任务明细（按 classid）
```

> ⚠️ `fromWire` 是**不宽容匹配**（大小写敏感、未知返回 null），新增值必须与后端逐字一致。

### 6.2 流程（与教务 cache_miss 完全一致）

```
GET  school/jiaowu/cache/{dataType}?semester=2026-2027-1
  ├─ 命中 → {payload, schemaVersion, fetchedAt, stale}
  └─ cache_miss → {code:"cache_miss", address, cookies, ...}
        ↓
     客户端按配方直连（OkHttp，带 cookies）
        ↓
     解析 HTML（§4）
        ↓
POST school/jiaowu/cache/{dataType}   // 回传 JSON，1 MiB 上限由后端校验
```

**配方示例**

```json
{
  "code": "cache_miss",
  "address": "https://webvpn.sicau.edu.cn/https/f5f84dd2…/Students/Default.cshtml",
  "cookies": "wengine_vpn_ticketwebvpn_sicau_edu_cn=<票>",
  "method": "GET",
  "semester": "2026-2027-1"
}
```

切学期时把 `semester` 放进配方，客户端改成 `POST` + 表单体（§4.4）。

### 6.3 两条红线

1. **不要**把 EOL 地址写死在 Kotlin 里——地址来自配方（同 `CacheDataType` 注释的纪律）。
2. **不要**同时存在"客户端解析"和"后端解析"两套——只留一套，否则两处必然漂移。

---

## 7. 踩坑清单

1. **`credentials:'omit'` 能拿数据 ≠ 不用登录**：前提是网关票本身带会话。
   换**全新**网关票（没做过 CAS）会 302 到 `/wui/`，那才是"未登录"。
   （验证"干净票行不行"必须换新票——与教务踩坑一致。）
2. **ticket 顺序 `userId:st`**，不是 `st:userId`。xsgz 是反的。
3. **appid 不可跨站**：教务 `b54a2f27-…` 换不进 eol。
4. **`CLassTasks` 大小写混用**：实测同一行里课程名用 `ClassTasks`、
   任务计数用 `CLassTasks`，8 个链接里两种都有。正则必须忽略大小写。
5. **ClassTasks 两形态**（8 列 / 11 列）：按表头文案映射，别按索引。
6. **`/Students` 是明文 path**，`f5f84dd2…` 才是密文；只看 path 会认错站。
7. **直连 200 ≠ 可用**：eol 根路径 200，正文却是拦截页。
8. **`/Logout` 真销毁会话**：做对照实验别先退登。
9. **`UpdateInfo` 不要爬**（改密码写操作）。
10. `SicauEOLStudent` 的 `sno`/`islogon` 是密文，**不要伪造**。
11. **`mytable` 这个 id 在两个页面都有**：主页课程表与课程资源表同名，
    必须按请求路径区分，不能只按 id 选择。
12. **`taskid` ≠ `instructionid`**：前者=我提交的文件，后者=老师发的指导书，
    下载时混用会拿错文件（大小实测 56320B vs 49664B）。
13. **`OnlinePreview` 不是文件流**：返回 `text/html` 的转换预览页（111KB），
    取文件名要看它的 `<title>`，不要当二进制解析。
14. **另一个 `resourceid` 参数族**：课程资源下载用 `resourceid=`，
    与 `taskid`/`instructionid` 是第三套 id，别混。
15. **判"能否交/重交"看链接不看列**：行内存在 `/Students/ClassTaskSubmit?...` 即可交，
    带 `&resubmit=1` 表示可重交。

---

## 8. 未验证项（明确标注，勿当结论用）

| 项 | 状态 |
| --- | --- |
| 提交任务 / 上传文件（写操作） | **未实现，刻意不做**（见 4.5.5） |
| `ClassNotify` / `ClassQuestions` 内容结构 | 仅确认状态码与体积，未解析 |
| 访问公开页是否重置网关侧 EOL 会话 | 未测（按教务经验保守认为可能） |
| 网关票有效期 | 未测 |
| `show=N` 分栏（资源/课程详情）各栏差异 | 未逐栏对比 |

---

## 8.1 回归结果（2026-12-09，13 项全通过）

统一在浏览器登录态内用 `fetch` 逐条请求（自动携带网关票会话），全部 `200`、无登录壳：

| # | 接口 | 状态 | 体积 | 关键校验 |
| --- | --- | --- | --- | --- |
| 1 | `/Students/Default.cshtml` | 200 | 16148 | `#mytable`，4 行 |
| 2 | `ClassTasks` 未提交 | 200 | 20695 | `#mytable1`，1 行（8 列） |
| 3 | `ClassTasks` 已提交 | 200 | 23987 | `#mytable2`，2 行（11 列） |
| 4 | `/Courses/Default?courseid=303051` | 200 | 6584 | 无 table |
| 5 | `ClassResources` | 200 | 34828 | `#mytable`，30 行 |
| 6 | `ClassViewInstruction` | 200 | 9643 | 无 table，有 `#instructioncontent` |
| 7 | `OnlinePreview` | 200 | 111817 | `text/html`，title=`姚一飞_习题1.doc` |
| 8 | `Download&taskid=1` | 200 | **56320** | `application/x-download` |
| 9 | `Download&instructionid=1` | 200 | **49664** | `application/x-download` |
| 10 | `POST semester=2025-2026-2` | 200 | 18996 | 回显 2025-2026-2，**7 行** |
| 11 | `ClassNotify` | 200 | 7927 | 无 table |
| 12 | `ClassQuestions` | 200 | 11243 | 1 form |
| 13 | `ClassTaskSubmit` | 200 | 15281 | 1 form |

> 注：#3 已提交形态本次为 **23987 字节**（早前记录 20695 是未提交形态的体积），两形态体积不同，不要用体积判定形态，看 `mytable1/mytable2`。

### 会话建立的实际路径（踩过的坑）

纯 HTTP 走「门户 appid 换 st → 回投 → 拿网关票」**拿不到有效票**：回投只种 16 字符占位票（实测 `3b01d39bfce68fdb`），真票由网关前端 SPA 补全。用该短票打编码地址一律跳 `/wui/`。

可行路径是**浏览器登录一次**（密码/短信/微信三选一），之后：

1. 登录 WebVPN 门户成功 → 网关票有效；
2. 首次访问 EOL 编码地址会 302 到 `appid=e8e0c375&cascallback=choose&service=https://eol.sicau.edu.cn/LoginCAS`；
3. 该跳转走完即建立网关侧 EOL 会话，同票再请求即 200。

**判定两种 302 的方法**（很实用）：
- 落到 `appid=e8e0c375` + `service=eol/LoginCAS` → 票有效，缺 EOL 会话；
- 落到 `appid=aea49a21` + `service=webvpn/login?cas_login=true` → **网关票本身失效**。

---

## 附：实测样本（202502204）

```
我的主页 2026-2027-1 → 4 门课 / 6 个任务，16148 字节
我的主页 2025-2026-2 → 7 行，18996 字节
ClassTasks(300529211) → 1 个任务「实验报告汇总」，未提交，截止 2026-12-31 23:59，8 列，20695 字节
ClassTasks(300539222) → 2 个任务，已提交，相似度 16.9，已锁定，55KB，11 列，23987 字节
课程详情 courseid=303051 → 6584 字节，无表格
ClassResources(300529211) → 30 行，7 列，34828 字节
OnlinePreview(taskid=1) → 111817 字节 text/html，title=姚一飞_习题1.doc
Download taskid=1 → 56320 字节；instructionid=1 → 49664 字节
```
