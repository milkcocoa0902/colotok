# Colotok implementation style profile

## Purpose

この文書は、将来の実装を既存作者の考え方とコードの形へ少し寄せ、作者が後から理解・修正しやすくするためのプロファイルである。formatterや空白を機械的に真似るのではなく、設計判断、API shape、責務配置の傾向を残す。

品質改善以前のコードと履歴を主な根拠にした。明示的に`by Junie`、`by AI`と記録されたcommitは、作者固有の傾向を推定する一次根拠から外した。ただしcommit author metadataだけでは実際の執筆者を完全には判別できないため、これは断定ではなくrepository evidenceに基づく推定である。

## High-confidence tendencies

### 1. Kotlin DSLを公開入口にする

providerやloggerは、設定objectを直接渡す経路と`Config.() -> Unit`を受ける経路を並べる傾向が強い。

```kotlin
constructor(outputFileName: Path) : this(outputFileName, FileProviderConfig())

constructor(
    outputFileName: Path,
    config: FileProviderConfig.() -> Unit
) : this(outputFileName, FileProviderConfig().apply(config))
```

新しい設定でも、外部builder libraryより既存のmutable configとreceiver lambdaへ寄せる。ただしruntime開始後までmutable stateを共有せず、assembly boundaryでsnapshotする。

### 2. 共通処理をowner abstractionへ寄せる

履歴にはlogging dataを`LogRecord`へ、provider処理を`Provider`へ、format処理を`Formatter`へ集約するrefactoringが繰り返し現れる。新しいproviderごとに同じlifecycleやformattingを再実装するより、共通ownerを一度直して派生側を薄くする方向を好む。

今後も次のownershipを優先する。

- event metadata: `LogRecord`
- enqueue、flush、shutdown: `Provider`
- batching/publish boundary: `AsyncProvider`
- rendering: `Formatter`
- platform差: `expect/actual`
- constructionとprovider assembly: `ColotokLoggerContext`

### 3. KMP contractをcommonに、platform処理をactualに閉じ込める

`ConsoleProvider`、MDC、filesystem、thread wrapper、blocking utilityで同じ形が使われている。platform判定をcommon codeの各所へ散らさず、common contractと薄いactualを維持する。

platform actualへ追加するlogicは、そのplatform APIを呼ぶために必要なものに限定する。共有可能なpolicyやstate machineはcommonまたはinternal pure helperへ戻す。

### 4. 閉じた型とsingletonを明示する

`Element`、`LogLevel`、`LogRecord`のように、種類が閉じている概念をsealed hierarchyやnested `object`で表す傾向がある。builtin formatterも状態を持たないものは`object`として提供される。

enumへ寄せるより拡張可能なabstract/sealed typeを選ぶことがあるため、custom levelやcustom formatterの拡張余地を消さない。

### 5. 公開APIの対称性を重視する

text/structured、attrs有無、各level、sync/suspendでoverloadを明示的に揃える。多少の繰り返しより、利用者が補完から予測できるAPIを優先する傾向がある。

内部実装ではhelperへ集約してよいが、既存public overloadを一つの汎用APIへ畳み込んで削除しない。新しい経路を加える場合は、対になるlevelやattrs経路の不足を確認する。

### 6. 互換性を意識して段階的に変える

履歴にはadditional attrs対応時の`avoid breaking changes`、serializer自動推測、共通`LogRecord`への段階的移行がある。最終形へ一度に置換するより、secondary constructor、overload、bridgeを残しながら内部ownerを移す方法が馴染む。

品質修正でも、公開signatureを変える前に次を順に検討する。

1. internal helperまたはstate変更だけで直せるか。
2. additive overload/propertyで表現できるか。
3. deprecated bridgeを残せるか。
4. 破壊的変更が必要ならmigration例とABI evidenceを用意できるか。

## Medium-confidence tendencies

### 7. 読み順が直線的な実装を好む

`when`、早期return、`apply`、collection transformationを使い、処理順を上から追える形が多い。大きなarchitecture patternを導入するより、小さなinterface、abstract base、extensionで構成する。

新しい汎用dispatcher、registry、DI layerを追加する前に、既存classのprivate/internal helperで十分か確認する。

### 8. 利用例に近い名前とKDocを置く

KDocは英語中心だが、日本語のlifecycle説明も混在する。文体の完全統一より、constructor、parameter、実際の出力例を近くに置くことを優先している。

新しいKDocは短い英語を基本とし、誤解しやすいlifecycle/failure contractは日本語でも構わない。識別子、Gradle task、API名は原文のまま書く。

### 9. まず動く具体形を作り、後から共通化する

履歴ではfeature追加後にpackage整理、共通`LogRecord`化、config集約、formatter統合が続く。これは探索段階では自然だが、品質改善フェーズでは既にowner boundaryが見えているため、同じ重複を意図的に増やさない。

小さなprototypeを許容しても、merge前には既存ownerへ回収する。

## What not to imitate

次は作者らしさとして保存する対象ではなく、今回の品質計画で回収する負債である。

- best-effortを理由にexceptionを完全に不可視化する。
- async処理の終了条件やresource ownershipを暗黙にする。
- formatter/publisherでevent metadataを遅延取得する。
- mutable config/stateをruntime eventへそのまま渡す。
- platformごとにMDC semanticsが異なる状態を許容する。
- testが通ることだけを目的にinternal seamを歪める。
- `test01`のような名前、重複test、assertionなしtest、debug outputを新規に追加する。

過去実装へ寄せる対象はAPIの親しみやすさ、責務配置、命名、KMP構造であり、failure handlingやtest precisionは現在の品質基準へ引き上げる。

## Tests that fit the project going forward

legacy testと明示的なJunie/AI testが混在するため、既存testの文体をそのまま作者の好みとは見なさない。今後は次を採用する。

- test名は`condition_expectedBehavior`または同等の具体名にする。
- fake provider、virtual time、deferred/atomicなどで並行状態を決定論的に作る。
- happy pathだけでなくfailure、timeout、close、force、overflowを同じcontract単位で揃える。
- formatterはrecord生成時刻とformat時刻を意図的に分離する。
- remote providerは実networkでなくrequest mapping/client seamを検証する。
- KMP common contractはJVMだけでなくNode、Android、可能なNative targetでも同じassertionを実行する。
- fixtureのsetup/cleanupでworker、client、temporary fileを確実に閉じる。

## Evidence used

主にquality improvement開始commit `468198e`の直前までを対象に、次を読んだ。

- `ColotokLogger`と`LevelScopedColotokLogger`の公開overload群
- `ColotokLoggerContext`のDSL、snapshot、provider assembly
- `Provider`、`AsyncProvider`、builtin providers
- `TextFormatter`、`StructuredFormatter`、`Element`、builtin formatter objects
- `LogRecord`、MDC、thread/filesystem/consoleのKMP actual
- coroutine extension API
- 2023-10から2026-05までの関連file history

明示的にAI由来として一次根拠から除外した代表commitは`bd1e949`、`24cf989`、`8f147d2`、`ee2eb2e`、`8bd5e01`である。

## Review checklist

将来の実装レビューでは次を確認する。

- 既存のowner abstractionへ置かれているか。
- public APIが隣接APIと対称か。
- Kotlin DSLとsecondary constructorの形を保っているか。
- common/platform boundaryが薄いか。
- compatibility bridgeまたはmigration evidenceがあるか。
- event/stateがruntime boundaryでsnapshotされているか。
- failureとshutdown結果が観測可能か。
- buffer、retry、job、resource ownershipがboundedか。
- 作者が後から追える小さな差分になっているか。
