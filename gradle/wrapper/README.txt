gradle-wrapper.jar 需要本地执行一次 gradle wrapper 生成，或从 Gradle 发行版复制。

生成方式（需本机已装 Gradle 8.9）：
    cd SlideGallery
    gradle wrapper --gradle-version 8.9

也可直接从已安装的 Gradle 发行版复制：
    <GRADLE_HOME>/lib/plugins/gradle-wrapper-*.jar
    重命名/放置为 gradle/wrapper/gradle-wrapper.jar

注意：GitHub Actions 工作流（.github/workflows/build-apk.yml）
使用 gradle/actions/setup-gradle 之外的 gradlew，因此若无此 jar 请改用
「方式二：Android Studio 打开」或在工作流中改用系统 Gradle。
