# Desk Clock — v0.3.1

Primeiro esqueleto Android nativo do Desk Clock.

## Incluído nesta entrega
- Kotlin + Jetpack Compose
- Tela horizontal e imersiva
- Composição 80/20
- Relógio HH:MM com quatro dígitos
- Data em português no formato DD/MM - Dia da semana
- Primeira animação de virada por dígito
- Toque prolongado abre um diálogo provisório de configurações
- Área meteorológica provisória (sem integração ainda)
- Tela mantida ligada enquanto a Activity está em primeiro plano

## Ambiente
- Android Studio
- JDK 17
- Android SDK 35
- Gradle 8.9 ou compatível com Android Gradle Plugin 8.7.3

Abra a pasta no Android Studio e sincronize o Gradle. O Gradle Wrapper não foi incluído nesta primeira entrega; o Android Studio pode gerar/usar o wrapper local.

## Próximas tarefas
1. Refinar a animação para duas metades com perspectiva 3D e sombra de dobra.
2. Ajustar tipografia e escala usando captura real do Mi 9T Pro.
3. Implementar preferências, brilho noturno programado e gestão de bateria.
4. Integrar localização e Open-Meteo.
5. Testar consumo, aquecimento e burn-in em uso prolongado.

## Observação
Esta entrega é um projeto-fonte inicial. Ainda não é um APK compilado nem uma versão validada em aparelho físico.

## Gerar APK automaticamente pelo GitHub Actions

Este projeto inclui o workflow `.github/workflows/android-apk.yml`. Ele compila um APK de depuração (debug), assinado automaticamente com a chave de debug do Android, sempre que houver push para `main`/`master` ou quando for iniciado manualmente.

### Como usar

1. Extraia o ZIP no computador.
2. Crie um repositório novo no GitHub, por exemplo `desk-clock`.
3. Envie **o conteúdo da pasta `desk-clock`** para a raiz do repositório (a pasta `.github` precisa ser enviada também).
4. No GitHub, abra a aba **Actions** e selecione **Build Desk Clock APK**.
5. Aguarde a execução terminar com sucesso.
6. Abra a execução concluída e, na seção **Artifacts**, baixe `desk-clock-debug-apk`.
7. Extraia o artefato: o arquivo `app-debug.apk` é o instalador para o Mi 9T Pro.

Também é possível iniciar a compilação manualmente em **Actions → Build Desk Clock APK → Run workflow**.

### Observações

- O APK gerado é uma build `debug`, adequada para instalar e testar no aparelho. Não é uma versão de distribuição assinada com chave própria.
- O artefato fica disponível por 30 dias no GitHub Actions.
- O workflow não publica o APK automaticamente em Releases; ele o disponibiliza na seção **Artifacts** de cada execução.
- A primeira compilação baixa as dependências do Android/Gradle e pode demorar alguns minutos.
