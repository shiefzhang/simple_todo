# TodoApp - 极简待办

单 Activity + Jetpack Compose + Material3 的极简 Android 待办应用。

## 技术栈

| 项目 | 版本/说明 |
|---|---|
| AGP | 8.7.3（Groovy DSL） |
| Gradle | 8.9（Wrapper 已内置） |
| Kotlin | 2.0.21（Compose 编译器插件） |
| UI | Jetpack Compose + Material3（BOM 2024.12.01） |
| 持久化 | SharedPreferences + org.json（零第三方依赖） |
| SDK | compileSdk 35 / minSdk 26 / targetSdk 35 / JDK 17 |

## 功能

- 输入框 + 「添加」按钮新增待办（空输入自动禁用按钮）
- 勾选完成：文字划线 + 降透明度
- 「删」按钮删除单条
- 底部统计：总数 / 未完成数；一键「清除已完成」
- 数据实时持久化，重启不丢

## 构建

Android Studio 打开项目根目录直接 sync 即可；或命令行：

```bash
./gradlew assembleDebug
# 产物: app/build/outputs/apk/debug/app-debug.apk
```

## 结构

```
app/src/main/java/com/pyrrhus/todo/MainActivity.kt   ← 全部逻辑（数据模型/存储/UI）
```

单文件约 200 行，无 ViewModel/数据库/DI，适合作为极简模板二次扩展（如升级 Room、通知提醒、拖拽排序）。
