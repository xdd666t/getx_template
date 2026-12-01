# 3.6.0-route.2 验证记录

基于用户提供的 getx_template_3.6.0-route.1_source.zip 修改。

- JDK 25；保留原项目 Gradle 9.5.0 及构建依赖版本，输出 Java 17 字节码。
- 20 项单元测试通过，0 失败、0 错误、0 跳过。
- buildPlugin、verifyPluginStructure 通过。
- 已确认插件元数据版本为 3.6.0-route.2，并保留 getActionUpdateThread() 菜单兼容性修复。
- 未启动 Android Studio 做交互验收，未运行跨 IDE 的 verifyPlugin 兼容性检查。

最终验证命令：

```sh
./gradlew test buildPlugin verifyPluginStructure --offline --no-daemon --no-configuration-cache -Dorg.gradle.vfs.watch=false -Pkotlin.compiler.execution.strategy=in-process
```

首次构建请去掉 --offline，以便下载依赖。这里使用进程内 Kotlin 编译以避免沙箱限制的守护进程目录写入。

源码包包含全部源码、资源、测试和 Gradle Wrapper；排除构建产物、个人 IDE 配置及缓存。
导入名称冲突检查为尽力检测，具体覆盖范围与限制见 README.md。
