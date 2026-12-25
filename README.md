# 轻单 · Light_To-Do_List
<img width="551" height="1208" alt="image" src="https://github.com/user-attachments/assets/a45aff1a-8b9b-4b3c-bdc9-8586ff4101ba" />
<img width="557" height="1213" alt="image" src="https://github.com/user-attachments/assets/626ceab9-6666-430d-b67b-2a3012ebeaf6" />
<img width="565" height="1154" alt="image" src="https://github.com/user-attachments/assets/d6130b92-f49c-4c55-8fb7-e801c38ef91c" />

> 云端同步 · 轻盈专注

一款基于 **Jetpack Compose + Material 3** 的极简 Android 待办清单应用，支持 Google 登录与 Firestore 多端实时同步、深浅色主题切换、定时提醒与沉浸式毛玻璃交互。

## 功能特性

| 模块 | 能力 |
|---|---|
| 任务管理 | 新建 / 编辑 / 删除待办、点选完成、取消完成、标星重要、左滑删除、删除确认弹窗、撤销、批量「清理已完成」、任务详情（创建/更新时间） |
| 筛选与排序 | 全部 / 待办 / 已完成 / 重要 / 今日 / 提醒；智能推荐 / 按截止日期 / 按优先级 / 最新创建 |
| 分类与优先级 | 收集箱、工作、生活、事务、健康；低 / 中 / 高优先级；标题最多 120 字，备注可选（≤ 1000 字） |
| 定时提醒 | 快捷预设（10 分钟后、1 小时后、今晚 20:00、明天 09:00、自定义时间）；通知栏「已完成 / 延后 10 分钟」；开机与应用更新后自动重排闹钟；测试通知与权限引导 |
| 搜索 | 全文搜索、搜索历史（可逐条移除或清空）、结果计数 |
| 账号与同步 | Google 登录（Firebase Auth + Credential Manager）；Firestore 云端实时同步；未登录可本地使用，登录后自动把本地待办同步上云 |
| 外观与体验 | 跟随系统 / 浅色 / 深色，DataStore 持久化且冷启动无主题闪烁；Edge-to-Edge、毛玻璃弹窗、减少动效（Reduce Motion）适配 |
| 个人页 | 完成进度统计、全部与已完成数量、外观模式、提醒与通知设置、清理已完成、退出登录 |

## 技术栈

- **语言与构建**：Kotlin 2.4.21、Android Gradle Plugin 9.1.1、Gradle Version Catalog（`gradle/libs.versions.toml`）
- **UI**：Jetpack Compose（BOM 2026.06.01）、Material 3、Navigation Compose、Material Icons、Edge-to-Edge
- **架构**：MVVM + 单向数据流
  - `ui/screens`：`TasksViewModel`、`TasksScreen`、`TaskArchiveScreen`、`TaskDetailScreen`、`SettingsScreen`
  - `data/repository/TaskRepository`：统一数据入口，协调本地与云端
  - `data/local/LocalTaskStore`：本地持久化；`data/preferences/ThemePreferences`：主题偏好（DataStore Preferences）
  - `data/firebase/FirestoreErrorHandler`：云端错误处理；`domain`：领域模型
  - `reminders`：`ReminderScheduler`、`ReminderReceiver`、`BootReceiver`、`NotificationHelper`
- **后端服务**：Firebase Auth、Cloud Firestore（BOM 35.1.0）、Google ID / Credential Manager
- **异步与工具**：Kotlin Coroutines、Lifecycle、KSP、Secrets Gradle Plugin、Google Services Plugin
- **版本信息**：`applicationId = com.aistudio.qingdan.krtwmx`，`minSdk 24` / `targetSdk 37` / `compileSdk 37`，`versionName 2.0`（`versionCode 2`）
- **权限**：`INTERNET`、`POST_NOTIFICATIONS`、`RECEIVE_BOOT_COMPLETED`、`VIBRATE`、`SCHEDULE_EXACT_ALARM`

## 数据模型与安全规则

任务存放在按用户隔离的私有子集合 `/users/{userId}/tasks/{taskId}`：

| 字段 | 类型 | 约束 |
|---|---|---|
| `userId` | String | 必须等于路径中的 `userId` |
| `title` | String | 1–120 字符 |
| `notes` | String? | 可选，≤ 1000 字符 |
| `category` | String | `INBOX` / `WORK` / `PERSONAL` / `ERRANDS` / `HEALTH` |
| `priority` | String | `LOW` / `MEDIUM` / `HIGH` |
| `completed` / `starred` | Boolean | 必填 |
| `dueDateMillis` | Int? | 可选，≥ 0 |
| `createdAt` / `updatedAt` | Timestamp | 服务端时间戳，不可晚于当前时间 |

`firestore.rules` 采用**默认拒绝 + 所有者放行**：仅登录用户可读写自己的任务；严格校验字段白名单、枚举值、长度、时间戳，并禁止修改 `userId` 与 `createdAt`，更新动作限定为「切换完成 / 切换标星 / 完整编辑」。配套 `firestore.test.js` 使用 `@firebase/rules-unit-testing` 覆盖未登录访问、跨用户越权、伪造字段、非法枚举、超长标题、未来时间戳等场景。

## 构建与部署

前置条件：JDK 17+、Android SDK 37、Android Studio 或命令行 Gradle；如需云同步，准备一个 Firebase 项目（开启 **Google 登录** 与 **Cloud Firestore**）。

```bash
# 1. 将 Firebase 控制台下载的 google-services.json 放到 app/ 目录（已被 .gitignore 忽略）
# 2. 按需在 .env 中配置密钥（默认使用 .env.example）
./gradlew assembleDebug      # 构建 Debug APK
./gradlew installDebug       # 安装到已连接的设备
./gradlew test               # 运行本地单元测试
./gradlew connectedAndroidTest  # 运行 Android instrumentation 测试
```

**Firestore 规则测试**：`firebase.json` 已将模拟器端口设为 `8085`；启动 Firestore 模拟器后执行 `node --test firestore.test.js`。

**发布签名**：`app/build.gradle.kts` 中 release 使用 `my-upload-key.jks`（可通过环境变量 `KEYSTORE_PATH`、`STORE_PASSWORD`、`KEY_PASSWORD` 指定，keyAlias 为 `upload`），debug 使用 `debug.keystore`。

**迁移到自有 Firebase 项目**：当前 `firebase.json` 与 `app/src/main/res/values/firebase_applet_config.xml` 中写有 AI Studio 环境的 Firestore 数据库 ID（`ai-studio-android-1686fd7c-...`），自建项目时请替换为自己的数据库 ID，并放入对应的 `google-services.json`；发布到应用商店前也建议修改 `applicationId`。

## 费用与授权

- **应用本身**：仓库内无内购、广告、订阅或计费代码，也未附带 `LICENSE` 文件；作为个人/学习项目可自由构建使用，若要开源分发请先补充许可证。
- **云端费用**：Firebase Auth 与 Cloud Firestore 提供免费额度，个人轻量使用通常可零成本运行；超出免费配额后按 Google 官方用量计费。未登录时纯本地使用不产生云端费用。
- **提醒功能**：基于系统 AlarmManager 与本地通知，无第三方推送服务费用。

## 注意事项

- Android 13+ 需授予通知权限才能弹出定时提醒；精确闹钟（`SCHEDULE_EXACT_ALARM`）在部分机型上需额外授权。
- `.env.example` 中的 `GEMINI_API_KEY` 为模板占位且已注释，当前代码未接入 Gemini API；`metadata.json` 中的 `MAJOR_CAPABILITY_SERVER_SIDE_GEMINI_API` 属于 AI Studio 模板声明。
- 删除任务为不可恢复操作（应用内有二次确认）；退出登录不会删除云端待办，重新登录后继续同步。

## 目录结构

```text
.
├── app/
│   ├── build.gradle.kts                # 应用模块 / 签名 / 依赖
│   └── src/main/
│       ├── AndroidManifest.xml         # 权限、Activity、提醒广播
│       ├── java/com/example/
│       │   ├── MainActivity.kt         # 主题初始化与 Edge-to-Edge 入口
│       │   ├── data/                   # model / local / firebase / preferences / repository
│       │   ├── domain/                 # 领域模型
│       │   ├── reminders/              # 闹钟调度、通知与开机自启
│       │   └── ui/                     # auth / components / navigation / screens / theme
│       └── res/values/strings.xml      # 全部中文文案
├── firebase.json                       # Firestore 规则与模拟器配置
├── firebase-blueprint.json             # TodoTask 数据结构定义
├── firestore.rules                     # 安全规则
├── firestore.test.js                   # 安全规则单元测试
├── build.gradle.kts / settings.gradle.kts
└── gradle/libs.versions.toml           # 依赖版本目录
```
