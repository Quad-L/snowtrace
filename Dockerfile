# アプリを Docker のイメージにする。
# 1 段目でビルドし、2 段目には動かすのに必要なものだけを入れる（マルチステージビルド）。

# ---- 1 段目: ビルド（JDK）----
FROM eclipse-temurin:25-jdk AS build
WORKDIR /workspace

# 部品の一覧（pom.xml）だけを先に入れて、部品を取ってくる。
# ソースだけを直したときは、この手順のキャッシュが使われ、部品を取り直さずに済む。
COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN chmod +x mvnw && ./mvnw -q dependency:go-offline

# ソースを入れてビルドする。
# テストは Docker を使う（Testcontainers）ので、イメージの中では動かせない。PC で実行してから作る。
COPY src src
RUN ./mvnw -q package -DskipTests

# ---- 2 段目: 実行（JRE）----
FROM eclipse-temurin:25-jre
WORKDIR /app

# 管理者でない利用者で動かす
RUN useradd --system --no-create-home app
USER app

COPY --from=build /workspace/target/snowtrace-*.jar app.jar

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
