#!/bin/sh

#
# Gradle 启动脚本（POSIX）
# 注意：此脚本首次运行会通过 gradle-wrapper.properties 中的 distributionUrl
# 自动下载 Gradle 8.9，无需预先安装 Gradle。
#

APP_HOME=$(cd "$(dirname "$0")" && pwd)
APP_NAME="SlideGallery"
PRG="$0"

while [ -h "$PRG" ] ; do
    ls=$(ls -ld "$PRG")
    link=$(expr "$ls" : '.*-> \(.*\)$')
    if expr "$link" : '/.*' > /dev/null; then
        PRG="$link"
    else
        PRG=$(dirname "$PRG")"/$link"
    fi
done
APP_HOME=$(cd "$(dirname "$PRG")" && pwd)

CLASSPATH=$APP_HOME/gradle/wrapper/gradle-wrapper.jar
GRADLE_OPTS="$GRADLE_OPTS -Dorg.gradle.appname=$APP_NAME"

# 定位 JAVA_HOME
if [ -n "$JAVA_HOME" ] ; then
    JAVACMD=$JAVA_HOME/bin/java
else
    JAVACMD=java
fi

if [ ! -x "$JAVACMD" ] ; then
    echo "错误：找不到 Java 可执行文件。请安装 JDK 17 并设置 JAVA_HOME。" >&2
    exit 1
fi

exec "$JAVACMD" \
    -classpath "$CLASSPATH" \
    -Dorg.gradle.appname="$APP_NAME" \
    org.gradle.wrapper.GradleWrapperMain \
    "$@"
