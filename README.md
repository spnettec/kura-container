# Kura 容器编排组件

使用 JDK 21 和 Maven 3。在同一个 Maven 本地仓库中先安装 Kura 的构建父 POM、BOM 和 API，再从本仓库根目录执行构建。

```sh
mvn -Dmaven.repo.local="$HOME/.m2/repository" clean install
```

## 私有依赖与增量构建

编排组件在 `generate-resources` 阶段将私有依赖复制到 `target/classes`，文件名与 Bundle 内的名称一致。升级依赖时应同时核对编译依赖、`copy-private-embedded-jars` 的坐标和 `EmbeddedDependenciesTest`。无版本号的文件每次都要覆盖。deb 打包前，`distrib` 也会刷新 `target/plugins` 里的两个 Bundle。

用下面的命令复测已提交的本地 `HEAD`。脚本需要 Python 3、Git 和 `ar`。它在临时副本中运行两次 Maven 打包，在两次之间放入时间戳超前的旧文件，然后检查 Bundle、DP 和 deb。原工作树和已有的构建输出保持不变。

```sh
python3 -B distrib/src/test/verify_incremental.py --maven-repo "$HOME/.m2/repository"
```

## 旧 Eclipse PDE 工程

Maven 和 IDEA 的开发运行集直接使用构建出的 Bundle。只有旧 PDE 源码工程按 `build.properties` 从模块根目录读取 JAR 时，才需在构建后执行以下步骤。更新依赖后重新生成这些本地副本，避免旧文件参与调试。

```sh
module=bundles/org.eclipse.kura.container.orchestration.provider
cp "$module"/target/classes/*.jar "$module/"
```

该模块的 `.gitignore` 已排除根目录的 JAR。若本机旧 `.classpath` 仍指向 `lib/`，请在 IDE 中核对实际依赖路径。运行时的 `Bundle-ClassPath` 由 `META-INF/MANIFEST.MF` 定义。
