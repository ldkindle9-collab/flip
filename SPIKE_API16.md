# FLIP — Spike API 16 (Missão Técnica 002)

Branch isolada `work/flip-api16-spike`. A `main` e a v0.3.1 (Compose) não são alteradas.

Objetivo: provar que AGP 8.7.3 + Gradle 8.9 + JDK 17 + Kotlin 2.0.21 (JVM target 1.8)
geram um APK mínimo com minSdk 16, compileSdk/targetSdk 35, sem Compose e sem AndroidX.

Tela mínima: fundo preto, FLIP, HH:MM e data, atualização a cada minuto,
`Calendar` + `SimpleDateFormat`, Views tradicionais, `android.app.Activity`.

Fora do escopo: animação flip definitiva, clima, localização, configurações,
modo noturno e interface definitiva.
