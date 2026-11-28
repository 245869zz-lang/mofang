# MiraPlay TV

MiraPlay 风格 Android TV 播放器，使用 Kotlin 原生开发，影视源采用用户自行添加的 TVBox JSON 接口。

## 当前功能
- Android TV / 电视盒子优先的深色界面与遥控器焦点操作
- 添加、保存 TVBox JSON 源地址
- 解析源中的站点列表，浏览分类与影片
- 关键词搜索、影片详情、选集播放
- Media3 ExoPlayer 播放 HLS（m3u8）和常见网络媒体
- GitHub Actions 自动构建 Debug APK

## 构建
在 GitHub 仓库的 **Actions** 页面运行 **Build Android APK**，成功后从运行记录的 Artifacts 下载 `MiraPlay-TV-debug`。

也可以用 Android Studio 打开仓库根目录后运行 `assembleDebug`。

## 添加影视源
首次启动后选择“影视源”，输入你有权使用的 TVBox JSON 接口地址。应用不会内置或分发影视资源。

## 技术
Kotlin、AndroidX、Media3 ExoPlayer。最低 Android 版本 Android 6.0（API 23）。

> 这是从零搭建的项目初始版本。不同 TVBox 接口存在字段差异，后续会根据实际源兼容性继续完善。
