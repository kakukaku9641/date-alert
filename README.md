# DateAlert

食品名・期限・期限種別（賞味期限／消費期限）を登録し、期限までの日数を一覧表示するAndroidアプリです。

## 主な機能

- 食品名と期限の登録
- 賞味期限／消費期限の分類
- 期限までの日数による色分け
- SharedPreferencesとJSONによる端末内保存
- 通知希望日数の保存

> 現在の実装は通知希望日数の保存までです。Androidのシステム通知を実際に予約・送信する処理は未実装です。

## 使用技術

- Kotlin
- Android SDK
- RecyclerView
- SharedPreferences / JSON

## 実行方法

1. Android Studioでこのフォルダを開きます。
2. Gradle Syncを実行します。
3. Android端末またはエミュレーターで実行します。

## GitHubに含めていないもの

`.gradle/`、`.idea/`、`app/build/`、`local.properties`など、Android StudioやGradleが再生成するファイルは除外しています。
